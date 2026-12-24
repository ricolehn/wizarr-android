package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.app.LocalSwipingBack
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Stable
class Entrance internal constructor(private val clock: Animatable<Float, *>) {
    internal fun progress(index: Int): Float {
        val time = clock.value * TOTAL
        val raw = ((time - index.coerceAtMost(MAX_INDEX) * Motion.STAGGER) / RISE).coerceIn(0f, 1f)
        return Motion.Decelerate.transform(raw)
    }

    internal companion object {
        const val RISE = 420f
        const val MAX_INDEX = 9
        const val TOTAL = RISE + MAX_INDEX * Motion.STAGGER
    }
}

@Composable
fun rememberEntrance(ready: Boolean = true): Entrance {
    val swiping = LocalSwipingBack.current
    var played by rememberSaveable { mutableStateOf(swiping.value) }
    val clock = remember { Animatable(if (played) 1f else 0f) }
    val there by rememberUpdatedState(ready)
    LaunchedEffect(clock) {
        if (played) return@LaunchedEffect
        if (!there) withTimeoutOrNull(PATIENCE) { snapshotFlow { there }.first { it } }
        played = true
        clock.animateTo(1f, tween(Entrance.TOTAL.toInt(), easing = LinearEasing))
    }
    return remember(clock) { Entrance(clock) }
}

@Composable
fun rememberReturning(): Boolean {
    val swiping = LocalSwipingBack.current
    var seen by rememberSaveable { mutableStateOf(swiping.value) }
    val returning = remember { seen }
    LaunchedEffect(Unit) { seen = true }
    return returning
}

private const val PATIENCE = 180L

fun Modifier.rise(entrance: Entrance, index: Int): Modifier = graphicsLayer {
    val progress = entrance.progress(index)
    alpha = progress
    translationY = (1f - progress) * 18.dp.toPx()
}
