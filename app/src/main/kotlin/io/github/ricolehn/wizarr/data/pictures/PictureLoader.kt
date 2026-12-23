package io.github.ricolehn.wizarr.data.pictures

import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.model.Viewer
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.await
import java.io.IOException
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class PictureLoader(
    client: OkHttpClient,
    private val scope: CoroutineScope,
    private val servers: suspend () -> List<Server>?,
    private val history: suspend (days: Int) -> List<WatchEvent>?,
    private val page: suspend (accountId: Int) -> PersonDetails?,
    private val clock: () -> Instant = Instant::now,
    private val time: TimeSource = TimeSource.Monotonic,
) {
    private val httpClient by lazy {
        client
            .newBuilder()
            // Dedicated dispatcher so image fetches don't stall API calls.
            .dispatcher(Dispatcher().apply { maxRequestsPerHost = 6 })
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .build()
    }

    private val inFlight = KeyedMutex<String>()
    private val hosts = ConcurrentHashMap<String, HostState>()
    private val failed = ConcurrentHashMap.newKeySet<Picture>()

    private class CachedPage(val details: PersonDetails?, val fetchedAt: TimeMark, val wallTime: Instant)

    private val pages = ConcurrentHashMap<Int, CachedPage>()
    private val pageLocks = KeyedMutex<Int>()
    private val pageSemaphore = Semaphore(2)

    private val playIndex = PlayIndex()
    private val historyLock = Mutex()
    private val historyReads = ConcurrentHashMap<Int, TimeMark>()
    @Volatile private var historyFailedAt: TimeMark? = null

    private val retryCounter = MutableStateFlow(0)
    val round: StateFlow<Int> = retryCounter.asStateFlow()

    fun reset() {
        hosts.values.forEach { it.reset() }
        failed.clear()
        pages.clear()
        historyFailedAt = null
        retryCounter.update { it + 1 }
    }

    fun learn(days: Int, events: List<WatchEvent>) {
        playIndex.add(days, events)
        historyReads[days] = time.markNow()
        historyFailedAt = null
    }

    suspend fun get(picture: Picture, cache: ImageCache): ImageResult {
        val enriched = playIndex.enrich(picture)
        readCache(enriched, cache)?.let { return it }
        return inFlight.withLock(enriched.name) {
            readCache(enriched, cache) ?: fetchAndCache(enriched, cache)
        }
    }

    suspend fun prefetch(posters: List<Picture>, cache: ImageCache) =
        withContext(Dispatchers.IO) {
            posters.forEach { get(it, cache) }
            if (servers()?.any { !it.type.openPictures } != true || !ensureHistory(PREFETCH_DAYS, 30.minutes)) return@withContext
            playIndex.latest().filter { pic -> pic.places.none { it is Place.OnServer } }.forEach { get(it, cache) }
        }

    private suspend fun fetchAndCache(picture: Picture, cache: ImageCache): ImageResult {
        val result = resolveAll(picture.places, cache)
        if (!scope.isActive) return result
        when (result) {
            is ImageResult.Found -> {
                if (!result.fromCache) {
                    cache.write(picture.name, result)
                    cache.evictMemory(picture.name)
                    if (picture.alias != null) {
                        cache.write(picture.alias, result)
                        cache.evictMemory(picture.alias)
                    }
                }
            }
            ImageResult.Missing -> {
                cache.write(picture.name, result, picture.places.searchHash())
                cache.evictMemory(picture.name)
            }
            ImageResult.Unavailable -> {
                failed += picture
                (cache.read(picture.name)?.result as? ImageResult.Found)?.let { return it }
            }
        }
        return result
    }

    private fun readCache(picture: Picture, cache: ImageCache): ImageResult? {
        val entry = cache.read(picture.name)
        val result = entry?.result
        return when {
            result is ImageResult.Found && !result.isFallback && entry.age <= maxAge(picture) -> result
            result is ImageResult.Found && entry.age <= maxAge(picture) && picture in failed -> result
            result == ImageResult.Missing && entry.age < 1.days && entry.searchHash == picture.places.searchHash() ->
                picture.places.firstNotNullOfOrNull { place ->
                    (place as? Place.Kept)?.let { cache.read(it.name)?.result as? ImageResult.Found }
                } ?: result
            picture in failed -> result ?: ImageResult.Unavailable
            else -> null
        }
    }

    private fun List<Place>.searchHash(): Int = toString().hashCode()

    private fun maxAge(picture: Picture): Duration = if (picture.places.any { it is Place.FaceOf }) 1.days else 30.days

    private suspend fun resolveAll(places: List<Place>, cache: ImageCache): ImageResult {
        var conclusive = true
        for (place in places) {
            when (val result = resolve(place, cache)) {
                is ImageResult.Found -> return result
                ImageResult.Unavailable -> conclusive = false
                ImageResult.Missing -> Unit
            }
        }
        return if (conclusive) ImageResult.Missing else ImageResult.Unavailable
    }

    private suspend fun resolve(place: Place, cache: ImageCache): ImageResult =
        when (place) {
            is Place.Kept -> cache.read(place.name)?.result as? ImageResult.Found ?: ImageResult.Missing
            is Place.Web -> fetchUrl(place)
            is Place.OnServer -> fetchFromServer(place.serverId) { listOf(place.path) }
            is Place.OnPage -> fetchFromPersonPage(place)
            is Place.InHistory -> fetchFromHistory(place, cache)
            is Place.FaceOf -> fetchAvatar(place.accountId)
        }

    private suspend fun fetchUrl(place: Place.Web): ImageResult =
        when (val reply = download(place.url)) {
            is HttpReply.Image -> ImageResult.Found(reply.bytes, isFallback = place.standIn)
            HttpReply.Missing -> ImageResult.Missing
            else -> ImageResult.Unavailable
        }

    private suspend fun fetchFromServer(serverId: Int, buildPaths: (Server) -> List<String>): ImageResult {
        val server = servers()?.let { list -> list.firstOrNull { it.id == serverId } ?: return ImageResult.Missing }
            ?: return ImageResult.Unavailable
        if (!server.type.openPictures) return ImageResult.Missing
        val paths = buildPaths(server)
        for (baseUrl in listOfNotNull(server.externalUrl, server.url).map { it.trimEnd('/') }.distinct()) {
            val host = hosts.getOrPut(baseUrl) { HostState() }
            var missingCount = 0
            for (path in paths) {
                when (val reply = host.request { download(baseUrl + path) }) {
                    is HttpReply.Image -> return ImageResult.Found(reply.bytes)
                    HttpReply.Missing -> missingCount++
                    HttpReply.ServerError -> Unit
                    HttpReply.Refused, HttpReply.Unreachable -> break
                }
            }
            if (host.verified && missingCount == paths.size) return ImageResult.Missing
        }
        return ImageResult.Unavailable
    }

    private suspend fun fetchAvatar(accountId: Int): ImageResult {
        val viewer = playIndex.viewer(accountId)
            ?: if (ensureHistory(AVATAR_HISTORY_DAYS, 60.minutes)) playIndex.viewer(accountId) ?: return ImageResult.Missing
            else return ImageResult.Unavailable
        return fetchFromServer(viewer.serverId) { server ->
            val legacyPath = "/Users/${viewer.userId}/Images/Primary?maxHeight=480&quality=90"
            when (server.type) {
                ServerType.Jellyfin -> listOf("/UserImage?userId=${viewer.userId}", legacyPath)
                ServerType.Emby -> listOf(legacyPath)
                else -> emptyList()
            }
        }
    }

    private suspend fun fetchFromHistory(place: Place.InHistory, cache: ImageCache): ImageResult {
        val posters =
            playIndex.posters(place).ifEmpty {
                if (place.days > 0 && !ensureHistory(place.days, 1.minutes)) return ImageResult.Unavailable
                playIndex.posters(place)
            }
        var conclusive = true
        for (poster in posters) {
            when (val result = get(poster, cache)) {
                is ImageResult.Found -> return ImageResult.Found(result.bytes, isFallback = result.isFallback)
                ImageResult.Unavailable -> conclusive = false
                ImageResult.Missing -> Unit
            }
        }
        return if (conclusive) ImageResult.Missing else ImageResult.Unavailable
    }

    private suspend fun ensureHistory(days: Int, maxAge: Duration): Boolean =
        historyLock.withLock {
            when {
                historyReads.any { (readDays, at) -> readDays >= days && at.elapsedNow() < maxAge } -> true
                historyFailedAt?.let { it.elapsedNow() < 1.minutes } == true -> false
                else -> {
                    val events =
                        try {
                            history(days)
                        } catch (_: ApiFailure) {
                            null
                        }
                    if (events == null) historyFailedAt = time.markNow()
                    events != null
                }
            }
        }

    private suspend fun fetchFromPersonPage(place: Place.OnPage): ImageResult {
        fun CachedPage.findUrl() =
            details?.recent?.firstOrNull { it.title == place.title }?.poster?.places?.firstNotNullOfOrNull { it as? Place.Web }

        var cached = loadPage(place.accountId) { it.fetchedAt.elapsedNow() < 30.minutes }
        val minTime = place.since.plusSeconds(120)
        if (cached.findUrl() == null && cached.wallTime < minTime) {
            cached = loadPage(place.accountId) { it.wallTime >= minTime || it.fetchedAt.elapsedNow() < 1.minutes }
        }
        if (cached.details == null) return ImageResult.Unavailable
        return fetchUrl(cached.findUrl()?.copy(standIn = true) ?: return ImageResult.Missing)
    }

    private suspend fun loadPage(accountId: Int, isFresh: (CachedPage) -> Boolean): CachedPage =
        pageLocks.withLock(accountId) {
            pages[accountId]?.takeIf { if (it.details == null) it.fetchedAt.elapsedNow() < 1.minutes else isFresh(it) }
                ?: pageSemaphore.withPermit {
                    val details =
                        try {
                            page(accountId)
                        } catch (_: ApiFailure) {
                            null
                        }
                    CachedPage(details, time.markNow(), clock()).also { pages[accountId] = it }
                }
        }

    private suspend fun download(url: String): HttpReply {
        val parsed = url.toHttpUrlOrNull() ?: return HttpReply.Unreachable
        return try {
            val response = httpClient.newCall(Request.Builder().url(parsed).build()).await()
            withContext(Dispatchers.IO) {
                response.use {
                    val contentType = it.header("Content-Type").orEmpty()
                    when {
                        it.code == 400 || it.code == 404 || it.code == 410 -> HttpReply.Missing
                        it.code == 429 || it.code >= 500 -> HttpReply.ServerError
                        !it.isSuccessful || !contentType.startsWith("image/") || "svg" in contentType -> HttpReply.Refused
                        it.body.source().request(MAX_DOWNLOAD_BYTES) -> HttpReply.Missing
                        else -> HttpReply.Image(it.body.bytes())
                    }
                }
            }
        } catch (_: IOException) {
            HttpReply.Unreachable
        }
    }

    private sealed interface HttpReply {
        class Image(val bytes: ByteArray) : HttpReply
        data object Missing : HttpReply
        data object ServerError : HttpReply
        data object Refused : HttpReply
        data object Unreachable : HttpReply
    }

    private class HostState {
        private val probeMutex = Mutex()
        @Volatile private var checked = false
        @Volatile private var unreachable = false
        @Volatile var verified = false
            private set

        fun reset() {
            checked = false
            unreachable = false
        }

        suspend fun request(block: suspend () -> HttpReply): HttpReply {
            if (!checked) {
                probeMutex.withLock {
                    if (!checked) return execute(block)
                }
            }
            return if (unreachable) HttpReply.Unreachable else execute(block)
        }

        private suspend fun execute(block: suspend () -> HttpReply): HttpReply {
            val reply = block()
            when (reply) {
                is HttpReply.Image -> {
                    verified = true
                    checked = true
                }
                HttpReply.Missing, HttpReply.ServerError -> checked = true
                HttpReply.Refused, HttpReply.Unreachable -> {
                    checked = true
                    unreachable = true
                }
            }
            return reply
        }
    }

    private class KeyedMutex<K : Any> {
        private class Entry {
            val mutex = Mutex()
            var waiters = 0
        }

        private val locks = HashMap<K, Entry>()

        suspend fun <T> withLock(key: K, block: suspend () -> T): T {
            val entry = synchronized(locks) { locks.getOrPut(key) { Entry() }.also { it.waiters++ } }
            return try {
                entry.mutex.withLock { block() }
            } finally {
                synchronized(locks) { if (--entry.waiters == 0) locks.remove(key) }
            }
        }
    }

    private class PlayIndex {
        private class Batch(val days: Int, val events: List<WatchEvent>)

        private var pending = emptyList<Batch>()
        private val viewers = HashMap<Int, Viewer>()
        private val posters = HashMap<String, Picture>()
        private val byTitle = HashMap<String, MutableList<String>>()
        private var recent = emptyList<Picture>()

        @Synchronized
        fun add(days: Int, events: List<WatchEvent>) {
            pending = pending.filter { it.days > days } + Batch(days, events)
        }

        @Synchronized
        fun viewer(accountId: Int): Viewer? {
            flush()
            return viewers[accountId]
        }

        @Synchronized
        fun posters(place: Place.InHistory): List<Picture> {
            flush()
            return byTitle[titleKey(place.title, place.kind?.name)].orEmpty().mapNotNull(posters::get)
        }

        @Synchronized
        fun enrich(picture: Picture): Picture {
            flush()
            return posters[picture.name] ?: picture
        }

        @Synchronized
        fun latest(): List<Picture> {
            flush()
            return recent
        }

        private fun flush() {
            if (pending.isEmpty()) return
            pending.forEach { batch -> batch.events.sortedBy { it.startedAt }.forEach(::indexEvent) }
            recent = pending.last().events.sortedByDescending { it.startedAt }.take(100).mapNotNull { posters[it.poster?.name] }.distinct()
            pending = emptyList()
        }

        private fun indexEvent(event: WatchEvent) {
            if (event.accountId != null && event.viewer != null) viewers[event.accountId] = event.viewer
            val poster = event.poster ?: return
            if (poster.places.any { it is Place.InHistory }) return
            posters.merge(poster.name, poster) { old, newest -> newest.copy(places = mergePlaces(newest.places, old.places)) }
            for (key in setOf(titleKey(event.counted, event.kind.name), titleKey(event.title, null))) {
                val names = byTitle.getOrPut(key) { ArrayList(1) }
                if (names.firstOrNull() == poster.name) continue
                names.remove(poster.name)
                names.add(0, poster.name)
                if (names.size > MAX_PER_TITLE) names.removeAt(MAX_PER_TITLE)
            }
        }

        private fun mergePlaces(newest: List<Place>, old: List<Place>): List<Place> {
            val (pages, others) = (newest + old).distinct().partition { it is Place.OnPage }
            val uniquePages = pages.distinctBy { (it as Place.OnPage).accountId }.take(MAX_PER_TITLE)
            val insertAt = newest.indexOfFirst { it is Place.OnPage }.let { if (it < 0) others.size else it }
            return others.take(insertAt) + uniquePages + others.drop(insertAt)
        }

        private fun titleKey(title: String, kind: String?) = "${kind.orEmpty()}|$title"

        private companion object {
            const val MAX_PER_TITLE = 4
        }
    }

    private companion object {
        const val PREFETCH_DAYS = 3
        const val AVATAR_HISTORY_DAYS = 30
        const val MAX_DOWNLOAD_BYTES = 16L * 1024 * 1024
    }
}
