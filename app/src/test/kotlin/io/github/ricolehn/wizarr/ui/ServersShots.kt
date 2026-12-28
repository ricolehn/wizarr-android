package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import io.github.ricolehn.wizarr.ui.app.Route
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = PHONE)
class ServersShots : AppStage() {
    @Test fun list() { open { open(Route.Servers) }; rule.shoot("servers-dark") }

    @Config(qualifiers = SCROLL)
    @Test fun server() { open { open(Route.Server(1)) }; rule.shoot("server-dark") }

    @Config(qualifiers = SCROLL)
    @Test fun serverOffline() { open(dark = false) { open(Route.Server(3)) }; rule.shoot("server-offline") }

    @Test
    fun openServer() {
        open { open(Route.Servers) }
        rule.onNode(hasText("Cabin")).performClick()
        rule.film("server-open", 10, 40)
    }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open { open(Route.Servers); open(Route.Server(2)) }; rule.shoot("servers-tablet") }

    @Config(qualifiers = TABLET)
    @Test fun tabletAlone() { open { open(Route.Server(2)) }; rule.shoot("server-tablet-alone") }
}
