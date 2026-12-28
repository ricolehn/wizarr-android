package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Test
import org.robolectric.annotation.Config

class InvitesShots : AppStage() {
    @Test fun list() { open { jump(Tab.Invites) }; rule.shoot("invites-dark") }

    @Test fun listLight() { open(dark = false) { jump(Tab.Invites) }; rule.shoot("invites-light") }

    @Test fun ticket() { open { jump(Tab.Invites, Route.Invite(1)) }; rule.shoot("invite-dark") }

    @Test fun ticketLight() { open(dark = false) { jump(Tab.Invites, Route.Invite(2)) }; rule.shoot("invite-light") }

    @Test fun used() { open { jump(Tab.Invites, Route.Invite(5)) }; rule.shoot("invite-used") }

    @Test fun form() { open { jump(Tab.Invites, Route.NewInvite()) }; rule.shoot("new-invite-dark") }

    @Test fun formLight() { open(dark = false) { jump(Tab.Invites, Route.NewInvite()) }; rule.shoot("new-invite-light") }

    @Test
    fun print() {
        open { jump(Tab.Invites, Route.NewInvite()) }
        rule.onNode(hasText(text(R.string.form_name))).performTextInput("Paul")
        settle(400)
        rule.onNode(hasText(text(R.string.form_create))).performClick()
        rule.film("invite-print", 18, 90)
    }

    @Test
    fun tear() {
        open { jump(Tab.Invites, Route.Invite(1)) }
        rule.mainClock.autoAdvance = true
        rule.onNode(hasText(text(R.string.invite_delete))).performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNode(hasText(text(R.string.invite_delete))).performClick()
        rule.film("invite-tear", 12, 80)
    }

    @Test
    fun openTicket() {
        open { jump(Tab.Invites) }
        rule.onNode(hasText("Paul")).performClick()
        rule.film("invite-open", 10, 50)
    }

    @Test
    fun grow() {
        open { jump(Tab.Invites) }
        rule.onNode(hasText(text(R.string.new_invite)), useUnmergedTree = true).performClick()
        rule.film("invite-grow", 10, 50)
    }

    @Test
    fun growSlowly() {
        open { jump(Tab.Invites) }
        rule.onNode(hasText(text(R.string.new_invite)), useUnmergedTree = true).performClick()
        rule.film("invite-grow-slow", 21, 16)
    }

    @Config(qualifiers = SCROLL)
    @Test
    fun wholeForm() {
        open { jump(Tab.Invites, Route.NewInvite()) }
        rule.onNode(hasText(text(R.string.form_uses_several))).performClick()
        rule.onNode(hasText(text(R.string.form_add_message))).performClick()
        rule.onNode(hasText(text(R.string.form_add_note))).performClick()
        rule.onNode(hasText("Cabin") and hasClickAction()).performClick()
        settle()
        rule.shoot("new-invite-whole")
    }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open { jump(Tab.Invites, Route.Invite(1)) }; rule.shoot("invites-tablet") }

    @Config(qualifiers = TABLET)
    @Test fun formTablet() { open { jump(Tab.Invites, Route.NewInvite()) }; rule.shoot("new-invite-tablet") }
}
