package io.github.ricolehn.wizarr.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun CinemaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = WizarrTheme.colors.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, WizarrTheme.colors.line)
    if (onClick == null) {
        Surface(modifier, shape, color, border = border) { Column(content = content) }
    } else {
        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick,
            modifier.pressScale(interaction),
            shape = shape,
            color = color,
            border = border,
            interactionSource = interaction,
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.97f): Modifier {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by
        animateFloatAsState(if (isPressed) pressed else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

enum class Tone { Neutral, Accent, Success, Warning, Danger }

val Tone.text: Color
    @Composable
    get() =
        with(WizarrTheme.colors) {
            when (this@text) {
                Tone.Neutral -> fgMuted
                Tone.Accent -> accentText
                Tone.Success -> success
                Tone.Warning -> warning
                Tone.Danger -> danger
            }
        }

val Tone.soft: Color
    @Composable
    get() =
        with(WizarrTheme.colors) {
            when (this@soft) {
                Tone.Neutral -> surface3
                Tone.Accent -> accentSoft
                Tone.Success -> successSoft
                Tone.Warning -> warningSoft
                Tone.Danger -> dangerSoft
            }
        }

val Tone.dot: Color
    @Composable
    get() =
        with(WizarrTheme.colors) {
            when (this@dot) {
                Tone.Neutral -> fgSubtle
                Tone.Accent -> accent
                Tone.Success -> successDot
                Tone.Warning -> warningDot
                Tone.Danger -> danger
            }
        }

val Tone.strong: Color
    @Composable
    get() =
        with(WizarrTheme.colors) {
            when (this@strong) {
                Tone.Danger -> dangerFill
                Tone.Accent -> accentFill
                else -> surface4
            }
        }

val Tone.onStrong: Color
    @Composable
    get() =
        with(WizarrTheme.colors) {
            when (this@onStrong) {
                Tone.Danger -> Color.White
                Tone.Accent -> onAccentFill
                else -> fg
            }
        }

@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier, dot: Boolean = true) {
    Row(
        modifier.clip(CircleShape).background(tone.soft).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) Box(Modifier.size(6.dp).background(tone.dot, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tone.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun CountBadge(count: Int, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral) {
    Box(
        modifier.clip(CircleShape).background(tone.soft).padding(horizontal = 9.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        RollingNumber(count, style = MaterialTheme.typography.labelMediumEmphasized, color = tone.text)
    }
}

@Composable
fun Figure(value: String, label: String, modifier: Modifier = Modifier, order: Int = 0, rolls: Boolean = true) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        RollingText(value, order, style = MaterialTheme.typography.headlineSmall, rolls = rolls)
        Text(label, style = MaterialTheme.typography.bodySmall, color = WizarrTheme.colors.fgMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    count: Int? = null,
    countTone: Tone = Tone.Neutral,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Text(
                title,
                Modifier.weight(1f, fill = false).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = usualLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) CountBadge(count, tone = countTone)
        }
        action?.invoke(this)
    }
}
