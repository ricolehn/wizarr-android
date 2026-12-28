package io.github.ricolehn.wizarr.ui

import org.junit.Test
import org.robolectric.annotation.Config

class HomeShots : AppStage() {
    @Test fun dark() { open(); rule.shoot("home-dark") }

    @Test fun light() { open(dark = false); rule.shoot("home-light") }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open(); rule.shoot("home-tablet") }
}
