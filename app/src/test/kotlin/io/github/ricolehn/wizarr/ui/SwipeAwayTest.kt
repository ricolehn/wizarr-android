package io.github.ricolehn.wizarr.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.components.SwipeAway
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = Application::class)
class SwipeAwayTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val rows = mutableStateListOf<Int>().apply { addAll(0 until 40) }
    private val list = LazyListState()
    private val gone = mutableListOf<Int>()
    private val clicked = mutableListOf<Int>()
    private val ticks = mutableListOf<HapticFeedbackType>()
    private var allowed = true

    private fun open(bothWays: Boolean = true, direction: LayoutDirection = LayoutDirection.Ltr) {
        rule.mainClock.autoAdvance = false
        val haptics = object : HapticFeedback { override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { ticks += hapticFeedbackType } }
        rule.setContent {
            Stage {

                val hand = LocalViewConfiguration.current.let { object : ViewConfiguration by it { override val touchSlop = 16f } }
                CompositionLocalProvider(
                    LocalHapticFeedback provides haptics,
                    LocalLayoutDirection provides direction,
                    LocalViewConfiguration provides hand,
                ) {
                    LazyColumn(state = list) {
                        items(rows.size, key = { rows[it] }) { index ->
                            val row = rows[index]
                            SwipeAway("Delete", R.drawable.ic_delete, onGone = { gone += row; if (allowed) rows.remove(row) }, bothWays = bothWays) {
                                Box(Modifier.testTag("row $row").fillMaxWidth().height(72.dp).background(WizarrTheme.colors.surface).clickable { clicked += row }) {
                                    Text("Row $row")
                                }
                            }
                        }
                    }
                }
            }
        }
        frames(3)
    }

    private fun frames(count: Int) {
        rule.waitForIdle()
        repeat(count) { rule.mainClock.advanceTimeByFrame() }
    }

    private fun settle() = frames(120)

    private val place
        get() = rule.onNodeWithTag("row 3").fetchSemanticsNode().positionInRoot.x / 2f

    private fun screen(block: TouchInjectionScope.() -> Unit) {
        rule.onRoot().performTouchInput(block)
        frames(1)
    }

    private fun down(row: Int = 3) = screen { down(Offset(400f, (row * 72 + 36) * 2f)) }

    private fun move(x: Float, y: Float = 0f, millis: Int) {
        val steps = (millis / 16).coerceAtLeast(1)

        repeat(steps) { screen { moveBy(Offset(x * 2f / steps, y * 2f / steps), 0) } }
    }

    private fun rest() = screen { advanceEventTime(300); moveBy(Offset.Zero, 0); up() }

    private fun lift() = screen { up() }

    @Test
    fun theTickSaysWhatHappens() {
        open()
        for (way in 40..200 step 7) {
            gone.clear()
            ticks.clear()
            down()

            move(-way - 8f, millis = 400)
            val promised = ticks.lastOrNull() == HapticFeedbackType.GestureThresholdActivate
            rest()
            settle()
            assertEquals("after $way dp", promised, gone.isNotEmpty())
            assertEquals("after $way dp", way >= 120, gone.isNotEmpty())
            if (promised) rows.add(3, 3) else assertEquals(0f, place, 0f)
            settle()
        }
        assertEquals("nobody opened anything", emptyList<Int>(), clicked)
    }

    @Test
    fun backBeforeLettingGo() {
        open()
        down()
        move(-160f, millis = 300)
        move(100f, millis = 300)
        assertEquals(listOf(HapticFeedbackType.GestureThresholdActivate, HapticFeedbackType.SegmentTick), ticks)
        rest()
        settle()
        assertEquals(emptyList<Int>(), gone)
        assertEquals(0f, place, 0f)
    }

    @Test
    fun thrownBack() {
        open()
        down()
        move(-190f, millis = 300)
        move(40f, millis = 48)
        lift()
        settle()
        assertEquals(emptyList<Int>(), gone)
        assertEquals(0f, place, 0f)
    }

    @Test
    fun aShortBrushIsNotEnough() {
        open()
        for (way in listOf(12f, 24f, 36f, 48f)) {
            down()
            move(-way, millis = 32)
            lift()
            settle()
            assertEquals("after $way dp", emptyList<Int>(), gone)
            assertEquals(0f, place, 0f)
        }

        down()
        move(-90f, millis = 200)
        lift()
        settle()
        assertEquals(emptyList<Int>(), gone)
    }

    @Test
    fun aStrongFlickIsEnough() {
        open()
        down()
        move(-90f, millis = 64)
        lift()
        settle()
        assertEquals(listOf(3), gone)
    }

    @Test
    fun aSlantingMoveScrolls() {
        open()
        for (x in listOf(-60f, 60f, 100f)) {
            val before = list.firstVisibleItemIndex * 72 + list.firstVisibleItemScrollOffset / 2
            down(5)
            move(x, -100f, millis = 160)
            move(x, 0f, millis = 160)
            rest()
            settle()
            val after = list.firstVisibleItemIndex * 72 + list.firstVisibleItemScrollOffset / 2
            assertTrue("$x: from $before to $after", after - before > 60)
        }
        assertEquals(emptyList<Int>(), gone)
        assertEquals(emptyList<HapticFeedbackType>(), ticks)
    }

    @Test
    fun aFlatMoveSwipes() {
        open()
        down()
        move(-80f, 25f, millis = 160)
        assertEquals(-72f, place, 1f)

        move(-10f, 120f, millis = 160)
        assertEquals(0, list.firstVisibleItemScrollOffset)
        rest()
        settle()
        assertEquals(emptyList<Int>(), gone)
    }

    @Test
    fun canBeCaught() {
        open()
        down()
        move(-110f, millis = 200)
        rest()
        frames(3)
        val caught = place
        assertTrue("on the way back: $caught", caught in -100f..-10f)
        down()
        frames(20)
        assertEquals("the finger holds it", caught, place, 1f)
        move(-60f, millis = 160)
        assertEquals(caught - 60f, place, 1f)
        rest()
        settle()
        assertEquals("nobody opened anything", emptyList<Int>(), clicked)
        assertEquals(if (caught - 60f <= -120f) listOf(3) else emptyList(), gone)
    }

    @Test
    fun onlyToOneSide() {
        open(bothWays = false)
        down()
        move(180f, millis = 200)
        assertEquals(0f, place, 0f)
        rest()
        down()
        move(-180f, millis = 200)
        rest()
        settle()
        assertEquals(listOf(3), gone)
    }

    @Test
    fun fromRightToLeft() {
        open(bothWays = false, direction = LayoutDirection.Rtl)
        down()
        move(-180f, millis = 200)
        assertEquals(0f, place, 0f)
        rest()
        down()
        move(100f, millis = 200)
        assertEquals("with the finger", 92f, place, 1f)
        move(80f, millis = 200)
        rest()
        settle()
        assertEquals(listOf(3), gone)
    }

    @Test
    fun comesBackWhenItHasToStay() {
        allowed = false
        open()
        down()
        move(-180f, millis = 200)
        rest()
        frames(30)
        assertEquals(listOf(3), gone)
        assertEquals("out of sight", -411f, place, 1f)
        settle()
        assertEquals(0f, place, 0f)
        assertEquals("only once", listOf(3), gone)
    }

    @Test
    fun stoppingTheListIsNoSwipe() {
        open()
        down(8)
        move(0f, -300f, millis = 80)
        lift()
        frames(4)
        assertTrue("it moves", list.isScrollInProgress)
        screen { down(Offset(400f, 700f)) }
        move(-180f, millis = 160)
        rest()
        settle()
        assertEquals(emptyList<Int>(), gone)
        assertEquals(emptyList<HapticFeedbackType>(), ticks)
        assertEquals(emptyList<Int>(), clicked)
    }

    @Test
    fun aTapIsStillATap() {
        open()
        down()
        lift()
        settle()
        assertEquals(listOf(3), clicked)
    }
}
