package io.github.ricolehn.wizarr.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.components.ConfirmDialog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = "w360dp-h3200dp-xhdpi")
class LongTextTest : AppStage() {
    private fun check(name: String, scale: Float, place: Navigator.() -> Unit) {
        open(fontScale = scale, place = place)
        judge("$name-$scale")
    }

    private fun judge(name: String) {
        val troubles = rule.textProblems()
        File("build/outputs/long").mkdirs()
        File("build/outputs/long/$name-${System.getenv("WIZARR_SHOTS_LANGUAGE") ?: "en"}.txt").writeText(troubles.joinToString("\n"))
        rule.shootAll("long/$name")
        assertEquals("", troubles.filterNot(::fine).joinToString("\n"))
    }

    private fun fine(trouble: String): Boolean =
        trouble.removePrefix("... ") in listOf("Grandma Ruth", "Jellyfin Android TV · Living Room TV", "Emby Web · Chrome", text(R.string.home_demo))

    private fun above(name: String, place: Navigator.() -> Unit, @StringRes vararg taps: Int) {
        open(fontScale = 2f, place = place)
        for (tap in taps) {
            val label = text(tap)
            rule.onAllNodes(hasClickAction() and (hasText(label) or hasContentDescription(label, substring = true))).onLast().performClick()
            settle()
        }
        judge(name)
    }

    private fun everywhere(size: String) {
        open(fontScale = 2f)
        val troubles =
            places.flatMap { (name, place) ->
                go { select(Tab.Home); place() }
                settle()
                rule.shoot("long/$size-$name")
                rule.textProblems().filterNot(::fine).map { "$name: $it" }
            }
        assertEquals("", troubles.joinToString("\n"))
    }

    private val places: Map<String, Navigator.() -> Unit> =
        mapOf(
            "home" to {},
            "people" to { select(Tab.People) },
            "person" to { jump(Tab.People, Route.Person("mia@example.com")) },
            "invites" to { select(Tab.Invites) },
            "invite" to { jump(Tab.Invites, Route.Invite(1)) },
            "new" to { jump(Tab.Invites, Route.NewInvite()) },
            "activity" to { select(Tab.Activity) },
            "history" to { jump(Tab.Activity, Route.History()) },
            "playing" to { open(Route.Playing("demo-3")) },
            "play" to { jump(Tab.Activity, latestPlay) },
            "servers" to { open(Route.Servers) },
            "server" to { open(Route.Server(1)) },
            "settings" to { open(Route.Settings) },
            "look" to { open(Route.Look) },
            "notifications" to { open(Route.Notifications) },
            "about" to { open(Route.About) },
            "keys" to { open(Route.ApiKeys) },
            "admins" to { open(Route.Admins) },
            "licences" to { open(Route.Licences) },
        )

    private fun check(name: String, scale: Float) = check(name, scale, places.getValue(name))

    @Test fun home() = check("home", 1f)
    @Test fun homeLarge() = check("home", 2f)
    @Test fun people() = check("people", 1f)
    @Test fun peopleLarge() = check("people", 2f)
    @Test fun person() = check("person", 1f)
    @Test fun personLarge() = check("person", 2f)
    @Test fun invites() = check("invites", 1f)
    @Test fun invitesLarge() = check("invites", 2f)
    @Test fun invite() = check("invite", 1f)
    @Test fun inviteLarge() = check("invite", 2f)
    @Test fun newInvite() = check("new", 1f)
    @Test fun newInviteLarge() = check("new", 2f)
    @Test fun activity() = check("activity", 1f)
    @Test fun activityLarge() = check("activity", 2f)
    @Test fun history() = check("history", 1f)
    @Test fun historyLarge() = check("history", 2f)
    @Test fun playing() = check("playing", 1f)
    @Test fun playingLarge() = check("playing", 2f)
    @Test fun play() = check("play", 1f)
    @Test fun playLarge() = check("play", 2f)
    @Test fun servers() = check("servers", 1f)
    @Test fun serversLarge() = check("servers", 2f)
    @Test fun server() = check("server", 1f)
    @Test fun serverLarge() = check("server", 2f)
    @Test fun settings() = check("settings", 1f)
    @Test fun settingsLarge() = check("settings", 2f)
    @Test fun look() = check("look", 1f)
    @Test fun lookLarge() = check("look", 2f)
    @Test fun notifications() = check("notifications", 1f)
    @Test fun notificationsLarge() = check("notifications", 2f)
    @Test fun about() = check("about", 1f)
    @Test fun aboutLarge() = check("about", 2f)
    @Test fun apiKeys() = check("keys", 1f)
    @Test fun apiKeysLarge() = check("keys", 2f)
    @Test fun admins() = check("admins", 1f)
    @Test fun adminsLarge() = check("admins", 2f)
    @Test fun licences() = check("licences", 1f)
    @Test fun licencesLarge() = check("licences", 2f)

    @Config(qualifiers = "w700dp-h1800dp-xhdpi")
    @Test fun smallTablet() = everywhere("tablet")

    @Config(qualifiers = "w1280dp-h1600dp-mdpi")
    @Test fun largeTablet() = everywhere("desk")

    @Test fun newKey() = above("key-new", { open(Route.ApiKeys) }, R.string.keys_new)
    @Test fun deleteKey() = above("key-delete", { open(Route.ApiKeys) }, R.string.delete)
    @Test fun address() = above("address", { open(Route.Settings) }, R.string.address_title)
    @Test fun deletePerson() = above("person-delete", { jump(Tab.People, Route.Person("mia@example.com")) }, R.string.person_delete)

    @Test
    fun signOut() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                Stage {
                    ConfirmDialog(
                        stringResource(R.string.sign_out_key_stays),
                        stringResource(R.string.sign_out_key_stays_text, "Wizarr for Android (Pixel 9)"),
                        stringResource(R.string.sign_out_anyway),
                        R.drawable.ic_key,
                        {},
                    ) {}
                }
            }
        }
        judge("sign-out")
    }

    @Test
    fun account() {
        open(fontScale = 2f) { jump(Tab.People, Route.Person("mia@example.com")) }
        rule.onAllNodes(hasText("Northlight Cinema") and hasClickAction()).onFirst().performClick()
        settle()
        judge("account")
        rule.onAllNodes(hasText(text(R.string.account_reset)) and hasClickAction()).onFirst().performScrollTo().performClick()
        settle()
        judge("password")
    }
}
