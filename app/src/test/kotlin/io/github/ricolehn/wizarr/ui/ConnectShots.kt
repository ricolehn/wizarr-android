package io.github.ricolehn.wizarr.ui

import android.app.Application
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.components.LocalSharedScope
import io.github.ricolehn.wizarr.ui.connect.ConnectModel
import io.github.ricolehn.wizarr.ui.connect.ConnectScreen
import java.io.File
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h914dp-xhdpi", application = Application::class)
class ConnectShots {
    @get:Rule val rule = createComposeRule()
    private val graph by lazy { AppGraph(ApplicationProvider.getApplicationContext()) }

    @Before fun images() = eagerImages()

    private fun show(dark: Boolean, model: ConnectModel, fontScale: Float = 1f) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Stage(dark) {
                    SharedTransitionLayout { CompositionLocalProvider(LocalSharedScope provides this) { ConnectScreen(model) } }
                }
            }
        }
        rule.mainClock.advanceTimeBy(900)
    }

    @Test
    fun dark() {
        show(true, ConnectModel(graph))
        rule.shoot("connect-dark")
        assertEquals("", rule.accessibilityProblems())
    }

    @Test
    fun light() {
        show(false, ConnectModel(graph))
        rule.shoot("connect-light")
        assertEquals("", rule.accessibilityProblems())
    }

    @Test
    fun found() = signIn { model, search ->
        show(true, model)

        val before = model.posters
        search()
        rule.film("connect-found", 4, 80)
        await { model.posters != before }
        rule.film("connect-wave", 12, 80)
        rule.mainClock.advanceTimeBy(1500)
        rule.shoot("connect-sign-in")
        assertEquals("", rule.accessibilityProblems())
    }

    @Config(qualifiers = "w360dp-h1800dp-xhdpi")
    @Test
    fun large() = signIn { model, search ->
        show(true, model, fontScale = 2f)
        rule.shoot("long/connect-2.0")
        assertEquals("", rule.textProblems().joinToString("\n"))
        search()
        rule.mainClock.advanceTimeBy(3000)
        rule.shoot("long/sign-in-2.0")
        assertEquals("", rule.textProblems().joinToString("\n"))
    }

    private fun signIn(steps: (ConnectModel, () -> Unit) -> Unit) {
        eagerImages(network = true)
        val posters = File("src/main/assets/demo").listFiles { it.isFile }!!.sortedBy { it.name }.map { it.readBytes() }
        MockWebServer().use { server ->
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when (request.url.encodedPath) {
                            "/api/status" -> MockResponse.Builder().code(401).body("""{"error":"Unauthorized"}""").build()
                            "/health" -> MockResponse.Builder().body("""{"status":"ok"}""").build()
                            "/cinema-posters" ->
                                MockResponse.Builder().body(List(12) { "\"/image-proxy?token=$it\"" }.joinToString(",", "[", "]")).build()
                            "/image-proxy" ->
                                MockResponse.Builder()
                                    .setHeader("Content-Type", "image/webp")
                                    .body(Buffer().write(posters[(request.url.queryParameter("token")!!.toInt() * 5 + 3) % 12]))
                                    .build()
                            else -> MockResponse.Builder().code(404).build()
                        }
                }
            server.start()
            val model = ConnectModel(graph)
            steps(model) {
                model.address.setTextAndPlaceCursorAtEnd("127.0.0.1:${server.port}")
                rule.mainClock.advanceTimeBy(100)
                rule.onNode(hasText(text(R.string.connect_continue))).performClick()
                await { model.base != null || model.obstacle != null }
                check(model.base != null) { model.obstacle.toString() }
            }
        }
    }

    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    @Test fun wide() { show(true, ConnectModel(graph)); rule.shoot("connect-wide") }
}
