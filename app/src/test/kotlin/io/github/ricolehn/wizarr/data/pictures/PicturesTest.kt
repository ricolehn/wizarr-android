package io.github.ricolehn.wizarr.data.pictures

import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.RecentTitle
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.model.Viewer
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okio.Buffer
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PicturesTest {
    @get:Rule val folder = TemporaryFolder()

    private class MockImageServer : Dispatcher() {
        val server = MockWebServer().also { it.dispatcher = this }
        val images = HashMap<String, String>()
        val requested = CopyOnWriteArrayList<String>()
        var defaultStatus = 404
        var contentType = "image/webp"
        var delayMs = 0L

        val url: String
            get() = server.url("").toString().trimEnd('/')

        override fun dispatch(request: RecordedRequest): MockResponse {
            requested += request.target
            assertEquals("Image requests must not send auth headers", emptySet<String>(), request.headers.names() - ALLOWED_HEADERS)
            if (delayMs > 0) Thread.sleep(delayMs)
            val body = images[request.target] ?: return MockResponse(defaultStatus)
            return MockResponse.Builder().setHeader("Content-Type", contentType).body(Buffer().writeUtf8(body)).build()
        }
    }

    private val internal = MockImageServer()
    private val externalServer = MockImageServer()
    private val web = MockImageServer()

    private val time = TestTimeSource()
    private var now = Instant.parse("2026-12-27T19:30:00Z")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val memory = MemoryCache.Builder().maxSizeBytes(1_000_000).build()
    private val cache by lazy {
        val disk = DiskCache.Builder().directory(folder.root.toOkioPath()).maxSizeBytes(1_000_000).build()
        ImageCache(disk, memory, clock = { now.toEpochMilli() })
    }

    private var serverType = ServerType.Jellyfin
    private var hasExternalUrl = false
    private var plays: List<WatchEvent>? = emptyList()
    private val historyQueries = CopyOnWriteArrayList<Int>()
    private val pages = HashMap<Int, List<RecentTitle>>()
    private val openedPages = CopyOnWriteArrayList<Int>()

    private val loader by lazy {
        lateinit var instance: PictureLoader
        instance =
            PictureLoader(
                OkHttpClient(),
                scope,
                servers = { listOf(Server(1, "Cinema", serverType, internal.url, externalUrl = externalServer.url.takeIf { hasExternalUrl })) },
                history = { days ->
                    historyQueries += days
                    plays?.also { instance.learn(days, it) }
                },
                page = { id ->
                    openedPages += id
                    pages[id]?.let { recent -> PersonDetails(emptyMap(), recent) } ?: throw ApiFailure.NotFound("Not found")
                },
                clock = { now },
                time = time,
            )
        instance
    }

    private fun advance(duration: kotlin.time.Duration) {
        time += duration
        now += Duration.ofMillis(duration.inWholeMilliseconds)
    }

    @Before
    fun setUp() = listOf(internal, externalServer, web).forEach { it.server.start() }

    @After
    fun tearDown() {
        scope.cancel()
        listOf(internal, externalServer, web).forEach { it.server.close() }
    }

    private fun fetch(picture: Picture): String? = runBlocking {
        when (val result = loader.get(picture, cache)) {
            is ImageResult.Found -> result.bytes.decodeToString() + if (result.isFallback) "?" else ""
            ImageResult.Missing -> "-"
            ImageResult.Unavailable -> null
        }
    }

    private fun poster(item: String) = Picture("art|1|$item", Place.OnServer(1, "/Items/$item/Images/Primary?maxHeight=480"))

    private fun MockImageServer.addPoster(item: String, content: String = item) {
        images["/Items/$item/Images/Primary?maxHeight=480"] = content
    }

    private fun play(title: String, poster: Picture, account: Int? = null, at: Instant = now, kind: MediaKind = MediaKind.Movie) =
        WatchEvent(1, title, kind, "olivia", at, null, null, false, poster = poster, accountId = account, viewer = account?.let { Viewer(1, "user-$it") })

    @Test
    fun servesCachedImageWithoutNetwork() {
        internal.addPoster("glass")
        assertEquals("glass", fetch(poster("glass")))
        assertEquals("glass", fetch(poster("glass")))
        assertEquals(1, internal.requested.size)
    }

    @Test
    fun deduplicatesConcurrentFetches() = runBlocking {
        internal.addPoster("glass")
        internal.delayMs = 100
        val results = List(12) { async(Dispatchers.IO) { loader.get(poster("glass"), cache) } }.awaitAll()
        assertTrue(results.all { it is ImageResult.Found })
        assertEquals(1, internal.requested.size)
    }

    @Test
    fun prefersExternalUrlOverInternal() {
        hasExternalUrl = true
        externalServer.addPoster("glass")
        assertEquals("glass", fetch(poster("glass")))
        assertEquals(0, internal.requested.size)
        assertEquals("-", fetch(poster("gone")))
        assertEquals(0, internal.requested.size)
    }

    @Test
    fun skipsUnreachableHostUntilReset() = runBlocking {
        hasExternalUrl = true
        externalServer.defaultStatus = 401
        listOf("glass", "copper", "ember", "tidal", "velvet").forEach { internal.addPoster(it) }
        val results = listOf("glass", "copper", "ember", "tidal").map { async(Dispatchers.IO) { loader.get(poster(it), cache) } }.awaitAll()
        assertTrue(results.all { it is ImageResult.Found })
        assertEquals(1, externalServer.requested.size)
        loader.reset()
        fetch(poster("velvet"))
        assertEquals(2, externalServer.requested.size)
    }

    @Test
    fun rejectsNonImageContentType() {
        internal.addPoster("glass", "<html>Please sign in</html>")
        internal.contentType = "text/html"
        assertEquals(null, fetch(poster("glass")))
    }

    @Test
    fun cachesMissingOnlyFromVerifiedServer() {
        assertEquals(null, fetch(poster("glass")))
        internal.addPoster("copper")
        assertEquals("copper", fetch(poster("copper")))
        assertEquals("-", fetch(poster("ember")))
        val before = internal.requested.size
        assertEquals("-", fetch(poster("ember")))
        assertEquals(before, internal.requested.size)
        advance(25.hours)
        internal.addPoster("ember")
        assertEquals("ember", fetch(poster("ember")))
    }

    @Test
    fun retriesFailedImagesOnReset() {
        internal.defaultStatus = 503
        assertEquals(null, fetch(poster("glass")))
        assertEquals(null, fetch(poster("glass")))
        assertEquals(1, internal.requested.size)
        internal.addPoster("glass")
        val round = loader.round.value
        loader.reset()
        assertEquals(round + 1, loader.round.value)
        assertEquals("glass", fetch(poster("glass")))
    }

    @Test
    fun resolvesLockedServerPostersFromPersonPage() {
        serverType = ServerType.Plex
        web.images["/image-proxy?token=1"] = "scene"
        pages[7] = listOf(RecentTitle("Glass Orchard", Picture("recent", Place.Web("${web.url}/image-proxy?token=1", standIn = true)), false))
        val target = Picture("art|1|x", Place.OnPage(7, "Glass Orchard", now))
        advance(3.minutes)
        assertEquals("scene?", fetch(target))
        assertEquals(emptyList<String>(), internal.requested)
        assertEquals("-", fetch(Picture("art|1|y", Place.OnPage(7, "Tidal Machines", now.minusSeconds(3600)))))
        assertEquals(listOf(7), openedPages)

        web.images["/image-proxy?token=2"] = "tidal"
        pages[7] = listOf(RecentTitle("Tidal Machines", Picture("recent", Place.Web("${web.url}/image-proxy?token=2", standIn = true)), false))
        val newer = Picture("art|1|z", Place.OnPage(7, "Tidal Machines", now))
        advance(4.minutes)
        assertEquals("tidal?", fetch(newer))
        assertEquals(listOf(7, 7), openedPages)
    }

    @Test
    fun prefetchesNowPlayingAndLockedServerPosters() {
        serverType = ServerType.Plex
        web.images["/image-proxy?token=1"] = "harbor"
        web.images["/image-proxy?token=2"] = "glass"
        val show = Picture(Picture.nameOfShow("Harbor Nine"), Place.Web("${web.url}/image-proxy?token=1"))
        val film = Picture("playing|Glass Orchard|113", listOf(Place.Web("${web.url}/image-proxy?token=2")), alias = Picture.nameOfFilm("Glass Orchard"))
        runBlocking { loader.prefetch(listOf(show, film), cache) }
        web.images.clear()
        assertEquals("harbor", fetch(Picture("art|1|s", Place.Kept(Picture.nameOfShow("Harbor Nine")), Place.OnPage(7, "Harbor Nine S01E02", now))))
        assertEquals("glass", fetch(Picture("art|1|f", Place.Kept(Picture.nameOfFilm("Glass Orchard")))))
        assertEquals("harbor", fetch(Picture.ofTitle("Harbor Nine", MediaKind.Series, 30)))
        assertEquals("harbor", fetch(Picture.ofTitle("Harbor Nine S03E09 - The Tide", MediaKind.Series, 30)))
    }

    @Test
    fun refreshesExpiredCacheAndKeepsStaleWhenOffline() {
        internal.addPoster("glass", "old")
        assertEquals("old", fetch(poster("glass")))
        internal.addPoster("glass", "new")
        advance((29 * 24).hours)
        assertEquals("old", fetch(poster("glass")))
        assertEquals(1, internal.requested.size)
        advance(48.hours)
        assertEquals("new", fetch(poster("glass")))

        advance((31 * 24).hours)
        loader.reset()
        internal.images.clear()
        internal.defaultStatus = 500
        assertEquals("new", fetch(poster("glass")))
    }

    @Test
    fun resolvesTopTitlesFromHistory() {
        listOf("glass", "copper", "ember").forEach { internal.addPoster(it) }
        plays = listOf("glass", "copper", "ember").map { play(it, poster(it)) }
        assertEquals("glass", fetch(Picture.ofTitle("glass", MediaKind.Movie, 90)))
        assertEquals("copper", fetch(Picture.ofTitle("copper", MediaKind.Movie, 90)))
        assertEquals(listOf(90), historyQueries)
        assertEquals("-", fetch(Picture.ofTitle("gone", MediaKind.Movie, 30)))
        assertEquals(listOf(90), historyQueries)
        plays = null
        assertEquals("glass", fetch(Picture.ofTitle("glass", MediaKind.Movie, 90)))
    }

    @Test
    fun resolvesAvatarsAndRefreshesAfterTtl() {
        plays = listOf(play("glass", poster("glass"), 7), play("glass", poster("glass"), 8))
        internal.images["/UserImage?userId=user-7"] = "olivia"
        internal.images["/Users/user-8/Images/Primary?maxHeight=480&quality=90"] = "theo"
        assertEquals("olivia", fetch(Picture("face 7", Place.FaceOf(7))))
        assertEquals("theo", fetch(Picture("face 8", Place.FaceOf(8))))
        assertEquals("-", fetch(Picture("face 9", Place.FaceOf(9))))
        assertEquals(listOf(30), historyQueries)

        internal.images["/UserImage?userId=user-7"] = "olivia-v2"
        advance(25.hours)
        assertEquals("olivia-v2", fetch(Picture("face 7", Place.FaceOf(7))))

        internal.images.remove("/UserImage?userId=user-7")
        advance(25.hours)
        loader.reset()
        assertEquals("-", fetch(Picture("face 7", Place.FaceOf(7))))
    }

    @Test
    fun skipsCachingAfterScopeCancelled() {
        internal.addPoster("glass")
        scope.cancel()
        assertEquals("glass", fetch(poster("glass")))
        assertEquals(null, cache.read("art|1|glass"))
    }

    private companion object {
        val ALLOWED_HEADERS = setOf("Host", "Connection", "Accept-Encoding", "User-Agent")
    }
}
