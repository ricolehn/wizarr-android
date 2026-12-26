package io.github.ricolehn.wizarr.ui.invites

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.LocalReducedMotion
import kotlinx.coroutines.flow.collectLatest

internal val Notch = 11.dp
private val Corner = 24.dp

internal val TopShape: Shape = HalfShape(bottom = false)

internal val StubShape: Shape = HalfShape(bottom = true)

private class HalfShape(private val bottom: Boolean) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val notch = with(density) { Notch.toPx() }
        val corner = with(density) { Corner.toPx() }.coerceAtMost(size.height / 2)
        val (w, h) = size
        val path = Path().apply {
            moveTo(corner, 0f)
            lineTo(w - corner, 0f)
            arcTo(Rect(Offset(w - corner, corner), corner), -90f, 90f, false)
            lineTo(w, h - notch)
            arcTo(Rect(Offset(w, h), notch), -90f, -90f, false)
            lineTo(notch, h)
            arcTo(Rect(Offset(0f, h), notch), 0f, -90f, false)
            lineTo(0f, corner)
            arcTo(Rect(Offset(corner, corner), corner), 180f, 90f, false)
            close()
        }
        if (bottom) {
            path.transform(
                Matrix().apply {
                    translate(0f, h)
                    scale(1f, -1f)
                }
            )
        }
        return Outline.Generic(path)
    }
}

internal class RowShape(private val stub: Dp, private val corner: Dp = 18.dp, private val notch: Dp = 7.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { notch.toPx() }
        val c = with(density) { corner.toPx() }
        val at = with(density) { stub.toPx() }.let { if (layoutDirection == LayoutDirection.Rtl) size.width - it else it }
        val (w, h) = size
        return Outline.Generic(
            Path().apply {
                moveTo(c, 0f)
                lineTo(at - r, 0f)
                arcTo(Rect(Offset(at, 0f), r), 180f, -180f, false)
                lineTo(w - c, 0f)
                arcTo(Rect(Offset(w - c, c), c), -90f, 90f, false)
                lineTo(w, h - c)
                arcTo(Rect(Offset(w - c, h - c), c), 0f, 90f, false)
                lineTo(at + r, h)
                arcTo(Rect(Offset(at, h), r), 0f, -180f, false)
                lineTo(c, h)
                arcTo(Rect(Offset(c, h - c), c), 90f, 90f, false)
                lineTo(0f, c)
                arcTo(Rect(Offset(c, c), c), 180f, 90f, false)
                close()
            }
        )
    }
}

internal fun Modifier.perforated(color: Color): Modifier = drawWithContent {
    drawContent()
    val dash = 5.dp.toPx()
    val inset = Notch.toPx() + dash * 1.6f
    drawLine(
        color,
        Offset(inset, size.height),
        Offset(size.width - inset, size.height),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 1.5f)),
    )
}

internal fun Modifier.shine(progress: () -> Float): Modifier =

    graphicsLayer { compositingStrategy = if (progress() in 0.001f..0.999f) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithContent {
            drawContent()
            band(progress())
        }

private fun DrawScope.band(at: Float) {
    if (at <= 0f || at >= 1f) return
    val width = size.width * 0.5f
    val x = -width * 1.4f + at * (size.width + width * 2.4f)
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = 0.34f),
            1f to Color.Transparent,
            start = Offset(x, 0f),
            end = Offset(x + width, width * 0.55f),
        ),
        blendMode = BlendMode.SrcAtop,
    )
}

@Composable
internal fun Modifier.tilts(): Modifier {
    if (LocalReducedMotion.current) return this
    val lean = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    var finger by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(lean) {
        snapshotFlow { finger }.collectLatest { at -> lean.animateTo(at ?: Offset.Zero, if (at != null) spring(0.8f, 420f) else spring(0.42f, 170f)) }
    }
    return pointerInput(Unit) {
            fun lean(at: Offset) =
                Offset((at.x / size.width * 2 - 1).coerceIn(-1f, 1f), (at.y / size.height * 2 - 1).coerceIn(-1f, 1f))
            awaitEachGesture {
                var touch: PointerInputChange? = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                try {
                    while (touch != null) {
                        finger = lean(touch.position)
                        touch = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }
                    }
                } finally {
                    finger = null
                }
            }
        }
        .graphicsLayer {
            rotationY = lean.value.x * 7f
            rotationX = -lean.value.y * 5f
            cameraDistance = 14f * density
        }
}
