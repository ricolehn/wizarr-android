package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = SCROLL)
class FormTest : AppStage() {

    private fun chip(text: String) = hasText(text) and hasClickAction()

    private fun tap(text: String) {
        rule.onNode(chip(text)).performClick()
        settle(800)
    }

    @Test
    fun choosesServers() {
        open { jump(Tab.Invites, Route.NewInvite()) }
        tap("Cabin")
        rule.onNode(chip("Cabin")).assertIsSelected()
        rule.onNode(chip("Northlight Cinema")).assertIsSelected()
        tap("Northlight Cinema")
        rule.onNode(chip("Northlight Cinema")).assertIsNotSelected()

        tap("Cabin")
        rule.onNode(chip("Cabin")).assertIsSelected()
    }

    @Test
    fun choosesLibraries() {
        open { jump(Tab.Invites, Route.NewInvite()) }
        tap("Cabin")
        val all = rule.onAllNodes(hasText(text(R.string.form_libraries_all)))
        all.assertCountEquals(2)
        tap("Kids")
        all[0].assertIsNotSelected()
        all[1].assertIsSelected()
        rule.shoot("new-invite-libraries")
        all[0].performClick()
        settle(800)
        all[0].assertIsSelected()
        rule.onNode(chip("Kids")).assertIsNotSelected()
    }

    @Test
    fun keepsOtherAnswers() {
        open { jump(Tab.Invites, Route.NewInvite()) }
        tap(text(R.string.form_uses_several))
        tap(text(R.string.form_add_message))
        tap(text(R.string.form_add_note))
        tap("Cabin")
        rule.onNode(chip("Cabin")).assertIsSelected()
        rule.onNode(chip(text(R.string.form_uses_several))).assertIsSelected()
        rule.onNode(hasText(text(R.string.form_people))).assertIsDisplayed()
    }
}
