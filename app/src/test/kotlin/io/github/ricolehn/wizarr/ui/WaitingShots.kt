package io.github.ricolehn.wizarr.ui

import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Test

class WaitingShots : AppStage() {
    override val latency
        get() = 1_500L..1_500L

    private fun film(name: String, tab: Tab) {
        open(settle = false) { select(tab) }
        rule.film("waiting/$name", 6, 100)
        rule.mainClock.advanceTimeBy(600)
        rule.shoot("waiting/$name/100")
        await { repository.accounts.state.value.value != null && repository.invites.state.value.value != null }
        await { repository.week.state.value.value != null || tab != Tab.Home }
        repeat(8) { frame ->
            rule.shoot("waiting/$name/${200 + frame}")
            rule.mainClock.advanceTimeBy(64)
        }
        rule.mainClock.advanceTimeBy(1_500)
        rule.shoot("waiting/$name/300")
    }

    @Test fun home() = film("home", Tab.Home)

    @Test fun people() = film("people", Tab.People)

    @Test fun invites() = film("invites", Tab.Invites)
}
