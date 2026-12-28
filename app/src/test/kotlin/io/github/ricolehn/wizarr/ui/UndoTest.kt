package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.Lifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class UndoTest : AppStage() {
    private fun exists(id: Int) = runBlocking { backend.invites().any { it.id == id } }

    private fun swipeAway() {
        open { jump(Tab.Invites) }
        rule.onAllNodes(hasText("Paul")).onFirst().performTouchInput { swipeLeft() }
        settle()
    }

    @Test
    fun undo() {
        swipeAway()
        assertEquals(true, exists(1))
        rule.onNode(hasText(text(R.string.undo))).performClick()
        settle()
        rule.onNode(hasText("Paul")).assertExists()
        settle(20_000)
        assertEquals(true, exists(1))
    }

    @Test
    fun time() {
        swipeAway()
        rule.onNode(hasText("Paul")).assertDoesNotExist()
        settle(20_000)
        assertEquals(false, exists(1))
    }

    @Test
    fun leavingTheApp() {
        swipeAway()
        assertEquals(true, exists(1))
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        settle()
        assertEquals(false, exists(1))
    }

    @Test
    fun goingBackDuringTheTearing() {
        open { jump(Tab.Invites, Route.Invite(1)) }
        rule.mainClock.autoAdvance = true
        rule.onNode(hasText(text(R.string.invite_delete))).performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNode(hasText(text(R.string.invite_delete))).performClick()
        settle(100)
        rule.onAllNodes(hasContentDescription(text(R.string.back))).onFirst().performClick()
        settle(20_000)
        assertEquals(listOf<Route>(Route.Invites), navigator.stack(Tab.Invites).toList())
        assertEquals(false, exists(1))
    }
}
