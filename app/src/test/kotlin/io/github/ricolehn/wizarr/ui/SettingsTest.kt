package io.github.ricolehn.wizarr.ui

import android.app.NotificationManager
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@Config(qualifiers = "w360dp-h780dp-xhdpi")
class SettingsTest : AppStage() {
    private val stack
        get() = navigator.stack(Tab.Home).toList()

    private fun tap(@StringRes label: Int) {
        val row = hasText(text(label)) and hasClickAction()
        rule.mainClock.autoAdvance = true
        rule.onNode(row).performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNode(row).performClick()
        settle()
    }

    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    @Test
    fun comesBackToTheSameRow() {
        open { open(Route.Settings) }
        tap(R.string.settings_about)
        assertEquals(listOf(Route.Home, Route.Settings, Route.About), stack)
        tap(R.string.licences_title)
        assertEquals(listOf(Route.Home, Route.Settings, Route.About, Route.Licences), stack)
        back()
        back()
        assertEquals(listOf(Route.Home, Route.Settings), stack)
        rule.onNode(hasText(text(R.string.settings_about)) and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun tellsHowManyNoticesAreOn() {
        fun says(text: String) = rule.onNode(hasText(text(R.string.settings_notifications)) and hasText(text)).assertExists()
        open { open(Route.Settings) }
        says(text(R.string.notify_none))
        settings = AppSettings(notifyJoined = true, notifyExpiring = true)
        settle()
        says(text(R.string.notify_some, 2, 3))

        shadowOf(rule.activity.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED).moveToState(Lifecycle.State.RESUMED)
        settle()
        says(text(R.string.notify_none))
    }

    @Config(qualifiers = TABLET)
    @Test
    fun besideTheListATopicMakesRoomForTheNext() {
        open { open(Route.Settings) }
        tap(R.string.settings_look)
        rule.onNode(hasText(text(R.string.settings_dynamic))).assertIsDisplayed()
        tap(R.string.admins_title)
        assertEquals(listOf(Route.Home, Route.Settings, Route.Admins), stack)
        back()
        assertEquals(listOf(Route.Home), stack)
    }

    @Config(qualifiers = TABLET)
    @Test
    fun goesBackFromTheLicencesToTheListAndAbout() {
        open { open(Route.Settings) }
        tap(R.string.settings_about)
        tap(R.string.licences_title)
        back()
        assertEquals(listOf(Route.Home, Route.Settings, Route.About), stack)
        rule.onNode(hasText(text(R.string.settings_source))).assertIsDisplayed()
        rule.onNode(hasText(text(R.string.settings_look))).assertIsDisplayed()
    }
}
