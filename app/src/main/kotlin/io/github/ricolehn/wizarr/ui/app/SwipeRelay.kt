package io.github.ricolehn.wizarr.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import kotlin.math.pow

@Composable
internal fun SwipeRelay(content: @Composable () -> Unit) {
    val outside = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
    val inside = rememberNavigationEventDispatcherOwner(parent = null)
    val relay = remember { Relay() }
    DisposableEffect(outside, inside, relay) {
        outside.addHandler(relay.handler)
        inside.navigationEventDispatcher.addInput(relay)
        onDispose {
            relay.handler.remove()
            inside.navigationEventDispatcher.removeInput(relay)
        }
    }
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides inside, content)
}

private class Relay : NavigationEventInput() {
    val handler =
        object : NavigationEventHandler<NavigationEventInfo>(NavigationEventInfo.None, false) {
            override fun onBackStarted(event: NavigationEvent) = dispatchOnBackStarted(event.held())

            override fun onBackProgressed(event: NavigationEvent) = dispatchOnBackProgressed(event.held())

            override fun onBackCancelled() = dispatchOnBackCancelled()

            override fun onBackCompleted() = dispatchOnBackCompleted()
        }

    override fun onHasEnabledBackHandlersChanged(hasEnabledBackHandlers: Boolean) {
        handler.isBackEnabled = hasEnabledBackHandlers
    }
}

private const val HELD = 0.6f

private fun held(progress: Float) = HELD * (1f - (1f - progress.coerceIn(0f, 1f)).pow(1f / HELD))

private fun NavigationEvent.held() = NavigationEvent(swipeEdge, held(progress), touchX, touchY, frameTimeMillis)
