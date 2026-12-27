package io.github.ricolehn.wizarr.watch

import android.content.Context
import android.graphics.Bitmap
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.net.LocalNetwork
import io.github.ricolehn.wizarr.data.pictures.loadBitmap
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.JsonFile
import java.io.File
import java.io.IOException
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class Watch(private val context: Context, private val graph: AppGraph, file: File) {
    val notices = Notices(context)
    private val file = JsonFile(file, WatchMemory.serializer())
    private val lock = Mutex()

    suspend fun keepScheduled() {
        val connections = graph.connections.state.filterNot { it == ConnectionManager.State.Loading }
        combine(graph.settings.settings, connections, graph.widgetStore.hasWidgets) { settings, state, widget ->
                (settings.notifies || widget) && (state as? ConnectionManager.State.Ready)?.repository?.baseUrl != null
            }
            .distinctUntilChanged()
            .collect { enabled ->
                val work = WorkManager.getInstance(context)
                if (enabled) {
                    notices.createChannels()
                    work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, REQUEST)
                } else {
                    work.cancelUniqueWork(WORK)
                }
            }
    }

    suspend fun look(inFront: Boolean) {
        val settings = graph.settings.settings.first()
        val widget = graph.widgetStore.hasWidgets.value
        if (!settings.notifies && !widget) return
        val repository = connected() ?: return
        if (repository.accounts.refresh() != null) return
        val accounts = repository.accounts.state.value.value ?: return
        val reachable = if (settings.notifyServers || widget) checkReachability(repository) else emptyMap()
        if (widget) {
            repository.invites.refresh()
            graph.widgetStore.update(repository, settings.dismissed)
        }
        if (!settings.notifies) return
        val servers = repository.servers.state.value.value.orEmpty()
        val now = repository.clock()
        val news = updateState(repository) { memory ->
            val (afterJoined, joined) = memory.joined(accounts)
            val (afterEnding, ending) = afterJoined.ending(accounts, now)
            val (after, server) = afterEnding.servers(servers, if (settings.notifyServers) reachable else emptyMap())
            after to
                joined.filter { settings.notifyJoined } +
                    ending.filter { settings.notifyExpiring || it is News.Settled } +
                    server
        }
        news.filter { !inFront || it is News.Settled || it is News.ServerBack }
            .forEach { notices.post(it, now, it.person?.photo(repository)) }
    }

    suspend fun seen(repository: WizarrRepository, accounts: List<Account>) {
        val now = repository.clock()
        updateState(repository) { it.seen(accounts).settled(accounts, now) }.forEach { notices.post(it, now) }
    }

    suspend fun forget() {
        withContext(Dispatchers.IO) { lock.withLock { file.delete() } }
        WorkManager.getInstance(context).run {
            cancelAllWorkByTag(ExtendWorker::class.java.name)
            pruneWork()
        }
        notices.clear()
    }

    suspend fun extend(extension: Extension) {
        val repository = connected()
        if (repository == null || repository.accounts.refresh() != null) return notices.extendFailed(extension, null)
        val now = repository.clock()
        val people = Person.group(repository.accounts.state.value.value.orEmpty())
        val person = people.firstOrNull { it.primary.id == extension.account }
        val until =
            try {
                // Only extend if expiry hasn't already changed to avoid double-extending on duplicate taps.
                if (person?.expires == extension.end) repository.extendEnding(person, extension.days) else person?.expires
            } catch (_: IOException) {
                return notices.extendFailed(extension, person)
            }
        if (person == null || until == null) notices.post(News.Settled(extension.account), now)
        else notices.extended(extension, person, until, now, person.photo(repository))
    }

    private val News.person: Person?
        get() =
            when (this) {
                is News.Joined -> people.singleOrNull()
                is News.Ending -> person
                else -> null
            }

    private suspend fun Person.photo(repository: WizarrRepository): Bitmap? =
        withTimeoutOrNull(PHOTO_TIMEOUT_MS) {
            photo?.loadBitmap(
                context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_height),
                context,
                repository.pictures,
                round = true,
            )
        }

    private suspend fun connected(): WizarrRepository? {
        graph.connections.start()
        val repository = (graph.connections.state.value as? ConnectionManager.State.Ready)?.repository ?: return null
        val host = repository.baseUrl?.host ?: return null
        return repository.takeUnless { LocalNetwork.blocks(context, host) }
    }

    private suspend fun checkReachability(repository: WizarrRepository): Map<Int, Boolean> {
        repository.servers.refreshIfOlder(Duration.ofHours(6))
        if (repository.session == null || repository.health.refresh() != null) return emptyMap()
        return repository.health.state.value.value.orEmpty().mapValues { it.value.reachable }
    }

    private suspend fun updateState(repository: WizarrRepository, step: (WatchMemory) -> Pair<WatchMemory, List<News>>): List<News> =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (!repository.connected) return@withContext emptyList()
                val before = file.read() ?: WatchMemory()
                val (after, news) = step(before)
                if (after != before) file.write(after)
                news
            }
        }

    private companion object {
        const val WORK = "watch"
        const val PHOTO_TIMEOUT_MS = 8_000L

        val ONLINE = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val REQUEST = PeriodicWorkRequestBuilder<WatchWorker>(Duration.ofMinutes(30)).setConstraints(ONLINE).build()
    }
}

class WatchWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val graph = AppGraph.of(applicationContext)
        graph.watch.look(inFront = graph.inFront)
        return Result.success()
    }
}

class ExtendWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val extension = Extension.of(inputData.getString(EXTENSION)) ?: return Result.failure()
        AppGraph.of(applicationContext).watch.extend(extension)
        return Result.success()
    }

    companion object {
        private const val EXTENSION = "extension"

        fun start(context: Context, extension: Extension) {
            val request =
                OneTimeWorkRequestBuilder<ExtendWorker>()
                    .setInputData(workDataOf(EXTENSION to extension.toString()))
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork("extend:${extension.account}", ExistingWorkPolicy.KEEP, request)
        }
    }
}
