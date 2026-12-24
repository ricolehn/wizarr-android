package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.components.LocalSharedScope
import io.github.ricolehn.wizarr.ui.components.LocalStageScope
import io.github.ricolehn.wizarr.ui.connect.ConnectModel
import io.github.ricolehn.wizarr.ui.connect.ConnectScreen
import io.github.ricolehn.wizarr.ui.lock.LockGate
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun AppSettings.isDark(): Boolean =
    when (theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

@Composable
fun App(graph: AppGraph, settings: AppSettings, landing: Landing = remember { Landing() }) {
    val state by graph.connections.state.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalGraph provides graph, LocalSettings provides settings) {
        WizarrTheme(settings.isDark(), settings.dynamicColor) {
            LandingHost(landing) {
                RevealHost(settings.isDark() to settings.dynamicColor) {
                    LockGate(settings.appLock && state !is ConnectionManager.State.SignedOut, graph.lock) {
                        SharedTransitionLayout(Modifier.fillMaxSize().background(WizarrTheme.colors.canvas)) {
                            CompositionLocalProvider(LocalSharedScope provides this) { Stages(graph, state) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stages(graph: AppGraph, state: ConnectionManager.State) {
    AnimatedContent(
        state,
        contentKey = { if (it is ConnectionManager.State.Ready) it.repository else it },
        transitionSpec = {
            when {
                initialState is ConnectionManager.State.Loading -> fadeIn(Motion.enter(220)) togetherWith fadeOut(Motion.exit(90))

                targetState is ConnectionManager.State.Ready && initialState is ConnectionManager.State.SignedOut ->
                    fadeIn(tween(420, 180)) togetherWith ExitTransition.KeepUntilTransitionsFinished
                else -> fadeIn(Motion.enter(320, 90)) togetherWith fadeOut(Motion.exit(160))
            }
        },
        label = "stage",
    ) { shown ->

        val owner = rememberViewModelStoreOwner()
        CompositionLocalProvider(LocalStageScope provides this, LocalViewModelStoreOwner provides owner) {
            when (shown) {
                ConnectionManager.State.Loading -> Box(Modifier.fillMaxSize())
                ConnectionManager.State.SignedOut -> ConnectScreen(viewModel { ConnectModel(graph) })
                is ConnectionManager.State.Ready ->
                    MainScreen(shown.repository, server = shown.repository.baseUrl?.let(ServerAddress::display))
            }
        }
    }
}
