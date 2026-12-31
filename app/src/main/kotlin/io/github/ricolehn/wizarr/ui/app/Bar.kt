package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.ricolehn.wizarr.ui.components.shrinking
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
internal fun SmallBar(
    title: String,
    subtitle: String?,
    fold: Fold,
    navigation: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    SideEffect { fold.way = 0f }
    TopAppBar(
        title = { Line(title, Modifier.semantics { heading() }, shrinking(LocalTextStyle.current)) },
        subtitle = {
            AnimatedVisibility(subtitle != null, enter = fadeIn(Motion.enter(200, 60)) + expandVertically(Motion.move(240)), exit = fadeOut(Motion.exit(100))) {
                Line(subtitle.orEmpty())
            }
        },
        modifier = Modifier.edge(fold).handle(fold),
        navigationIcon = navigation,
        actions = actions,

        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, subtitleContentColor = WizarrTheme.colors.fgMuted),
    )
}

private val RowHeight = 64.dp
private val Edge = 16.dp
private val Margin = 4.dp

private val Below = 28.dp

private val Air = 12.dp

@Composable
internal fun LargeBar(
    title: String,
    subtitle: String?,
    fold: Fold,
    navigation: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val type = MaterialTheme.typography
    val scheme = MaterialTheme.colorScheme
    val muted = WizarrTheme.colors.fgMuted
    val density = LocalDensity.current
    fun shrinks(from: TextStyle, to: TextStyle) = with(density) { to.fontSize.toPx() / from.fontSize.toPx() }
    val titleShrinks = shrinks(type.displaySmall, type.titleLarge)
    val lineShrinks = shrinks(type.titleMedium, type.labelMedium)
    Layout(
        contents =
            listOf(
                { CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = navigation) },
                {
                    Text(
                        title,
                        Modifier.semantics { heading() },
                        style = type.displaySmall.copy(textMotion = TextMotion.Animated),
                        softWrap = false,
                        maxLines = 1,
                    )
                },
                {
                    ProvideTextStyle(type.titleMedium.copy(color = muted, textMotion = TextMotion.Animated)) {
                        if (subtitle != null) Line(subtitle)
                    }
                },
                {
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
                    }
                },
            ),
        modifier =
            Modifier.fillMaxWidth()
                .edge(fold)
                .handle(fold)
                .semantics { isTraversalGroup = true }
                .windowInsetsPadding(TopAppBarDefaults.windowInsets),
    ) { (navigation, title, line, actions), constraints ->
        val wide = constraints.maxWidth
        val free = Constraints(maxWidth = wide)
        val icon = navigation.firstOrNull()?.measure(free)
        val buttons = actions.first().measure(free)
        val margin = Margin.roundToPx()
        val edge = Edge.roundToPx()
        val words = title.first().measure(Constraints())
        val below = line.firstOrNull()?.measure(Constraints(maxWidth = wide - 2 * edge))

        val start = if (icon == null || icon.width == 0) edge else margin + icon.width + margin
        val room = wide - start - margin - buttons.width
        fun fitting(words: Placeable, scale: Float, room: Int) = if (words.width * scale <= room) scale else room.coerceAtLeast(0) / words.width.toFloat()
        val large = fitting(words, 1f, wide - 2 * edge)
        val small = fitting(words, titleShrinks, room)
        val lineSmall = if (below == null) 1f else fitting(below, lineShrinks, room)

        val high = words.height * large + (below?.height ?: 0)
        val low = words.height * small + (below?.height ?: 0) * lineSmall

        val second = maxOf(high + Air.toPx(), (if (below != null) 88.dp else 56.dp).toPx())
        val last = below ?: words
        val foot = (Below.toPx() - (last.height - last[LastBaseline])).coerceIn(Air.toPx(), second - high)
        val row = maxOf(RowHeight.toPx(), low + Air.toPx())
        fold.way = second

        val height = row + second * (1f - fold.share)
        layout(wide, height.toInt()) {
            val middle = row.toInt()
            icon?.placeRelative(margin, (middle - icon.height) / 2)
            buttons.placeRelative(wide - margin - buttons.width, (middle - buttons.height) / 2)
            val fromTop = row + second - foot - high
            val toTop = (row - low) / 2
            val mirrored = layoutDirection == LayoutDirection.Rtl
            shrink(words, fold, mirrored, Spot(edge.toFloat(), fromTop, large), Spot(start.toFloat(), toTop, small))
            if (below != null) {
                shrink(below, fold, mirrored, Spot(edge.toFloat(), fromTop + words.height * large, 1f), Spot(start.toFloat(), toTop + words.height * small, lineSmall))
            }
        }
    }
}

private class Spot(val x: Float, val y: Float, val scale: Float)

private fun Placeable.PlacementScope.shrink(words: Placeable, fold: Fold, mirrored: Boolean, large: Spot, small: Spot) {
    words.placeRelativeWithLayer(0, 0) {
        val x = lerp(large.x, small.x, fold.share)
        transformOrigin = TransformOrigin(if (mirrored) 1f else 0f, 0f)
        translationX = if (mirrored) -x else x
        translationY = lerp(large.y, small.y, fold.share)
        scaleX = lerp(large.scale, small.scale, fold.share)
        scaleY = scaleX
    }
}

@Composable
private fun Modifier.edge(fold: Fold): Modifier {
    val line = WizarrTheme.colors.line
    val reach = with(LocalDensity.current) { 16.dp.toPx() }
    val covered by remember(fold, reach) { derivedStateOf { (fold.hidden / reach).coerceIn(0f, 1f) } }
    return drawBehind {
        if (covered > 0f) drawRect(line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()), alpha = covered)
    }
}

private fun Modifier.handle(fold: Fold): Modifier = scrollable(fold.scroll, Orientation.Vertical, reverseDirection = true)

@Composable
private fun Line(text: String, modifier: Modifier = Modifier, autoSize: TextAutoSize? = null) {
    AnimatedContent(
        text,
        transitionSpec = {
            fadeIn(Motion.enter(200, 60)) togetherWith fadeOut(Motion.exit(100)) using SizeTransform(clip = false) { _, _ -> snap() }
        },
        contentAlignment = Alignment.CenterStart,
        label = "line",
    ) {

        Text(it, if (it.isEmpty()) Modifier.clearAndSetSemantics {} else modifier, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = autoSize)
    }
}
