package io.github.ricolehn.wizarr.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.ui.app.Route
import java.net.SocketTimeoutException
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = PHONE)
class SettingsShots : AppStage() {
    @Config(qualifiers = SCROLL)
    @Test fun settings() { open { open(Route.Settings) }; rule.shoot("settings-dark") }

    @Config(qualifiers = SCROLL)
    @Test fun settingsLight() { open(dark = false) { open(Route.Settings) }; rule.shoot("settings-light") }

    @Config(qualifiers = SCROLL)
    @Test fun settingsLarge() { open(fontScale = 1.6f) { open(Route.Settings) }; rule.shoot("settings-large") }

    @Config(qualifiers = TABLET)
    @Test fun settingsTablet() { open { open(Route.Settings) }; rule.shoot("settings-tablet") }

    @Test
    fun keys() {
        open { open(Route.ApiKeys) }
        rule.shoot("keys")
        rule.onNode(hasText(text(R.string.keys_new))).performClick()
        settle()
        rule.shootAll("keys-new")
    }

    private fun createKey(name: String) {
        open { open(Route.ApiKeys) }
        rule.onNode(hasText(text(R.string.keys_new))).performClick()
        settle()
        rule.onNode(hasSetTextAction()).performTextInput(name)
    }

    private fun create() {
        rule.onNode(hasText(text(R.string.keys_create)) and hasClickAction()).performClick()
        settle()
    }

    @Test
    fun createKey() {
        createKey("Backup script")
        trouble = ApiFailure.Offline(ApiFailure.Offline.Kind.Timeout, SocketTimeoutException("timeout"))
        create()
        rule.onNode(hasText(text(R.string.failure_timeout), substring = true)).assertIsDisplayed()
        rule.shootAll("keys-failed")
        trouble = null
        create()
        rule.onNode(hasText(text(R.string.keys_created_text))).assertIsDisplayed()
        rule.onNode(hasText("demo-", substring = true)).assertIsDisplayed()
        rule.shootAll("keys-created")
    }

    @Test
    fun createKeyAfterTheSignInEnded() {
        createKey("Backup script")
        trouble = ApiFailure.SessionEnded()
        create()
        rule.onNode(hasText(text(R.string.failure_session), substring = true)).assertIsDisplayed()
    }

    @Test
    fun deleteKey() {
        open(dark = false) { open(Route.ApiKeys) }
        rule.onAllNodes(hasContentDescription(text(R.string.delete), substring = true)).onFirst().performClick()
        settle()
        rule.shootAll("keys-delete")
    }

    @Test fun admins() { open { open(Route.Admins) }; rule.shoot("admins") }

    @Test
    fun licences() {
        open { open(Route.Licences) }
        rule.shoot("licences")
        rule.onNode(hasText("Inter")).performClick()
        settle()
        rule.shootAll("licences-text")
    }
}
