package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.ApiFailure.Offline
import java.net.SocketTimeoutException
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryTest : AppStage() {
    private val timeout: ApiFailure = Offline(Offline.Kind.Timeout, SocketTimeoutException())

    private fun top() = rule.onNodeWithText(text(R.string.now_playing)).fetchSemanticsNode().positionInRoot.y

    private fun film(): List<Float> = List(60) { rule.mainClock.advanceTimeByFrame(); top() }

    private fun assertSmooth(way: List<Float>, name: String) {
        val steps = way.zipWithNext { one, other -> abs(other - one) }
        val distance = abs(way.last() - way.first())
        assertTrue("$name moves the page: $way", distance > 60f)
        assertTrue("$name does not jump: $way", steps.max() < distance * 0.3f)
    }

    @Test
    fun theBannerMakesRoomForItself() {
        open()
        val before = top()
        trouble = timeout
        runBlocking { repository.accounts.refresh() }
        rule.waitForIdle()
        assertSmooth(listOf(before) + film(), "The banner")
        rule.onNodeWithText(text(R.string.failure_offline)).assertIsDisplayed()

        trouble = null
        runBlocking { repository.accounts.refresh() }
        rule.waitForIdle()
        val open = top()
        assertSmooth(listOf(open) + film(), "The end of the banner")
        rule.onNodeWithText(text(R.string.failure_offline)).assertDoesNotExist()
        assertEquals(before, top(), 0.5f)
    }
}
