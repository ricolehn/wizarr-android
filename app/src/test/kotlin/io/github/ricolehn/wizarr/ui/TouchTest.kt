package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowSystemClock

class TouchTest : AppStage() {
    private fun pause(millis: Long) = rule.mainClock.advanceTimeBy(millis)

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        rule.onRoot().performTouchInput(block)
        rule.waitForIdle()
    }

    private fun tap(at: Offset) {
        touch { down(at) }
        pause(48)
        touch { up() }
    }

    private fun place(text: String): Rect = rule.onAllNodes(hasText(text) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot

    private val arrow
        get() = rule.onAllNodes(hasContentDescription(text(R.string.back))).onFirst().fetchSemanticsNode().boundsInRoot.center

    private val ben = Route.Person("account:14")

    @Test
    fun goesBackWhileTheScreenIsStillComingIn() {
        open { jump(Tab.People, ben) }
        val back = arrow
        go { select(Tab.People) }
        settle()
        tap(place("ben").center)
        assertEquals(ben, navigator.current)
        pause(QUICK)
        tap(back)
        assertEquals(Route.People, navigator.current)
    }

    @Test
    fun opensTheNextOneWhileTheScreenIsStillLeaving() {
        open { select(Tab.People) }
        val hugo = place("hugo").center
        go { open(ben) }
        settle()
        tap(arrow)
        assertEquals(Route.People, navigator.current)
        pause(QUICK)
        tap(hugo)
        assertTrue("${navigator.current}", navigator.current is Route.Person)
    }

    private fun scrollsAfter(tab: Tab, what: String, leave: Navigator.() -> Unit, place: Navigator.() -> Unit) {
        open { select(tab) }
        val start = place(what).top
        go(place)
        settle()
        go(leave)
        pause(QUICK)
        touch { down(Offset(width * 0.5f, height * 0.6f)) }
        repeat(8) {
            touch { moveBy(Offset(0f, -40f)) }
            rule.mainClock.advanceTimeByFrame()
        }
        val moved = start - place(what).top
        assertTrue("moved by $moved", moved > 150f)
        touch { up() }
        settle()
    }

    @Test
    fun opensSomebodyWhileNewInviteIsStillShrinking() {
        open()
        val noah = place("Noah").let { Offset(it.left + 60f, it.center.y) }
        go { open(Route.NewInvite()) }
        settle()
        go { back() }
        pause(QUICK)
        tap(noah)
        assertTrue("${navigator.current}", navigator.current is Route.Person)
    }

    @Test fun scrollsRightAfterGoingBack() = scrollsAfter(Tab.People, "ben", { back() }) { open(ben) }

    @Test fun scrollsRightAfterChangingTheTab() = scrollsAfter(Tab.Home, text(R.string.stat_watch_time), { select(Tab.Home) }) { select(Tab.People) }

    @Test
    fun doubleTapOpensOnly() {
        open { jump(Tab.People, ben) }
        val button = rule.onAllNodes(hasText(plural(R.plurals.add_days, 30))).onFirst().fetchSemanticsNode().boundsInRoot.center
        val before = repository.accounts.state.value.value
        go { select(Tab.People) }
        settle()
        tap(button)
        assertTrue("there is a row at $button", navigator.current is Route.Person)
        pause(DOUBLE)
        tap(button)
        settle()
        assertEquals(before, repository.accounts.state.value.value)
    }

    @Test
    fun doubleTapGoesBackOnce() {
        open { open(Route.Settings); open(Route.Servers) }
        val back = arrow
        tap(back)
        pause(DOUBLE)
        tap(back)
        settle()
        assertEquals(Route.Settings, navigator.current)

        go { open(Route.Servers) }
        settle()
        tap(back)
        pause(QUICK)
        tap(back)
        settle()
        assertEquals(Route.Home, navigator.current)
    }

    @Test
    fun addsDaysAsOftenAsSomebodyMeansIt() {
        open { jump(Tab.People, Route.Person("noah@example.com")) }
        fun end() = repository.accounts.state.value.value!!.filter { it.email == "noah@example.com" }.mapNotNull { it.expires }.min()
        val before = end()
        val button = place(plural(R.plurals.add_days, 7)).center
        fun days() = Duration.between(before, end()).toDays()
        tap(button)
        assertEquals(7, days())
        pause(DOUBLE)
        ShadowSystemClock.advanceBy(Duration.ofMillis(DOUBLE))
        tap(button)
        assertEquals("a double tap", 7, days())

        rule.onNode(hasText(plural(R.plurals.add_days, 30)) and hasClickAction()).assertIsEnabled()
        pause(500)
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        tap(button)
        assertEquals("another tap", 14, days())
        pause(500)
        ShadowSystemClock.advanceBy(Duration.ofMillis(500))
        tap(place(plural(R.plurals.add_days, 30)).center)
        assertEquals("another button", 44, days())
    }

    private val chart
        get() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).fetchSemanticsNode()

    private fun drag(from: Offset, step: Offset) {
        touch { down(from) }
        repeat(14) {
            touch { moveBy(step) }
            rule.mainClock.advanceTimeByFrame()
        }
        touch { up() }
        settle()
    }

    @Test
    fun chartKnowsWhatAFingerMeans() {
        open { select(Tab.Activity) }
        fun word() = chart.config[SemanticsProperties.StateDescription]
        val middle = chart.boundsInRoot.center
        val today = word()
        val top = chart.boundsInRoot.top
        drag(middle, Offset(-10f, -12f))
        assertEquals("nothing is chosen", today, word())
        assertTrue("the page has moved: ${top - chart.boundsInRoot.top}", top - chart.boundsInRoot.top > 60f)
        go { select(Tab.Activity) }
        settle()
        assertEquals("back at the top", top, chart.boundsInRoot.top, 1f)
        drag(middle, Offset(12f, 4f))
        val read = word()
        assertNotEquals("a bar is chosen", today, read)
        assertEquals("the page stays", top, chart.boundsInRoot.top, 1f)
        tap(Offset(chart.boundsInRoot.left + 40f, middle.y))
        settle()
        assertNotEquals("a tap chooses another one", read, word())
    }

    private companion object {

        const val QUICK = 220L

        const val DOUBLE = 90L
    }
}
