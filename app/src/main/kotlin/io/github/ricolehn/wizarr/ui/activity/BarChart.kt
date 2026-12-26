package io.github.ricolehn.wizarr.ui.activity

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.components.rememberReturning
import io.github.ricolehn.wizarr.ui.components.sideways
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

data class BarData(val values: List<Float>, val ceiling: Float) {

    fun shares(): List<Float> = values.map { if (ceiling > 0f) it / ceiling else 0f }
}

data class Tick(val index: Int, val text: String)

@Composable
fun BarChart(
    data: BarData?,
    count: Int,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    ticks: List<Tick>,

    lines: Pair<String, String>?,
    summary: String,
    describe: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = WizarrTheme.colors
    val still = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current

    val measurer = rememberTextMeasurer(cacheSize = 32)
    val labels = MaterialTheme.typography.labelSmall.copy(color = colors.fgSubtle)

    val gutter =
        remember(lines, labels) {
            lines?.toList()?.maxOf { measurer.measure(it, labels).size.width }
        }
    val waiting = remember(count) { List(count) { waiting(it, count) } }
    val growth = remember { Animatable(1f) }
    val returning = rememberReturning()
    var from by remember { mutableStateOf(if (returning && data != null) data.shares() else waiting) }
    var to by remember { mutableStateOf(from) }
    val real by animateFloatAsState(if (data != null) 1f else 0f, Motion.move(if (data != null) 420 else 200), label = "real")

    LaunchedEffect(data, count) {
        val next = data?.shares() ?: waiting
        if (next == to) return@LaunchedEffect

        from = if (to.size == next.size) List(next.size) { height(from[it], to[it], growth.value, it, next.size) } else next.map { 0f }
        to = next
        growth.snapTo(0f)
        growth.animateTo(1f, tween(GROW_MILLIS, easing = LinearEasing))
    }

    val swing =
        if (data == null && !still) {
            rememberInfiniteTransition("waiting")
                .animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart), "swing")
        } else {
            null
        }

    val choose by rememberUpdatedState { index: Int? ->
        if (index != selected) {
            if (index != null) haptics.performHapticFeedback(if (count > 14) HapticFeedbackType.SegmentFrequentTick else HapticFeedbackType.SegmentTick)
            onSelect(index)
        }
    }
    val current by rememberUpdatedState(selected)
    val focus by animateFloatAsState(if (selected != null) 1f else 0f, Motion.move(160), label = "focus")
    var last by remember(count) { mutableStateOf(selected) }
    if (selected != null) last = selected

    Canvas(
        modifier
            .semantics {
                contentDescription = summary
                if (data != null) {

                    progressBarRangeInfo = ProgressBarRangeInfo((selected ?: (count - 1)).toFloat(), 0f..(count - 1f), (count - 2).coerceAtLeast(0))
                    stateDescription = describe(selected ?: (count - 1))
                    setProgress { target ->
                        choose(target.roundToInt().coerceIn(0, count - 1))
                        true
                    }
                }
            }
            .pointerInput(data != null, count, gutter) {
                if (data == null) return@pointerInput
                fun at(x: Float) = (x / plot(size.width.toFloat(), gutter) * count).toInt().coerceIn(0, count - 1)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.type == PointerType.Mouse || down.isConsumed) return@awaitEachGesture
                    val before = current
                    if (sideways(down) != null) {
                        choose(at(currentEvent.changes.first { it.id == down.id }.position.x))
                        horizontalDrag(down.id) { change ->
                            choose(at(change.position.x))
                            change.consume()
                        }
                    } else if (currentEvent.changes.all { it.changedToUp() || !it.pressed } && currentEvent.changes.none { it.isConsumed }) {

                        val index = at(down.position.x)
                        choose(if (index == before) null else index)
                    }
                }
            }
            .pointerInput(data != null, count, gutter) {
                if (data == null) return@pointerInput
                val plot = plot(size.width.toFloat(), gutter)
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val pointer = event.changes.first()
                        if (pointer.type != PointerType.Mouse) continue
                        when (event.type) {
                            PointerEventType.Move,
                            PointerEventType.Enter -> choose((pointer.position.x / plot * count).toInt().coerceIn(0, count - 1))
                            PointerEventType.Exit -> choose(null)
                        }
                    }
                }
            }
    ) {
        val words = measurer.measure("0", labels).size.height
        val floor = size.height - words - TICK_GAP.toPx()
        val ceiling = words / 2f
        val room = floor - ceiling
        val hair = 1.dp.toPx()
        val plot = plot(size.width, gutter)

        listOf(ceiling, ceiling + room / 2, floor + hair / 2).forEach { y -> drawLine(colors.line, Offset(0f, y), Offset(plot, y), hair) }

        val slot = plot / count
        val width = (slot - 2.dp.toPx()).coerceAtMost(24.dp.toPx()).coerceAtLeast(1f)
        repeat(count) { index ->
            val sway = swing?.value?.let { 1f + 0.35f * sin(it + index * 0.8f) } ?: 1f
            val part = if (from.size == count && to.size == count) height(from[index], to[index], growth.value, index, count) else 0f
            val tall = (part * sway * room).coerceIn(0f, room)
            val strong = if (index == last) 1f else 1f - 0.62f * focus
            val color = lerp(colors.surface3, colors.accent, real).copy(alpha = strong)
            bar(slot * index + (slot - width) / 2, floor, width, tall, color)
        }

        if (lines != null) {
            listOf(lines.first to ceiling, lines.second to ceiling + room / 2).forEach { (text, y) ->
                val laid = measurer.measure(text, labels)
                drawText(laid, topLeft = Offset(size.width - laid.size.width, y - laid.size.height / 2f), alpha = real)
            }
        }

        val placed =
            ticks.map { tick ->
                val laid = measurer.measure(tick.text, labels, softWrap = false, maxLines = 1)
                laid to (slot * (tick.index + 0.5f) - laid.size.width / 2f).coerceIn(0f, (size.width - laid.size.width).coerceAtLeast(0f))
            }
        val gap = 6.dp.toPx()
        val fitting =
            (1..ticks.size.coerceAtLeast(1)).firstNotNullOf { stride ->
                val kept = placed.filterIndexed { index, _ -> (placed.lastIndex - index) % stride == 0 }
                kept.takeIf { it.zipWithNext().all { (left, right) -> left.second + left.first.size.width + gap <= right.second } }
            }
        fitting.forEach { (laid, x) -> drawText(laid, topLeft = Offset(x, size.height - laid.size.height)) }
    }
}

private fun DrawScope.bar(left: Float, floor: Float, width: Float, tall: Float, color: Color) {
    if (tall <= 0f) return
    val radius = CornerRadius(minOf(4.dp.toPx(), width / 2, tall))
    val shape = Path().apply { addRoundRect(RoundRect(Rect(left, floor - tall, left + width, floor), topLeft = radius, topRight = radius)) }
    drawPath(shape, color)
}

private fun height(from: Float, to: Float, growth: Float, index: Int, count: Int): Float {
    val delay = SPREAD * index / count.coerceAtLeast(1)
    val mine = ((growth - delay) / (1f - SPREAD)).coerceIn(0f, 1f)
    return from + (to - from) * Motion.Emphasized.transform(mine)
}

private fun waiting(index: Int, count: Int): Float = 0.2f + 0.14f * (1f + sin(index * 24f / count))

private fun Density.plot(width: Float, gutter: Int?): Float = width - (gutter?.toFloat() ?: 28.dp.toPx()) - 8.dp.toPx()

private const val GROW_MILLIS = 720
private const val SPREAD = 0.45f
private val TICK_GAP = 8.dp
