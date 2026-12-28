package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Test
import org.robolectric.annotation.Config

class PeopleShots : AppStage() {
    @Test fun list() { open { jump(Tab.People) }; rule.shoot("people-dark") }

    @Test fun listLight() { open(dark = false) { jump(Tab.People) }; rule.shoot("people-light") }

    @Test fun person() { open { jump(Tab.People, Route.Person("noah@example.com")) }; rule.shoot("person-dark") }

    @Test fun personLight() { open(dark = false) { jump(Tab.People, Route.Person("mia@example.com")) }; rule.shoot("person-light") }

    @Test fun extend() {
        open { jump(Tab.People, Route.Person("noah@example.com")) }
        rule.onNode(hasText(plural(R.plurals.add_days, 30))).performClick()
        rule.film("person-extend", 12, 70)
    }

    @Test fun openPerson() {
        open { jump(Tab.People) }
        rule.onNode(hasText("ben")).performClick()
        rule.film("person-open", 10, 50)
    }

    @Config(qualifiers = SCROLL)
    @Test fun wholePerson() { open { jump(Tab.People, Route.Person("mia@example.com")) }; rule.shoot("person-whole") }

    @Config(qualifiers = SCROLL)
    @Test fun wholePersonLight() { open(dark = false) { jump(Tab.People, Route.Person("noah@example.com")) }; rule.shoot("person-whole-light") }

    @Config(qualifiers = TABLET)
    @Test fun tablet() { open { jump(Tab.People, Route.Person("noah@example.com")) }; rule.shoot("people-tablet") }
}
