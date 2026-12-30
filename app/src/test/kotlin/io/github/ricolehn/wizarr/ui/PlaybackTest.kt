package io.github.ricolehn.wizarr.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.WizarrSession
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import java.net.SocketTimeoutException
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@Config(qualifiers = SCROLL)
class PlaybackTest : AppStage() {
    private var streams: List<NowPlaying>? = null
    private var plays: List<WatchEvent>? = null

    override val session =
        object : WizarrSession by backend {
            override suspend fun nowPlaying() = streams ?: backend.nowPlaying()

            override suspend fun history(days: Int) = plays ?: backend.history(days)
        }

    private val film by lazy { runBlocking { backend.nowPlaying() }.first() }

    private val running
        get() = play(active = true)

    private fun play(active: Boolean) =
        WatchEvent(
            900,
            film.title,
            MediaKind.Movie,
            "olivia",
            now.minusSeconds(2_700),
            Duration.ofMinutes(if (active) 118 else 45),
            "Living Room TV",
            active,
            poster = film.poster,
            session = film.session,
            serverId = 1,
            details = PlayDetails("Jellyfin Android TV", "0.19.4", "Living Room TV", address = "192.0.2.12"),
        )

    private fun tap(title: String) {
        rule.onAllNodes((hasText(title) or hasContentDescription(title, substring = true)) and hasClickAction()).onFirst().performClick()
        settle()
    }

    private fun shows(text: String) = rule.onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    private fun says(vararg texts: String) = texts.forEach { assertTrue("\"$it\" is missing", shows(it)) }

    private fun says(@StringRes text: Int) = says(text(text))

    private fun hides(vararg texts: String) = texts.forEach { assertTrue("\"$it\" is there", !shows(it)) }

    private fun refresh() {
        runBlocking { repository.nowPlaying.refresh() }
        settle()
    }

    private val left
        get() = text(R.string.playback_left, "").trim()

    private val ends
        get() = text(R.string.playback_ends, "").trim()

    @Test
    fun aCardOpensThePlayback() {
        open()
        tap(film.title)
        assertEquals(Route.Playing(film.id), navigator.current)
        tap("olivia")
        assertTrue("${navigator.current}", navigator.current is Route.Person)
        go { back() }
        settle()
        says("1:58:00")
        tap("Northlight Cinema")
        assertEquals(Route.Server(1), navigator.current)
        go { back(); back() }
        assertEquals(Route.Home, navigator.current)
    }

    @Test
    fun aRowOpensThePlay() {
        open { jump(Tab.Activity, Route.History()) }
        tap("Harbor Nine")
        val play = (navigator.current as Route.Play).event
        assertEquals("theo", play.person)
        says("Harbor Nine", "Chrome", format(play), text(R.string.stat_watch_time))
        hides(text(R.string.now_playing), left)
        tap("theo")
        assertTrue("${navigator.current}", navigator.current is Route.Person)
        go { back(); back() }
        assertEquals(Route.History(), navigator.current)
    }

    private fun format(play: WatchEvent) = "${play.watched!!.toMinutes()} min"

    @Test
    fun theLatestOpenToo() {
        open { select(Tab.Activity) }
        val latest = runBlocking { backend.history(7) }.first()
        rule.onAllNodes(hasText(latest.title) and hasText(latest.device!!, substring = true) and hasClickAction()).onFirst().performClick()
        settle()
        assertEquals(latest, (navigator.current as Route.Play).event)
    }

    @Test
    fun followsTheStream() {
        streams = listOf(film)
        open { open(Route.Playing(film.id)) }
        says("44:50", "1:58:00", "1:13:10", left, ends)
        ShadowSystemClock.advanceBy(Duration.ofSeconds(5))
        settle()
        says("44:55", "1:13:05")

        streams = listOf(film.copy(state = PlayState.Paused, positionMs = 3_600_000))
        refresh()
        says(R.string.now_playing_paused)
        says("1:00:00", "58:00")
        hides(ends)

        streams = emptyList()
        refresh()
        says(R.string.playback_ended)
        says("1:00:00", "olivia")
        hides(left, ends)

        streams = listOf(film)
        refresh()
        says(R.string.now_playing)
        hides(text(R.string.playback_ended))
    }

    @Test
    fun knowsMoreFromTheHistory() {
        streams = listOf(film)
        plays = listOf(running)
        open { open(Route.Playing(film.id)) }
        says("44:50", text(R.string.playback_started), "192.0.2.12", "Jellyfin Android TV 0.19.4")
        hides(text(R.string.stat_watch_time))
        streams = emptyList()
        plays = listOf(play(active = false))
        refresh()
        says(R.string.playback_ended)
        says("192.0.2.12")

        streams = listOf(film.copy(title = "Glass Orchard"))
        refresh()
        says("Glass Orchard")
        hides("192.0.2.12", film.title)
    }

    private fun longNames(scale: Float) {
        val long =
            film.copy(
                title = "The Extraordinary Adventures of the Lighthouse Keeper S02E05 - The Night the Storm Came In",
                server = "Northlight Cinema in the Basement",
                details =
                    PlayDetails(
                        "Jellyfin for Android TV",
                        device = "Samsung QE65S95D in the Living Room",
                        quality = "4K HEVC Dolby Vision Profile 8.1 HDR10+",
                        video = "hevc",
                        audio = "truehd",
                        container = "mov,mp4,m4a,3gp,3g2,mj2",
                    ),
            )
        val more = running.details.copy(version = "0.19.4-beta.2", platform = "Android 14", address = "2001:db8:85a3:8d3:1319:8a2e:370:7348")
        streams = listOf(long)
        plays = listOf(running.copy(title = long.title, details = more))
        open(fontScale = scale) { open(Route.Playing(film.id)) }
        rule.shoot("playing-long-$scale")
        says("2001:")
        assertEquals("", rule.textProblems().joinToString("\n"))
    }

    @Config(qualifiers = "w360dp-h3200dp-xhdpi")
    @Test fun longNames() = longNames(1f)

    @Config(qualifiers = "w360dp-h3200dp-xhdpi")
    @Test fun longNamesLarge() = longNames(2f)

    @Test
    fun aStreamThatIsOver() {
        streams = emptyList()
        open { open(Route.Playing(film.id)) }
        says(R.string.playback_gone)
    }

    @Test
    fun withoutASession() {
        open { open(Route.Playing(film.id)) }
        trouble = ApiFailure.SessionEnded()
        refresh()
        says(R.string.live_off)
        says(R.string.live_ended_text)
        says(R.string.sign_in)
        hides(text(R.string.playback_ended))
        rule.shoot("playing-signed-out")
    }

    @Test
    fun withoutAConnection() {
        open { open(Route.Playing(film.id)) }
        trouble = ApiFailure.Offline(ApiFailure.Offline.Kind.Timeout, SocketTimeoutException("timeout"))
        refresh()
        says(R.string.failure_offline)
        says(film.title, "olivia")
        rule.shoot("playing-offline")
        trouble = null
        refresh()
        hides(text(R.string.failure_offline))
    }

    @Test
    fun aPlayThatStillRuns() {
        streams = listOf(film)
        plays = listOf(running)
        open { jump(Tab.Activity, Route.Play(running)) }
        says(R.string.now_playing)
        says("44:50", left, text(R.string.playback_started))
        hides(text(R.string.stat_watch_time))

        streams = emptyList()
        plays = listOf(play(active = false))
        refresh()
        says(R.string.stat_watch_time)
        says("45 min")
        hides(text(R.string.now_playing), "44:50")
    }

    @Test
    fun aPlayThatIsNoLongerInTheHistory() {
        streams = emptyList()
        plays = emptyList()
        open { jump(Tab.Activity, Route.Play(running)) }
        says(film.title, text(R.string.playback_started))
        hides(text(R.string.now_playing), text(R.string.stat_watch_time))
    }

    @Test
    fun theHistoryIsLate() {
        streams = listOf(film)
        plays = emptyList()
        open { open(Route.Playing(film.id)) }
        hides(text(R.string.playback_started))
        plays = listOf(running)
        settle(61_000)
        says(R.string.playback_started)
    }

    @Test
    fun aRunningPlayWithoutItsStream() {
        streams = emptyList()
        plays = listOf(running)
        open { jump(Tab.Activity, Route.Play(running)) }
        says(R.string.now_playing)
        hides(left, text(R.string.stat_watch_time))
    }
}
