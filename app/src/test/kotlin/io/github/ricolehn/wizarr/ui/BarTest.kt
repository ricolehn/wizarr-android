package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import io.github.ricolehn.wizarr.ui.app.Tab
import java.awt.Color
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarTest : AppStage() {
    private fun SemanticsNodeInteraction.top() = fetchSemanticsNode().positionInRoot.y

    private val search
        get() = rule.onNode(hasSetTextAction()).top()

    private val ben
        get() = rule.onAllNodes(hasText("ben"), useUnmergedTree = true).onFirst().top()

    private fun touch(block: TouchInjectionScope.() -> Unit) {
        rule.onRoot().performTouchInput(block)
        rule.mainClock.advanceTimeByFrame()
    }

    private fun grab(up: Boolean, y: Float = if (up) 0.8f else 0.4f) {
        touch { down(Offset(width / 2f, height * y)) }
        touch { moveBy(Offset(0f, if (up) -SLOP else SLOP)) }
    }

    private fun drag(by: Float) = touch { moveBy(Offset(0f, by)) }

    private fun drop() {
        touch { advanceEventTime(400); moveBy(Offset(0f, 0f)); up() }
        settle()
    }

    @Test
    fun followsTheFinger() {
        open { select(Tab.People) }
        val start = ben
        val searchAtStart = search
        grab(up = true)
        val grabbed = ben
        for (step in (1..15) + (14 downTo 0)) {
            drag(if (ben > grabbed - step * STEP) -STEP else STEP)
            assertEquals("step $step", grabbed - step * STEP, ben, 1f)
        }

        drag(start - grabbed)
        assertEquals("the title is large again", searchAtStart, search, 1f)
        drag(STEP)
        assertEquals(searchAtStart, search, 1f)
    }

    @Test
    fun settles() {
        open { select(Tab.People) }
        val large = search
        fun after(by: Float): Float {
            grab(up = by < 0)
            drag(by)
            drop()
            return large - search
        }
        assertEquals("a little is not enough", 0f, after(-20f), 1f)
        val way = after(-120f)
        assertTrue("folded, $way", way > 120f)
        assertEquals("still folded", way, after(20f), 1f)
        assertEquals("large again", 0f, after(120f), 1f)
    }

    @Test
    fun canBeDraggedByTheBar() {
        open { select(Tab.People) }
        val start = ben
        grab(up = true, y = 0.12f)
        repeat(5) { drag(-STEP) }
        assertTrue("${start - ben}", start - ben >= 5 * STEP)
        drop()
    }

    @Test
    fun staysWhileThePageFits() {
        open { select(Tab.People) }
        rule.onNode(hasSetTextAction()).performTextInput("ada")
        settle()
        val before = search
        grab(up = true)
        repeat(8) { drag(-STEP) }
        assertEquals(before, search, 0f)
        drop()
        assertEquals(before, search, 0f)
    }

    @Test
    fun tabLeadsBackToTheTop() {
        open { select(Tab.People) }
        val start = search
        fun away() {
            repeat(2) {
                grab(up = true)
                repeat(12) { drag(-STEP * 2) }
                drop()
            }
        }
        away()
        go { select(Tab.People) }
        settle()
        assertEquals(start, search, 0f)

        away()
        go { select(Tab.People) }
        repeat(4) { rule.mainClock.advanceTimeByFrame() }
        grab(up = true)
        drop()
        go { select(Tab.People) }
        settle()
        assertEquals("after an interruption", start, search, 0f)
    }

    @Test
    fun flingsWithoutAPause() {
        open { select(Tab.People) }
        grab(up = true)
        repeat(6) { drag(-STEP) }
        val before = ben
        rule.onRoot().performTouchInput { up() }
        val way = List(8) {
            rule.mainClock.advanceTimeByFrame()
            before - ben
        }
        assertTrue("$way", way[0] > 0f && way.zipWithNext().all { (a, b) -> b > a })
    }

    private fun shine(tab: Tab, dark: Boolean): List<Float> {
        open(dark) { select(tab) }
        val file = File(folder, "bar/${tab.name}-$dark")
        val frames = mutableListOf<Float>()
        fun look() {
            rule.shoot("bar/${tab.name}-$dark")
            val image = ImageIO.read(File(file.path + ".png"))
            val color = Color(image.getRGB((image.width * 0.62f).toInt(), (image.height * 0.035f).toInt()))
            frames += 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
        }
        look()
        grab(up = true)
        repeat(12) { drag(-STEP); look() }
        drop()
        look()
        grab(up = false)
        repeat(12) { drag(STEP); look() }
        drop()
        look()
        return frames
    }

    private fun assertSteady(tab: Tab, dark: Boolean, most: Float) {
        val frames = shine(tab, dark)
        val worst = frames.zipWithNext { a, b -> abs(a - b) }.max()
        assertTrue("jumps by $worst: $frames", worst <= most)
    }

    @Test fun steadyPeople() = assertSteady(Tab.People, dark = false, most = 0.5f)

    @Test fun steadyPeopleDark() = assertSteady(Tab.People, dark = true, most = 0.5f)

    @Test fun steadyInvites() = assertSteady(Tab.Invites, dark = false, most = 0.5f)

    @Test fun steadyActivity() = assertSteady(Tab.Activity, dark = true, most = 0.5f)

    @Test fun steadyHome() = assertSteady(Tab.Home, dark = false, most = 4f)

    @Test fun steadyHomeDark() = assertSteady(Tab.Home, dark = true, most = 4f)

    private companion object {
        const val SLOP = 40f
        const val STEP = 24f
    }
}
