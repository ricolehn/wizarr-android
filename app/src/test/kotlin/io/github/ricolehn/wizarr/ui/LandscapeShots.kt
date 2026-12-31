package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = LANDSCAPE)
class LandscapeShots : AppStage() {

    private fun shot(name: String, alone: Boolean = true, place: Navigator.() -> Unit = {}) {
        open(place = place)
        rule.shoot("land/$name")
        if (alone) assertEquals("", rule.accessibilityProblems())
    }

    @Test fun home() = shot("home")

    @Config(qualifiers = "w640dp-h340dp-land-xhdpi")
    @Test fun homeSmall() = shot("home-small")

    @Config(qualifiers = "w640dp-h260dp-land-xhdpi")
    @Test fun homeTiny() = shot("home-tiny")

    @Test
    fun people() {
        shot("people") { jump(Tab.People) }
        rule.onNodeWithText(text(R.string.people_search)).assertIsNotFocused()
    }

    @Test fun person() = shot("person") { jump(Tab.People, Route.Person("mia@example.com")) }

    @Test fun invites() = shot("invites", alone = false) { jump(Tab.Invites) }

    @Test fun invite() = shot("invite", alone = false) { jump(Tab.Invites, Route.Invite(1)) }

    @Test fun newInvite() = shot("new-invite") { open(Route.NewInvite()) }

    @Test fun activity() = shot("activity") { jump(Tab.Activity) }

    @Test fun playing() = shot("playing") { open(Route.Playing("demo-0")) }

    @Test
    fun servers() {
        shot("servers", alone = false) { open(Route.Settings); open(Route.Servers); open(Route.Server(1)) }
        rule.onNodeWithContentDescription(text(R.string.back)).performClick()
        settle()
        assertEquals(Route.Settings, navigator.current)
    }

    @Test
    fun settings() {
        shot("settings", alone = false) { open(Route.Settings); open(Route.Look) }
        assertEquals("", rule.accessibilityProblems(scrolls = true))
    }
}
