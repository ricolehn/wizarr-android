package io.github.ricolehn.wizarr.ui

import androidx.activity.BackEventCompat
import androidx.compose.ui.test.hasSetTextAction
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeBackShots : AppStage() {
    private val back
        get() = rule.activity.onBackPressedDispatcher

    private fun at(progress: Float) = BackEventCompat(progress * 800f, 900f, progress, BackEventCompat.EDGE_LEFT)

    private fun swipe(name: String, dark: Boolean, stays: Boolean = false, place: Navigator.() -> Unit) {
        open(dark, place = place)
        val top = navigator.current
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

    @Test fun newInvite() = swipe("new-invite", dark = false) { open(Route.NewInvite()) }

    @Test fun newInviteStays() = swipe("new-invite", dark = false, stays = true) { open(Route.NewInvite()) }

    @Test fun newInviteFromInvites() = swipe("new-invite-dark", dark = true) { jump(Tab.Invites, Route.NewInvite()) }

    @Test fun tab() = swipe("tab", dark = false) { select(Tab.People) }

    @Test
    fun newInviteIsStillItselfUnderTheFinger() {
        open(dark = false) { open(Route.NewInvite()) }
        fun field() = rule.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot
        val page = picture("whole/page")
        val start = field()

        fun differs(name: String): Float {
            val now = picture("whole/$name")
            val place = field()
            val scale = place.width / start.width
            var all = 0
            var other = 0
            for (y in 8 until start.bottom.toInt() step 3) for (x in 8 until page.width - 8 step 3) {
                val shownX = (place.left + (x - start.left) * scale).roundToInt()
                val shownY = (place.top + (y - start.top) * scale).roundToInt()
                if (shownX !in 0 until now.width || shownY !in 0 until now.height) continue
                all++
                if (far(page.getRGB(x, y), now.getRGB(shownX, shownY))) other++
            }
            return other.toFloat() / all
        }
        rule.runOnUiThread { back.dispatchOnBackStarted(at(0f)) }
        rule.waitForIdle()
        listOf(0.1f, 0.3f, 0.6f).forEach { progress ->
            rule.runOnUiThread { back.dispatchOnBackProgressed(at(progress)) }
            rule.waitForIdle()
            repeat(4) { rule.mainClock.advanceTimeByFrame() }
            assertEquals("held at $progress", 0f, differs("held-${(progress * 100).toInt()}"), SLIGHT)
        }
        rule.runOnUiThread { back.onBackPressed() }
        repeat(6) { frame ->
            rule.mainClock.advanceTimeByFrame()
            assertEquals("frame $frame after it was let go", 0f, differs("gone-$frame"), SLIGHT)
        }
    }

    private fun takesItsTime(name: String, place: Navigator.() -> Unit) {
        open(dark = false, place = place)
        rule.runOnUiThread { back.dispatchOnBackStarted(at(0f)) }
        for (step in 1..10) {
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
            rule.runOnUiThread { back.dispatchOnBackProgressed(at(step / 10f)) }
        }
        rule.waitForIdle()
        rule.runOnUiThread { back.onBackPressed() }
        repeat(6) { rule.mainClock.advanceTimeByFrame() }
        val leaving = picture("far/$name")
        settle()
        val over = picture("far/$name-over")
        val points = (0 until leaving.height * 4 / 5 step 3).flatMap { y -> (0 until leaving.width step 3).map { x -> x to y } }
        val seen = points.count { (x, y) -> far(leaving.getRGB(x, y), over.getRGB(x, y)) }.toFloat() / points.size
        assertTrue("only $seen of the page is left", seen > LEFT)
    }

    @Test fun newInviteTakesItsTime() = takesItsTime("new-invite") { open(Route.NewInvite()) }

    @Test fun playTakesItsTime() = takesItsTime("play") { jump(Tab.Activity); open(Route.History()); open(latestPlay) }

    @Test fun personTakesItsTime() = takesItsTime("person") { jump(Tab.People, Route.Person("noah@example.com")) }

    @Test
    fun atTheRootTheSystemTakesOver() {
        open(dark = false)
        fun ours() = rule.runOnUiThread { back.hasEnabledCallbacks() }
        assertFalse("at the start", ours())
        go { open(Route.Settings) }
        settle()
        assertTrue("on a page", ours())
        rule.runOnUiThread { back.onBackPressed() }
        settle()
        assertEquals(Route.Home, navigator.current)
        assertFalse("back at the start", ours())
        go { select(Tab.People) }
        settle()
        assertTrue("on another tab", ours())
    }

    private fun picture(name: String): BufferedImage {
        rule.shoot("swipe/$name")
        return ImageIO.read(File(folder, "swipe/$name.png"))
    }

    private fun far(one: Int, other: Int) = (0..16 step 8).any { abs((one shr it and 255) - (other shr it and 255)) > 80 }

    private companion object {

        const val SLIGHT = 0.05f

        const val LEFT = 0.01f
    }
}
