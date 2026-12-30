package io.github.ricolehn.wizarr.ui

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.text.TextLayoutResult
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class SearchTest : AppStage() {
    private fun hint(language: String, scale: Float, @StringRes hint: Int, place: Navigator.() -> Unit) {
        RuntimeEnvironment.setQualifiers("+$language")
        open(fontScale = scale, place = place)
        val name = "search-$language-$scale"
        rule.shoot(name)
        val found = mutableListOf<TextLayoutResult>()
        rule.onNode(hasText(text(hint)), useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(found)
        assertEquals("lines of ${text(hint)}", 1, found.single().lineCount)
        assertFalse("${text(hint)} is cut", found.single().isLineEllipsized(0))
        val height = rule.onNode(hasSetTextAction()).fetchSemanticsNode().size.height / rule.density.density
        assertEquals("height of the search field", 56f, height, if (scale > 1f) 24f else 0.5f)
    }

    private fun history(language: String, scale: Float) = hint(language, scale, R.string.history_search) { jump(Tab.Activity, Route.History()) }

    @Test fun english() = history("en", 1f)

    @Test fun german() = history("de", 1f)

    @Test fun englishLarge() = history("en", 1.3f)

    @Test fun germanLarge() = history("de", 1.3f)

    @Test fun englishLargest() = history("en", 2f)

    @Test fun germanLargest() = history("de", 2f)

    @Test fun people() = hint("de", 2f, R.string.people_search) { select(Tab.People) }
}
