package io.github.ricolehn.wizarr.ui.components

import io.github.ricolehn.wizarr.ui.theme.Motion
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SwipeAway(
    label: String,
    @DrawableRes icon: Int,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Neutral,
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    bothWays: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val gone by rememberUpdatedState(onGone)

    val swipe = remember(scope) { Swipe(scope) { gone() } }
    val haptics = LocalHapticFeedback.current
    val end = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    Box(
        modifier
            .semantics { customActions = listOf(CustomAccessibilityAction(label) { onGone(); true }) }
            .pointerInput(swipe, enabled, bothWays, end) {
                if (!enabled) return@pointerInput
                awaitEachGesture {

                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.isConsumed || swipe.leaving) return@awaitEachGesture
                    val tracker = VelocityTracker()
                    val caught = swipe.offset != 0f
                    if (caught) down.consume()
                    val start = if (caught) 0f else sideways(down, only = if (bothWays) 0f else -end, tracker) ?: return@awaitEachGesture
                    swipe.hold()
                    fun move(by: Float) {
                        val before = swipe.armed
                        swipe.move((swipe.offset + by * end).let { if (bothWays) it else it.coerceAtMost(0f) }, size.width, this)
                        if (swipe.armed != before) {
                            haptics.performHapticFeedback(if (before) HapticFeedbackType.SegmentTick else HapticFeedbackType.GestureThresholdActivate)
                        }
                    }
                    var lifted = false
                    try {
                        move(start)
                        lifted =
                            horizontalDrag(down.id) { change ->
                                tracker.addPointerInputChange(change)
                                move(change.positionChange().x)
                                change.consume()
                            }
                    } finally {
                        swipe.release(if (lifted) tracker.calculateVelocity().x * end else null, size.width, this)
                    }
                }
            }
    ) {
        Behind(swipe, label, icon, tone, shape, Modifier.matchParentSize())
        Box(Modifier.offset { IntOffset(swipe.offset.roundToInt(), 0) }) { content() }
    }
}

@Stable
private class Swipe(private val scope: CoroutineScope, private val onGone: () -> Unit) {

    var offset by mutableFloatStateOf(0f)
        private set

    var armed by mutableStateOf(false)
        private set

    var leaving by mutableStateOf(false)
        private set

    private var job: Job? = null

    fun hold() {
        job?.cancel()
    }

    fun move(to: Float, width: Int, density: Density) =
        with(density) {
            val reach = minOf(REACH.toPx(), width * 0.4f)
            offset = to

            armed = abs(to) >= if (armed) reach - SLACK.toPx() else reach
        }

    fun release(velocity: Float?, width: Int, density: Density) {
        val side = sign(offset)
        val along = (velocity ?: 0f) * side
        val away =
            velocity != null &&
                with(density) { if (armed) along > -BACK.toPx() else abs(offset) >= LEAST.toPx() && along >= FLICK.toPx() }
        job = scope.launch { if (away) leave(side, velocity, width, density) else back(velocity ?: 0f, width, density) }
    }

    private suspend fun leave(side: Float, velocity: Float, width: Int, density: Density) {
        leaving = true
        armed = true
        try {

            animate(offset, side * width * 1.2f, velocity, spring(stiffness = 500f)) { value, _ ->
                offset = if (abs(value) < width) value else side * width
                if (abs(value) >= width) throw Out
            }
        } catch (_: Out) {}
        onGone()

        delay(1_000)
        leaving = false
        back(0f, width, density)
    }

    private suspend fun back(velocity: Float, width: Int, density: Density) {
        val side = sign(offset)
        animate(offset, 0f, velocity, spring(stiffness = 500f)) { value, _ ->

            move(if (value * side > 0f) value else 0f, width, density)
        }
    }

    private object Out : RuntimeException() {
        private fun readResolve(): Any = Out
    }

    private companion object {
        val REACH = 120.dp
        val SLACK = 16.dp

        val LEAST = 48.dp
        val FLICK = 900.dp

        val BACK = 300.dp
    }
}

@Composable
private fun Behind(swipe: Swipe, label: String, @DrawableRes icon: Int, tone: Tone, shape: Shape, modifier: Modifier) {
    val side by remember(swipe) { derivedStateOf { sign(swipe.offset) } }
    if (side == 0f) return
    val armed = swipe.armed
    val colors = WizarrTheme.colors
    val quick = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val back by animateColorAsState(if (armed) tone.strong else colors.surface3, quick, label = "swipe")
    val front by animateColorAsState(if (armed) tone.onStrong else colors.fgMuted, quick, label = "swipe")
    val scale by animateFloatAsState(if (armed) 1.15f else 0.85f, Motion.pop(), label = "swipe")
    Row(
        modifier.clip(shape).background(back).padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, if (side > 0f) Alignment.Start else Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(
            icon,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            size = 22.dp,
            tint = front,
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = front, maxLines = 1)
    }
}

internal suspend fun AwaitPointerEventScope.sideways(down: PointerInputChange, only: Float = 0f, tracker: VelocityTracker? = null): Float? {
    val slop = viewConfiguration.touchSlop
    var delta = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        val step = change.positionChange()
        if (!change.pressed || step != Offset.Zero && change.isConsumed) return null
        tracker?.addPointerInputChange(change)
        delta += step
        if (abs(delta.x) > slop && abs(delta.x) > 1.5f * abs(delta.y)) {
            if (only != 0f && sign(delta.x) != only) return null
            change.consume()
            return sign(delta.x) * minOf(abs(delta.x) - slop, abs(step.x))
        }
        awaitPointerEvent(PointerEventPass.Final)
        if (step != Offset.Zero && change.isConsumed) return null
    }
}
