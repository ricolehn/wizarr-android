package io.github.ricolehn.wizarr.ui

import android.app.Application
import android.os.Looper
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.FakeWizarr
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.upstream
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.connect.ConnectModel
import io.github.ricolehn.wizarr.ui.connect.Obstacle
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ConnectModelTest {
    private val graph by lazy { AppGraph(ApplicationProvider.getApplicationContext()) }
    private val wizarr = FakeWizarr()
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    @Before
    fun start() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        wizarr.answers["GET /health"] = { MockResponse.Builder().body("""{"status":"ok"}""").build() }
        wizarr.start()
        scope.launch { graph.connections.start() }
        until("the app knows that there is no server") { graph.connections.state.value == ConnectionManager.State.SignedOut }
    }

    @After
    fun stop() {
        scope.cancel()
        wizarr.close()
    }

    private fun until(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "waited for: $what" }
            pause(5)
        }
    }

    private fun pause(millis: Long) {
        Thread.sleep(millis)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
    }

    private fun ConnectModel.arrive() {
        address.setTextAndPlaceCursorAtEnd("127.0.0.1:${wizarr.base.port}")
        find()
        until("the server is found, but $obstacle") { base != null }
    }

    @Test
    fun aDoubleTapOpensOneDemo() {
        val opened = mutableListOf<WizarrRepository>()
        scope.launch { graph.connections.state.collect { if (it is ConnectionManager.State.Ready) opened += it.repository } }
        val model = ConnectModel(graph)
        model.openDemo()
        model.openDemo()
        until("the demo") { opened.isNotEmpty() }
        repeat(30) { pause(10) }
        assertEquals(1, opened.size)
        assertEquals("one greeting", 1, model.greetings)
    }

    @Test
    fun goingBackForgetsASlowServer() {
        val answer = CountDownLatch(1)
        wizarr.answers["POST /login"] = {
            answer.await(10, TimeUnit.SECONDS)
            MockResponse.Builder().setHeader("Content-Type", "text/html").body(upstream("login-wrong.html")).build()
        }
        val model = ConnectModel(graph)
        model.arrive()
        model.username.setTextAndPlaceCursorAtEnd("alex")
        model.password.setTextAndPlaceCursorAtEnd("wrong")
        model.signIn()
        until("the question reaches the server") { "POST /login" in wizarr.paths() }
        assertEquals(Phase.Working, model.phase)

        model.changeServer()
        assertNull(model.base)
        assertEquals("nothing to wait for", Phase.Idle, model.phase)

        model.arrive()
        answer.countDown()
        repeat(60) { pause(10) }
        assertNull("${model.obstacle}", model.obstacle)
        assertEquals(0, model.refusals)
        assertEquals(Phase.Idle, model.phase)
        assertTrue(model.base != null)
    }

    @Test
    fun aWrongPasswordIsToldOnce() {
        val model = ConnectModel(graph)
        model.arrive()
        model.username.setTextAndPlaceCursorAtEnd("alex")
        model.password.setTextAndPlaceCursorAtEnd("wrong")
        model.signIn()
        model.signIn()
        until("an answer") { model.phase == Phase.Idle }
        assertEquals(R.string.connect_wrong_password, (model.obstacle as Obstacle.Told).title)
        assertEquals(1, model.refusals)
        assertEquals(1, wizarr.paths().count { it == "POST /login" })
    }
}
