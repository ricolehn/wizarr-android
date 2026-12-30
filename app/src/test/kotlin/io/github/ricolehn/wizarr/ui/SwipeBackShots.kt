package io.github.ricolehn.wizarr.ui

import androidx.activity.BackEventCompat
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeBackShots : AppStage() {
    private fun swipe(name: String, dark: Boolean, stays: Boolean = false, place: Navigator.() -> Unit) {
        open(dark, place = place)
        val top = navigator.current
        val back = rule.activity.onBackPressedDispatcher
        fun at(progress: Float) = BackEventCompat(progress * 800f, 900f, progress, BackEventCompat.EDGE_LEFT)
        rule.runOnUiThread { back.dispatchOnBackStarted(at(0f)) }
        rule.mainClock.advanceTimeByFrame()
        listOf(0.15f, 0.4f, 0.7f).forEach { progress ->
            rule.runOnUiThread { back.dispatchOnBackProgressed(at(progress)) }
            repeat(4) { rule.mainClock.advanceTimeByFrame() }
            rule.shoot("swipe/$name-${(progress * 100).toInt()}")
        }
        if (stays) {
            rule.runOnUiThread { back.dispatchOnBackCancelled() }
            settle()
            assertEquals(top, navigator.current)
            return rule.shoot("swipe/$name-stays")
        }
        rule.runOnUiThread { back.onBackPressed() }
        repeat(6) { frame ->
            rule.mainClock.advanceTimeBy(48)
            rule.shoot("swipe/$name-end$frame")
        }
        settle()
        assertEquals(false, navigator.current == top)
        rule.shoot("swipe/$name-over")
    }

    @Test fun person() = swipe("person", dark = false) { jump(Tab.People, Route.Person("noah@example.com")) }

    @Test fun invite() = swipe("invite", dark = true) { jump(Tab.Invites, Route.Invite(1)) }

    @Test fun playing() = swipe("playing", dark = true) { open(Route.Playing("demo-0")) }

    @Test fun play() = swipe("play", dark = false) { jump(Tab.Activity); open(Route.History()); open(latestPlay) }

    @Test fun onlyALook() = swipe("look", dark = true, stays = true) { open(Route.Servers) }

    @Test fun settings() = swipe("settings", dark = false) { open(Route.Settings) }
}
