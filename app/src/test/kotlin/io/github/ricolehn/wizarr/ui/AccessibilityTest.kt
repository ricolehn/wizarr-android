package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = SCROLL)
class AccessibilityTest : AppStage() {
    private fun check(dark: Boolean = true, place: Navigator.() -> Unit) {
        open(dark = dark, place = place)
        assertEquals("", rule.accessibilityProblems())
    }

    @Test fun home() = check {}

    @Test fun homeLight() = check(dark = false) {}

    @Test fun people() = check { select(Tab.People) }

    @Test fun peopleLight() = check(dark = false) { select(Tab.People) }

    @Test fun person() = check { jump(Tab.People, Route.Person("mia@example.com")) }

    @Test fun personLight() = check(dark = false) { jump(Tab.People, Route.Person("mia@example.com")) }

    @Test fun invites() = check { select(Tab.Invites) }

    @Test fun invitesLight() = check(dark = false) { select(Tab.Invites) }

    @Test fun invite() = check { jump(Tab.Invites, Route.Invite(1)) }

    @Test fun newInvite() = check { jump(Tab.Invites, Route.NewInvite()) }

    @Test fun newInviteLight() = check(dark = false) { jump(Tab.Invites, Route.NewInvite()) }

    @Test fun activity() = check { select(Tab.Activity) }

    @Test fun activityLight() = check(dark = false) { select(Tab.Activity) }

    @Test fun history() = check { jump(Tab.Activity, Route.History()) }

    @Test fun playing() = check { open(Route.Playing("demo-0")) }

    @Test fun playingLight() = check(dark = false) { open(Route.Playing("demo-3")) }

    @Test fun play() = check { jump(Tab.Activity, latestPlay) }

    @Test fun playLight() = check(dark = false) { jump(Tab.Activity, latestPlay) }

    @Test fun servers() = check { open(Route.Servers) }

    @Test fun server() = check { open(Route.Server(1)) }

    @Test fun settings() = check { open(Route.Settings) }

    @Test fun settingsLight() = check(dark = false) { open(Route.Settings) }

    @Test fun look() = check { open(Route.Look) }

    @Test fun lookLight() = check(dark = false) { open(Route.Look) }

    @Test fun notifications() = check { open(Route.Notifications) }

    @Test fun about() = check { open(Route.About) }

    @Test fun apiKeys() = check { open(Route.ApiKeys) }

    @Test fun admins() = check { open(Route.Admins) }

    @Test fun licences() = check { open(Route.Licences) }
}
