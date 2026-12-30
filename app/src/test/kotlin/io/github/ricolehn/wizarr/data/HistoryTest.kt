package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.Viewer
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.PlayDto
import io.github.ricolehn.wizarr.data.net.WebPages
import java.time.Instant
import kotlin.system.measureTimeMillis
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun read(text: String): List<WatchEvent> = json.decodeFromString(ListSerializer(PlayDto.serializer()), text).mapNotNull { it.toModel() }

    private fun play(vararg fields: Pair<String, String>): WatchEvent =
        read("""[{"id": 1, "started_at": "2026-12-27T19:00:00", ${fields.joinToString { (name, value) -> "\"$name\": $value" }}}]""").single()

    @Test
    fun recordedPlays() {
        val plays = read(upstream("history.json")).associateBy { it.id }
        with(plays.getValue(1)) {
            assertEquals("Midnight at the Orrery", title)
            assertEquals(MediaKind.Movie, kind)
            assertEquals(1, accountId)
            assertEquals(Viewer(1, "3db47e3b06c056c5b4143d5262d36e5c"), viewer)

            assertEquals("art|1|/Items/midnight/Images/Primary|", poster!!.name)
            assertEquals(Place.OnServer(1, "/Items/midnight/Images/Primary?maxHeight=480&quality=90"), poster.places.first())
            assertTrue(poster.places.any { it is Place.OnPage && it.accountId == 1 && it.title == title })
        }
        with(plays.getValue(9)) {

            assertEquals("Harbor Nine · S3 E4", title)
            assertEquals("Harbor Nine", counted)
            assertNull(poster!!.alias)
        }
    }

    @Test
    fun playsOnPlex() {
        val episode =
            play(
                "server_id" to "2",
                "wizarr_user_id" to "7",
                "media_title" to "\"Harbor Nine S02E05 - Low Tide\"",
                "media_type" to "\"episode\"",
                "artwork_url" to "\"http://plex:32400/photo/:/transcode?height=300&width=300&url=/library/metadata/77/thumb/1766&minSize=1\"",
            )
        assertEquals("Harbor Nine S02E05 - Low Tide", episode.title)
        assertEquals("art|2|/photo/:/transcode|/library/metadata/77/thumb/1766", episode.poster!!.name)
        assertEquals("scene|Harbor Nine", episode.poster.alias)
        assertEquals(
            listOf(
                Place.Kept("show|Harbor Nine"),
                Place.Kept("scene|Harbor Nine"),
                Place.OnPage(7, "Harbor Nine S02E05 - Low Tide", Instant.parse("2026-12-27T19:00:00Z")),
            ),
            episode.poster.places,
        )

        assertEquals(Picture.nameOfShow("Harbor Nine"), Picture.nameOfShow(Picture.showOf("Harbor Nine S11E105")!!))
        assertNull(Picture.showOf("Area S51"))
        assertNull(Picture.showOf("The Last Lighthouse"))
        assertEquals("Harbor Nine", Picture.showOf("Harbor Nine · S3 E4"))
    }

    @Test
    fun importedPlays() {
        val film = play("server_id" to "1", "media_title" to "\"Glass Orchard\"", "media_type" to "\"movie\"")
        assertEquals(listOf(Place.InHistory("Glass Orchard", MediaKind.Movie, 0)), film.poster!!.places)
        assertNull(film.viewer)
        assertNull(play("media_type" to "\"movie\"").poster)
        assertEquals(Place.InHistory("Glass Orchard", MediaKind.Movie, 0), play("media_title" to "\"Glass Orchard\"", "media_type" to "\"movie\"", "artwork_url" to "\"thumb.jpg\"").poster!!.places.single())
    }

    @Test
    fun otherServers() {
        fun place(address: String) = play("server_id" to "3", "media_title" to "\"A\"", "artwork_url" to "\"$address\"").poster!!.places.firstOrNull()
        assertEquals(Place.OnServer(3, "/api/items/li_1/cover?width=480"), place("http://books:13378/api/items/li_1/cover?token=secret"))
        assertEquals(Place.OnServer(3, "/assets/romm/resources/roms/1/1/cover/big.png"), place("http://romm/assets/romm/resources/roms/1/1/cover/big.png?ts=1"))

        assertEquals(Place.OnServer(3, "/Items/9/Images/Primary?maxHeight=480&quality=90"), place("https://example.com/jellyfin/Items/9/Images/Primary?quality=90"))
        assertNull(place("http://komga/api/v1/series/9/thumbnail"))
    }

    @Test
    fun howItWasPlayed() {
        val play = read(upstream("history.json")).first { it.active }
        assertEquals(PlayMethod.Remux, play.method)
        assertEquals("jellyfin-session-2", play.session)
        assertEquals(1, play.serverId)
        assertEquals(
            PlayDetails("Swiftfin", "1.0", "iPad Pro", null, "192.0.2.12", "1080p HEVC SDR", "hevc", "aac", "mp4"),
            play.details.copy(platform = null),
        )

        fun method(vararg fields: Pair<String, String>) = play(*fields).method
        assertEquals(PlayMethod.Direct, method("metadata" to """{"play_method": "DirectPlay"}"""))
        assertEquals(PlayMethod.Remux, method("metadata" to """{"play_method": "DirectStream"}"""))
        assertEquals(PlayMethod.Transcode, method("transcoding_info" to """{"is_transcoding": true, "direct_play": false}"""))
        assertEquals(PlayMethod.Direct, method("transcoding_info" to """{"is_transcoding": false, "direct_play": true}"""))
        assertEquals(PlayMethod.Remux, method("transcoding_info" to """{"is_transcoding": false, "direct_play": false}"""))
        assertNull(method("transcoding_info" to "{}"))
        assertNull(method("media_title" to "\"Glass Orchard\""))
    }

    @Test
    fun oddDetails() {
        val odd = listOf("null", "7", "true", "\"\"", "\"Unknown\"", "[]", "[1, {}]", "{}", """{"play_method": [], "video_codec": {"name": "hevc"}, "is_transcoding": 1}""")
        for (value in odd) {
            val play = play(*listOf("session_id", "ip_address", "platform", "player_version", "metadata", "transcoding_info").map { it to value }.toTypedArray())
            assertNull("$value", play.method)
            assertNull("$value", play.details.video)
        }
    }

    @Test
    fun theStreamOfAPlay() {
        val streams = WebPages.nowPlaying(upstream("now-playing.html"), "https://example.com/".toHttpUrl(), readAt = 7)
        val play = read(upstream("history.json")).first { it.active }
        assertEquals("jellyfin-session-2", play.among(streams)?.session)
        assertNull(play.copy(active = false).among(streams))
        assertNull(play.copy(session = null).among(streams))
        assertNull(play.among(emptyList()))
        assertNull("the next film in the same session", play.copy(title = "Glass Orchard", counted = "Glass Orchard").among(streams))

        fun episode(title: String) = play.copy(title = title, counted = "Harbor Nine")
        fun stream(title: String) = listOf(streams.first().copy(title = title, session = play.session))
        assertNotNull(episode("Harbor Nine · S2 E5").among(stream("Harbor Nine S02E05 - Low Tide")))
        assertNull(episode("Harbor Nine · S2 E5").among(stream("Harbor Nine S02E06 - High Tide")))
        assertNotNull("the server knows only the show", episode("Harbor Nine").among(stream("Harbor Nine S02E05 - Low Tide")))
    }

    @Test
    fun aVeryLongHistory() {
        val lines = upstream("history.json").trim().removePrefix("[").removeSuffix("]")
        val text = List(3_000) { lines }.joinToString(",", "[", "]")
        read(text)
        val time = measureTimeMillis { assertEquals(18_000, read(text).size) }
        println("18000 plays (${text.length / 1_000_000} MB) in $time ms")
        assertTrue("It took $time ms", time < 4_000)
    }
}
