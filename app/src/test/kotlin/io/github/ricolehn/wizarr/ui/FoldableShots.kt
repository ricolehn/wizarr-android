package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = FOLDABLE)
class FoldableShots : AppStage() {

    private fun shot(name: String, alone: Boolean = true, place: Navigator.() -> Unit = {}) {
        open(dark = name !in LIGHT, place = place)
        rule.shoot("fold/$name")
        if (alone) assertEquals("", rule.accessibilityProblems(scrolls = true))
    }

    @Test fun home() = shot("home")

    @Test fun people() = shot("people") { jump(Tab.People) }

    @Test fun person() = shot("person") { jump(Tab.People, Route.Person("mia@example.com")) }

    @Test fun invites() = shot("invites", alone = false) { jump(Tab.Invites) }

    @Test fun invite() = shot("invite", alone = false) { jump(Tab.Invites, Route.Invite(1)) }

    @Test fun newInvite() = shot("new-invite", alone = false) { open(Route.NewInvite()) }

    @Test fun activity() = shot("activity") { jump(Tab.Activity) }

    @Test fun history() = shot("history") { jump(Tab.Activity); open(Route.History()) }

    @Test fun servers() = shot("servers", alone = false) { open(Route.Settings); open(Route.Servers) }

    @Test fun settings() = shot("settings") { open(Route.Settings) }

    private companion object {
        val LIGHT = setOf("people", "invite", "activity", "settings")
    }
}
