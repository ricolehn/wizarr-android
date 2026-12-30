package io.github.ricolehn.wizarr.ui

import android.app.Application
import android.appwidget.AppWidgetManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.WizarrApi
import io.github.ricolehn.wizarr.data.net.WizarrSession
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.MainScreen
import io.github.ricolehn.wizarr.ui.app.Navigator
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.rememberNavigator
import io.github.ricolehn.wizarr.ui.components.LocalSharedScope
import java.lang.reflect.Proxy
import java.time.Instant
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE, application = Application::class)
abstract class AppStage {
    @get:Rule val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> = createAndroidComposeRule()

    protected val now: Instant = Instant.parse("2026-12-27T19:30:00Z")
    protected val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    protected open val latency: LongRange
        get() = 0L..0L

    protected val backend = DemoBackend(latency = latency, clock = { now })

    protected open val session: WizarrSession
        get() = backend

    protected open val address: HttpUrl?
        get() = null

    @Volatile protected var trouble: ApiFailure? = null

    protected val repository by lazy {
        WizarrRepository(troubled(WizarrApi::class.java, backend), troubled(WizarrSession::class.java, session), address, scope, clock = { now })
    }
    protected lateinit var navigator: Navigator
    protected var settings by mutableStateOf(AppSettings())

    protected val latestPlay
        get() = Route.Play(runBlocking { backend.history(7) }.first())

    @Before
    fun phone() {
        eagerImages()
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(true)
    }

    @After fun end() = scope.cancel()

    @Composable
    protected open fun Frame(app: @Composable () -> Unit) = app()

    protected fun open(dark: Boolean = true, fontScale: Float = 1f, settle: Boolean = true, place: Navigator.() -> Unit = {}) {
        rule.mainClock.autoAdvance = false
        val graph = AppGraph(ApplicationProvider.getApplicationContext())
        rule.setContent {
            navigator = rememberNavigator()
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalGraph provides graph,
                LocalSettings provides settings,
                LocalDensity provides Density(density.density, fontScale),
            ) {
                Stage(dark) {
                    Frame {
                        SharedTransitionLayout {
                            CompositionLocalProvider(LocalSharedScope provides this) { MainScreen(repository, null, navigator) }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnUiThread { navigator.place() }
        if (settle) settle()
    }

    private fun <T : Any> troubled(type: Class<T>, usual: T): T {
        val stand =
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
                val failure = trouble
                val caller = args?.lastOrNull() as? Continuation<*>
                if (failure == null || caller == null) return@newProxyInstance method.invoke(usual, *args.orEmpty())
                caller.resumeWithException(failure)
                COROUTINE_SUSPENDED
            }
        return type.cast(stand)!!
    }

    protected fun settle(millis: Long = 2_000) {

        repeat(4) {

            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(millis / 4)
        }
    }

    protected fun go(place: Navigator.() -> Unit) {
        rule.runOnUiThread { navigator.place() }
        rule.waitForIdle()
    }
}

const val PHONE = "w411dp-h914dp-xhdpi"

const val SCROLL = "w411dp-h2300dp-xhdpi"
const val LANDSCAPE = "w914dp-h411dp-land-xhdpi"
const val SMALL_PHONE = "w320dp-h568dp-xhdpi"
const val FOLDABLE = "w673dp-h841dp-mdpi"
const val TABLET = "w1280dp-h800dp-land-mdpi"
