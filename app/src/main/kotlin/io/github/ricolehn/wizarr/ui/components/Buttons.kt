package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.copyText
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.delay

enum class Phase { Idle, Working, Done }

enum class ButtonKind {
    Primary,
    Secondary,

    Quiet,

    Faint,
    Danger,
}

enum class ButtonSize(val height: Dp, val padding: Dp, val corner: Dp, val icon: Dp) {
    Small(40.dp, 16.dp, 12.dp, 18.dp),
    Medium(48.dp, 20.dp, 14.dp, 20.dp),
    Large(56.dp, 24.dp, 16.dp, 22.dp),
}

@Composable
private fun colorsOf(kind: ButtonKind): ButtonColors {
    val colors = WizarrTheme.colors
    val (container, content) =
        when (kind) {
            ButtonKind.Primary -> colors.accentFill to colors.onAccentFill
            ButtonKind.Secondary -> colors.surface3 to colors.fg
            ButtonKind.Quiet -> Color.Transparent to colors.accentText
            ButtonKind.Faint -> Color.Transparent to colors.fgSubtle
            ButtonKind.Danger -> colors.dangerSoft to colors.danger
        }
    return ButtonDefaults.buttonColors(
        containerColor = container,
        contentColor = content,
        disabledContainerColor = if (container == Color.Transparent) Color.Transparent else colors.surface3.copy(alpha = 0.6f),
        disabledContentColor = colors.fgSubtle,
    )
}

@Composable
fun WizarrButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    size: ButtonSize = ButtonSize.Medium,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    phase: Phase = Phase.Idle,
    spoken: String? = null,
    again: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(phase) { if (phase == Phase.Done) haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
    val working = stringResource(R.string.working)
    val done = stringResource(R.string.done)
    Button(
        onClick = { if (phase == Phase.Idle || again && phase == Phase.Done) onClick() },
        shapes = ButtonShapes(RoundedCornerShape(size.corner), RoundedCornerShape(size.height / 2)),
        modifier =
            modifier.heightIn(min = size.height).semantics {
                if (phase != Phase.Idle) {
                    contentDescription = if (phase == Phase.Working) working else done
                    liveRegion = LiveRegionMode.Polite
                } else if (spoken != null) {
                    contentDescription = spoken
                }
            },
        enabled = enabled,
        colors = colorsOf(kind),
        contentPadding = PaddingValues(horizontal = size.padding, vertical = 8.dp),
    ) {
        PhaseContent(phase, size.icon) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icon?.let { Glyph(it, size = size.icon) }

                Words(
                    text,
                    MaterialTheme.typography.labelLarge.copy(lineBreak = LineBreak.Heading, textAlign = TextAlign.Center),
                    Modifier.weight(1f, fill = false),
                    maxLines = 3,
                )
            }
        }
    }
}

@Composable
private fun PhaseContent(phase: Phase, iconSize: Dp, label: @Composable () -> Unit) {
    val transition = updateTransition(phase, label = "button phase")
    val scale by
        transition.animateFloat({ if (targetState == Phase.Idle) Motion.pop() else Motion.exit(120) }, label = "label scale") {
            if (it == Phase.Idle) 1f else 0.85f
        }
    val alpha by
        transition.animateFloat({ if (targetState == Phase.Idle) Motion.enter(200) else Motion.exit(100) }, label = "label alpha") {
            if (it == Phase.Idle) 1f else 0f
        }
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
        ) {
            label()
        }
        transition.AnimatedContent(
            Modifier.matchParentSize().wrapContentSize(unbounded = true),
            transitionSpec = {
                (fadeIn(Motion.enter(200)) + scaleIn(Motion.pop(), initialScale = 0.5f) togetherWith
                        fadeOut(Motion.exit(100)) + scaleOut(Motion.exit(120), targetScale = 0.8f))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            contentAlignment = Alignment.Center,
        ) { shown ->
            when (shown) {
                Phase.Idle -> Spacer(Modifier.size(iconSize))
                Phase.Working -> LoadingIndicator(Modifier.size(iconSize + 10.dp), color = LocalContentColor.current)
                Phase.Done -> Glyph(R.drawable.ic_check, size = iconSize + 4.dp)
            }
        }
    }
}

@Composable
fun GlyphButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    enabled: Boolean = true,
    filled: Boolean = false,

    spoken: String = label,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            modifier = modifier,
            enabled = enabled,
            colors =
                if (filled) IconButtonDefaults.filledTonalIconButtonColors(WizarrTheme.colors.surface3, tint)
                else IconButtonDefaults.iconButtonColors(contentColor = tint),
        ) {
            Glyph(icon, spoken)
        }
    }
}

@Composable
fun CopyButton(
    label: String,
    text: String,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
    filled: Boolean = false,

    spoken: String = label,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var copies by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        copied = true
        delay(1_600)
        copied = false
    }
    val name = if (copied) stringResource(R.string.copied) else spoken
    IconButton(
        onClick = {
            context.copyText(label, text, secret)
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            copies++
        },
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier,
        colors =
            if (filled) IconButtonDefaults.filledTonalIconButtonColors(WizarrTheme.colors.surface3, WizarrTheme.colors.fg)
            else IconButtonDefaults.iconButtonColors(contentColor = WizarrTheme.colors.fgMuted),
    ) {
        AnimatedContent(
            copied,
            transitionSpec = {
                fadeIn(Motion.enter(160)) + scaleIn(Motion.pop(), initialScale = 0.4f) togetherWith
                    fadeOut(Motion.exit(90)) + scaleOut(Motion.exit(110), targetScale = 0.6f)
            },
            label = "copy",
        ) { done ->
            Glyph(
                if (done) R.drawable.ic_check else R.drawable.ic_content_copy,
                name,
                size = 22.dp,
                tint = if (done) WizarrTheme.colors.success else LocalContentColor.current,
            )
        }
    }
}
