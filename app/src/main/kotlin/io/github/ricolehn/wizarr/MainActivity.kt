package io.github.ricolehn.wizarr

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.data.net.WizarrJson
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.app.App
import io.github.ricolehn.wizarr.ui.app.Landing
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.isDark
import kotlinx.serialization.SerializationException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val graph = AppGraph.of(this)
        splash.setKeepOnScreenCondition { graph.connections.state.value is ConnectionManager.State.Loading || graph.knownSettings.value == null }
        val landing = Landing()
        splash.setOnExitAnimationListener { screen -> screen.handOver(landing) }
        enableEdgeToEdge()

        if (savedInstanceState == null) arrive(intent)
        setContent {
            val settings by graph.knownSettings.collectAsStateWithLifecycle()
            val known = settings ?: return@setContent
            val dark = known.isDark()

            LaunchedEffect(dark, landing.landings, LocalConfiguration.current) {

                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(style, style)
                window.setBackgroundDrawableResource(if (dark) R.color.canvas_dark else R.color.canvas_light)
            }
            LaunchedEffect(known.theme) { rememberForSplash(known.theme) }
            App(graph, known, landing)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        arrive(intent)
    }

    private fun SplashScreenViewProvider.handOver(landing: Landing) {
        val icon = iconView

        if (icon.width == 0) return remove()
        val corner = IntArray(2).also(icon::getLocationInWindow)
        landing.begin(Offset(corner[0] + icon.width / 2f, corner[1] + icon.height / 2f), ::remove)
    }

    private fun rememberForSplash(theme: ThemeMode) {
        if (Build.VERSION.SDK_INT < 31) return
        splashScreen.setSplashScreenTheme(
            when (theme) {
                ThemeMode.System -> Resources.ID_NULL
                ThemeMode.Light -> R.style.Theme_Wizarr_Splash_Light
                ThemeMode.Dark -> R.style.Theme_Wizarr_Splash_Dark
            }
        )
    }

    private fun arrive(intent: Intent) {
        val text = intent.getStringExtra(ROUTE) ?: return
        val route =
            try {
                WizarrJson.decodeFromString(Route.serializer(), text)
            } catch (_: SerializationException) {
                return
            }
        AppGraph.of(this).wanted.value = route
    }

    companion object {

        private const val ROUTE = "route"

        fun intent(context: Context, route: Route): Intent {
            val text = WizarrJson.encodeToString(Route.serializer(), route)
            return Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)

                .setData(Uri.fromParts("wizarr", text, null))
                .putExtra(ROUTE, text)
        }
    }
}
