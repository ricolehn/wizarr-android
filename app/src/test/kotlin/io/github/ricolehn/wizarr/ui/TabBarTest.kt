package io.github.ricolehn.wizarr.ui

import androidx.activity.BackEventCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.requestFocus
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.theme.CinemaDark
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabBarTest : AppStage() {
    private val people: SemanticsNodeInteraction
        get() =
            rule.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and (hasText(text(Tab.People.label)) or hasAnyDescendant(hasText(text(Tab.People.label)))),
                useUnmergedTree = true,
            )

    private val top
        get() = people.fetchSemanticsNode().positionInRoot.y

    private val height
        get() = rule.onRoot().fetchSemanticsNode().size.height

    private fun coloured(): Int {
        rule.shoot("tab-bar")
        val image = ImageIO.read(File(folder, "tab-bar.png"))
        val accent = CinemaDark.accentText.toArgb()
        val from = top.toInt().coerceIn(0, image.height)
        return (from until image.height).sumOf { y -> (0 until image.width / 2).count { x -> image.getRGB(x, y) == accent } }
    }

    @Test
    fun keepsItsColours() {
        open { select(Tab.People) }
        val before = coloured()
        assertTrue("$before", before > 100)
        val rest = top
        go { open(Route.Person("account:14")) }

        repeat(3) { rule.mainClock.advanceTimeByFrame() }
        assertTrue("on its way: ${top - rest}", top - rest in 0f..40f)
        assertTrue("${coloured()} of $before", coloured() > before / 2)
    }

    @Test
    fun peeksInWhileSomebodySwipesBack() {
        open { jump(Tab.People, Route.Person("account:14")) }
        val out = top
        assertTrue("out of sight: $out of $height", out >= height)
        val back = rule.activity.onBackPressedDispatcher
        fun at(progress: Float) = BackEventCompat(progress * 800f, 900f, progress, BackEventCompat.EDGE_LEFT)
        rule.runOnUiThread { back.dispatchOnBackStarted(at(0f)) }
        for (step in 1..10) {
            rule.runOnUiThread { back.dispatchOnBackProgressed(at(step / 10f)) }
            settle(64)
        }
        settle(800)
        val peeking = top
        assertTrue("it can be seen: $peeking of $height", peeking < height - 60)
        assertTrue("in colour", coloured() > 50)
        rule.runOnUiThread { back.dispatchOnBackCancelled() }
        settle()
        assertEquals("and goes again", out, top, 1f)
    }

    @Test
    fun staysOnTheGround() {
        open { select(Tab.People) }
        val rest = top
        go { open(Route.Person("account:14")) }
        settle()
        go { back() }
        var highest = Float.MAX_VALUE
        repeat(90) {
            rule.mainClock.advanceTimeByFrame()
            highest = minOf(highest, top)
        }
        assertEquals("the way of the spring", rest, highest, 0.5f)
        assertEquals(rest, top, 0.5f)
    }

    @Test
    fun outOfSightItTakesNoFocus() {
        open { select(Tab.People) }
        people.requestFocus()
        rule.waitForIdle()
        people.assertIsFocused()
        go { open(Route.Person("account:14")) }
        settle()
        people.requestFocus()
        rule.waitForIdle()
        people.assertIsNotFocused()
        go { back() }
        settle()
        people.requestFocus()
        rule.waitForIdle()
        people.assertIsFocused()
    }
}
