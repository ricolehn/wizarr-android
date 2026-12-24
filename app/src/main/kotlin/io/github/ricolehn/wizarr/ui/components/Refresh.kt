package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@Stable
class Refresh internal constructor(private val scope: CoroutineScope, private val work: suspend () -> Unit) {
    internal val pull: PullToRefreshState = Pull()

    var running by mutableStateOf(false)
        private set

    internal fun start() {
        if (running) return
        running = true
        scope.launch {

            val pause = async { delay(700) }
            try {
                work()
                pause.await()
            } finally {
                running = false
            }
        }
    }

    private class Pull(private val state: PullToRefreshState = PullToRefreshState()) : PullToRefreshState by state {
        override suspend fun animateToHidden() {
            if (state.distanceFraction != 0f) state.animateToHidden()
        }
    }
}

@Composable
fun rememberRefresh(onRefresh: suspend () -> Unit): Refresh {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val work by rememberUpdatedState(onRefresh)
    val refresh = remember(scope) { Refresh(scope) { work() } }
    LaunchedEffect(refresh) {
        snapshotFlow { refresh.pull.distanceFraction >= 1f }
            .distinctUntilChanged()
            .drop(1)
            .filter { it && !refresh.running }
            .collect { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    }
    return refresh
}

fun Modifier.refreshes(refresh: Refresh?): Modifier =
    if (refresh == null) this else pullToRefresh(refresh.running, refresh.pull, onRefresh = refresh::start)

@Composable
fun RefreshWizard(refresh: Refresh, padding: PaddingValues, modifier: Modifier = Modifier) {
    val state = refresh.pull
    val label = stringResource(R.string.refreshing)
    val still = LocalReducedMotion.current
    val bob =
        if (refresh.running && !still) {
            rememberInfiniteTransition(label = "hat")
                .animateFloat(
                    1f,
                    0.1f,
                    infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "hat",
                )
        } else null
    Box(
        modifier
            .offset { IntOffset(0, padding.calculateTopPadding().roundToPx()) }
            .graphicsLayer {
                val pull = state.distanceFraction.coerceAtLeast(0f)
                translationY = pull.coerceAtMost(1.6f) * 64.dp.toPx() - size.height
                val scale = (0.5f + pull * 0.5f).coerceAtMost(1f)
                scaleX = scale
                scaleY = scale
                alpha = (pull * 2.5f).coerceAtMost(1f)
            }
            .shadow(6.dp, CircleShape)
            .semantics { if (refresh.running) contentDescription = label }
    ) {
        WizarrLogo(44.dp) { bob?.value ?: ((state.distanceFraction - 0.35f) / 0.65f).coerceIn(0f, 1.25f) }
    }
}
