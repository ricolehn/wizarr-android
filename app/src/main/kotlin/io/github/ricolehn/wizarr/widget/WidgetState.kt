package io.github.ricolehn.wizarr.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.repo.Attention
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.JsonFile
import io.github.ricolehn.wizarr.ui.app.Route
import java.io.File
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class WidgetSnapshot(
    val name: String?,
    val at: Long,
    val people: Int,
    val openInvites: Int,
    val notes: List<Note>,
) {
    @Serializable data class Note(val kind: Kind, val name: String?, val at: Long?, val route: Route)

    enum class Kind { ServerDown, AccessEnding, InviteEnding, InviteUnused }

    companion object {
        fun of(repository: WizarrRepository, name: String?, dismissed: Set<String>): WidgetSnapshot? {
            val now = repository.clock()
            val load = repository.accounts.state.value
            val people = Person.group(load.value ?: return null)
            val invites = repository.invites.state.value.value ?: return null
            val attentions =
                Attention.find(people, invites, repository.servers.state.value.value.orEmpty(), repository.health.state.value.value.orEmpty(), now)
            return WidgetSnapshot(
                name = name,
                at = (load.at ?: now).epochSecond,
                people = people.size,
                openInvites = invites.count { it.statusAt(now) == InviteStatus.Pending },
                notes = attentions.filter { it.key !in dismissed }.map(::toNote),
            )
        }

        private fun toNote(attention: Attention): Note =
            when (attention) {
                is Attention.ServerDown -> Note(Kind.ServerDown, attention.server.name, null, Route.Server(attention.server.id))
                is Attention.AccessEnding ->
                    Note(Kind.AccessEnding, attention.person.name, attention.expires.epochSecond, Route.Person(attention.person.key))
                is Attention.InviteEnding -> Note(Kind.InviteEnding, attention.invite.title, attention.expires.epochSecond, Route.Invite(attention.invite.id))
                is Attention.InviteUnused -> Note(Kind.InviteUnused, attention.invite.title, attention.expired.epochSecond, Route.Invite(attention.invite.id))
            }
    }
}

class WidgetStore(private val context: Context, file: File) {
    private val file = JsonFile(file, WidgetSnapshot.serializer())
    private val lock = Mutex()
    private var loaded = false
    private val state = MutableStateFlow<WidgetSnapshot?>(null)
    private val placed by lazy { MutableStateFlow(countWidgets() > 0) }

    val hasWidgets: StateFlow<Boolean>
        get() = placed.asStateFlow()

    suspend fun current(): StateFlow<WidgetSnapshot?> {
        lock.withLock {
            if (!loaded) state.value = withContext(Dispatchers.IO) { file.read() }
            loaded = true
        }
        return state.asStateFlow()
    }

    suspend fun update(repository: WizarrRepository, dismissed: Set<String>) {
        if (!placed.value) return
        save(WidgetSnapshot.of(repository, repository.displayName.value, dismissed) ?: return) { repository.connected }
    }

    suspend fun clear() = save(null)

    fun onWidgetsChanged(any: Boolean) {
        placed.value = any
    }

    private suspend fun save(snapshot: WidgetSnapshot?, shouldSave: () -> Boolean = { true }) {
        lock.withLock {
            if (!shouldSave()) return
            withContext(Dispatchers.IO) { if (snapshot != null) file.write(snapshot) else file.delete() }
            state.value = snapshot
            loaded = true
        }
        if (placed.value) WizarrWidget().updateAll(context)
    }

    suspend fun registerPreview() {
        if (Build.VERSION.SDK_INT < 35) return
        val manager = AppWidgetManager.getInstance(context) ?: return
        val info = manager.installedProviders.firstOrNull { it.provider == provider } ?: return
        if (info.generatedPreviewCategories != 0) return
        val result = GlanceAppWidgetManager(context).setWidgetPreviews(WizarrWidgetReceiver::class)
        if (result != GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) {
            Log.i("Wizarr", "Widget preview registration skipped: $result")
        }
    }

    private val provider
        get() = ComponentName(context, WizarrWidgetReceiver::class.java)

    private fun countWidgets(): Int = AppWidgetManager.getInstance(context)?.getAppWidgetIds(provider)?.size ?: 0
}

internal fun Long.asInstant(): Instant = Instant.ofEpochSecond(this)
