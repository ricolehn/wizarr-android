package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = PHONE)
class ActivityShots : AppStage() {
    private val chart
        get() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))

    @Test fun month() { open { jump(Tab.Activity) }; rule.shoot("activity-dark") }

    @Test fun monthLight() { open(dark = false) { jump(Tab.Activity) }; rule.shoot("activity-light") }

    @Test
    fun week() {
        open { jump(Tab.Activity) }
        rule.onNode(hasText(text(R.string.span_week))).performClick()
        settle(1500)
        rule.shoot("activity-week")
    }

    @Test
    fun quarter() {
        open(dark = false) { jump(Tab.Activity) }
        rule.onNode(hasText(text(R.string.span_quarter))).performClick()
        settle(1500)
        rule.shoot("activity-quarter")
    }

    @Test
    fun year() {
        open { jump(Tab.Activity) }
        rule.onNode(hasText(text(R.string.span_year))).performClick()
        settle(1500)
        rule.shoot("activity-year")
    }

    @Test
    fun chosen() {
        open { jump(Tab.Activity) }
        chart.performTouchInput {
            down(Offset(width * 0.2f, height * 0.5f))
            moveTo(Offset(width * 0.4f, height * 0.5f))
            moveTo(Offset(width * 0.55f, height * 0.5f))
            up()
        }
        settle(600)
        rule.shoot("activity-chosen")
    }

    @Test
    fun change() {
        open { jump(Tab.Activity) }
        rule.onNode(hasText(text(R.string.span_year))).performClick()
        rule.film("activity-change", 16, 60)
    }

    @Config(qualifiers = SCROLL)
    @Test fun whole() { open { jump(Tab.Activity) }; rule.shoot("activity-whole") }

    @Test fun history() { open { jump(Tab.Activity, Route.History()) }; rule.shoot("history-dark") }

    @Test fun historyFound() { open(dark = false) { jump(Tab.Activity, Route.History("Orrery")) }; rule.shoot("history-light") }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open { jump(Tab.Activity) }; rule.shoot("activity-tablet") }
}
