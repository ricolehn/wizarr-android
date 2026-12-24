package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.app.LocalTabsAtBottom
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlin.math.abs
import kotlin.math.min

fun Modifier.bleed(margin: Dp) = layout { measurable, constraints ->
    val extra = margin.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
fun Modifier.softEnds(state: ScrollableState): Modifier {
    if (LocalTabsAtBottom.current) return this
    val behind by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, Motion.move(180), label = "behind")
    val ahead by animateFloatAsState(if (state.canScrollForward) 1f else 0f, Motion.move(180), label = "ahead")
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val length = 40.dp.toPx()
            fade(if (mirrored) ahead else behind, 0f, length)
            fade(if (mirrored) behind else ahead, size.width, size.width - length)
        }
}

private fun DrawScope.fade(strength: Float, edge: Float, inside: Float) {
    if (strength <= 0f) return
    val brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 1f - strength), Color.Black), edge, inside)
    drawRect(brush, Offset(min(edge, inside), 0f), Size(abs(edge - inside), size.height), blendMode = BlendMode.DstIn)
}
