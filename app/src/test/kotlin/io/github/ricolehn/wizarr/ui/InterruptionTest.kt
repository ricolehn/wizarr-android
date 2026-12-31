package io.github.ricolehn.wizarr.ui

import android.app.Application
import android.os.Looper
import android.provider.Settings
import android.view.inspector.WindowInspector
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ViewRootForTest
import androidx.core.view.allViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.MainScreen
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.app.rememberNavigator
import io.github.ricolehn.wizarr.ui.components.LocalSharedScope
import java.io.File
import java.time.Duration
import java.time.Instant
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)

@Config(sdk = [36], qualifiers = PHONE, application = Application::class, instrumentedPackages = ["apart.from.other.tests"])
class InterruptionTest {
    private val now = Instant.parse("2026-12-27T19:30:00Z")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var activity: ActivityController<ComponentActivity>
    private lateinit var navigator: Navigator

    private fun open(dark: Boolean, still: Boolean = false) {
        eagerImages()
        val context = ApplicationProvider.getApplicationContext<Application>()
        Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (still) 0f else 1f)
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(FRAME)
        val backend = DemoBackend(latency = 0L..0L, clock = { now })
        val repository = WizarrRepository(backend, backend, null, scope, clock = { now })
        val graph = AppGraph(context)
        activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        activity.get().setContent {
            navigator = rememberNavigator()
            CompositionLocalProvider(LocalGraph provides graph, LocalSettings provides AppSettings()) {
                Stage(dark) {
                    SharedTransitionLayout {
                        CompositionLocalProvider(LocalSharedScope provides this) { MainScreen(repository, null, navigator) }
                    }
                }
            }
        }
        pause(1_000)
    }

    @After
    fun close() {
        activity.pause().stop().destroy()

        pause(200)
        scope.cancel()
    }

    private fun pause(millis: Long) =
        repeat((millis / FRAME.toMillis()).toInt()) {
            shadowOf(Looper.getMainLooper()).idleFor(FRAME)

            WindowInspector.getGlobalWindowViews().forEach { window ->
                window.allViews.toList().forEach { (it as? ViewRootForTest)?.measureAndLayoutForTest() }
            }
        }

    private val play = Route.Play(runBlocking { DemoBackend(latency = 0L..0L, clock = { now }).history(7) }.first())

    private val places =
        listOf(
            Tab.People to null,
            Tab.People to Route.Person("account:14"),
            Tab.Invites to null,
            Tab.Invites to Route.Invite(1),
            Tab.Invites to Route.NewInvite(),
            Tab.Activity to null,
            Tab.Activity to Route.History(),
            Tab.Activity to play,
        )

    @OptIn(ExperimentalRoborazziApi::class)
    private fun picture(place: Pair<Tab, Route?>, name: String): List<Int> {
        navigator.jump(place.first, place.second)
        pause(1_600)
        val file = File(folder, "interruptions/$name/${places.indexOf(place)}.png")
        activity.get().window.decorView.captureRoboImage(file, always)
        val image = ImageIO.read(file)
        return image.getRGB(0, 0, image.width, image.height, null, 0, image.width).asList()
    }

    private fun Navigator.wander(random: Random) {
        when (random.nextInt(7)) {
            0 -> back()
            1 -> select(Tab.entries.random(random))
            2 -> open(Route.Person(listOf("account:14", "hugo@example.com").random(random)))
            3 -> open(Route.NewInvite())
            4 -> open(Route.Invite(1))
            5 -> open(listOf(Route.Playing("demo-0"), play).random(random))
            else -> open(listOf(Route.Settings, Route.Look, Route.About, Route.Servers, Route.History()).random(random))
        }
    }

    private fun swipe(random: Random) {
        fun at(progress: Float) = BackEventCompat(progress * 800f, 900f, progress, BackEventCompat.EDGE_LEFT)
        val back = activity.get().onBackPressedDispatcher
        back.dispatchOnBackStarted(at(0f))
        repeat(random.nextInt(1, 8)) {
            back.dispatchOnBackProgressed(at((it + 1) / 8f))
            pause(24)
        }
        if (random.nextBoolean()) back.onBackPressed() else back.dispatchOnBackCancelled()
    }

    private fun wander(seed: Int, dark: Boolean, still: Boolean = false) {
        open(dark, still)

        // Once a page has shown a picture large, the lists draw it from that copy too.
        listOf(Route.Person("hugo@example.com"), Route.Playing("demo-0"), play).forEach {
            navigator.jump(Tab.People, it)
            pause(800)
        }
        val before = places.map { picture(it, "$seed before") }
        assertEquals("Screens that differ", places.size, before.distinct().size)
        val random = Random(seed)
        val steps = mutableListOf<Route>()
        repeat(60) {

            if (random.nextInt(4) == 0 && navigator.current != Route.Home) swipe(random) else navigator.wander(random)
            steps += navigator.current
            pause(random.nextLong(8, 480))
        }
        pause(1_000)
        places.zip(before).forEach { (place, picture) ->
            val after = picture(place, "$seed after")
            assertEquals("$place after $steps", 0, after.indices.count { after[it] != picture[it] })
        }
    }

    @Test fun first() = wander(1, dark = true)

    @Test fun second() = wander(2, dark = false)

    @Test fun third() = wander(3, dark = true)

    @Test fun fourth() = wander(4, dark = false)

    @Test fun withoutAnimations() = wander(5, dark = true, still = true)

    private fun chase(first: Navigator.() -> Unit, second: Navigator.() -> Unit, third: Navigator.() -> Unit, there: Route) {
        open(dark = false)
        for (wait in 360L..480L step FRAME.toMillis()) {
            navigator.first()
            pause(640)
            navigator.second()
            pause(wait)
            navigator.third()
            pause(160)
            assertEquals(there, navigator.current)
        }
    }

    @Test fun tabAfterTab() = chase({ jump(Tab.People) }, { select(Tab.Home) }, { select(Tab.Activity) }, Route.Activity)

    @Test
    fun personAfterPerson() {
        val hugo = Route.Person("hugo@example.com")
        chase({ jump(Tab.People, Route.Person("account:14")) }, { back() }, { open(hugo) }, hugo)
    }

    @Test fun tabAfterForm() = chase({ jump(Tab.Activity, Route.NewInvite()) }, { back() }, { select(Tab.Home) }, Route.Home)

    private companion object {
        val FRAME: Duration = Duration.ofMillis(8)
    }
}
