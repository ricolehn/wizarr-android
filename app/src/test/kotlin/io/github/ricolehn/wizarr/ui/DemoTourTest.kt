package io.github.ricolehn.wizarr.ui

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.SecretBox
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.app.App
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = Application::class)
class DemoTourTest {
    private object Open : SecretBox {
        override fun seal(plain: String) = plain

        override fun open(sealed: String) = sealed

        override fun forget() = Unit
    }

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val graph = AppGraph(app, Open)

    @Before
    fun prepare() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        eagerImages()
    }

    @After fun leave() = runBlocking { graph.connections.signOut() }

    private fun settle(millis: Long = 2_000) = repeat(8) { rule.mainClock.advanceTimeBy(millis / 8); await { true } }

    @Test
    fun tour() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val settings by graph.settings.settings.collectAsState(null)
            settings?.let { App(graph, it) }
        }
        await { graph.connections.state.value is ConnectionManager.State.SignedOut }
        settle(4_000)
        rule.shoot("tour/1-connect")
        assertEquals("", rule.accessibilityProblems())

        rule.onNode(hasText(text(R.string.connect_demo))).performClick()
        await { graph.connections.state.value is ConnectionManager.State.Ready }
        rule.film("tour/2-sign-in", frames = 12, step = 80)
        settle(4_000)
        rule.shoot("tour/3-home")

        rule.onNode(hasContentDescription(text(R.string.settings))).performClick()
        settle()
        val look = hasText(text(R.string.settings_look))
        rule.onNode(look).performScrollTo()
        settle()
        rule.shoot("tour/4-settings")
        assertEquals("", rule.accessibilityProblems(scrolls = true))
        rule.onNode(look).performClick()
        settle()
        rule.onNode(hasText(text(R.string.theme_dark))).performClick()

        rule.mainClock.advanceTimeByFrame()
        rule.shoot("tour/4-touched")
        await { runBlocking { graph.settings.settings.first().theme } == ThemeMode.Dark || !advance() }
        rule.film("tour/4-dark", frames = 14, step = 48)
        settle()
        rule.shoot("tour/5-look-dark")
        assertEquals("", rule.accessibilityProblems())
        assertEquals(ThemeMode.Dark, runBlocking { graph.settings.settings.first().theme })

        rule.onNode(hasContentDescription(text(R.string.back))).performClick()
        settle()
        rule.mainClock.autoAdvance = true
        rule.onNode(hasText(text(R.string.settings_leave_demo))).performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNode(hasText(text(R.string.settings_leave_demo))).performClick()
        await { graph.connections.state.value is ConnectionManager.State.SignedOut }
        settle(4_000)
        rule.onNode(hasText(text(R.string.connect_demo))).assertIsDisplayed()
        rule.shoot("tour/6-left")
        assertEquals("", rule.accessibilityProblems())
    }

    private fun advance(): Boolean {
        rule.mainClock.advanceTimeByFrame()
        return true
    }
}
