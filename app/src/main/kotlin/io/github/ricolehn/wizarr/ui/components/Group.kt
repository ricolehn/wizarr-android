package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

val GroupGap = 2.dp

@Composable
private fun rowColors(selected: Boolean): ListItemColors {
    val colors = WizarrTheme.colors

    val share by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "selected")
    val container = lerp(colors.surface, colors.accentSoft.compositeOver(colors.surface), share.coerceIn(0f, 1f))
    return ListItemDefaults.segmentedColors(
        containerColor = container,
        contentColor = colors.fg,
        leadingContentColor = colors.fgMuted,
        trailingContentColor = colors.fgMuted,
        supportingContentColor = colors.fgMuted,
        disabledContainerColor = colors.surface,
        disabledContentColor = colors.fgSubtle,
        disabledLeadingContentColor = colors.fgSubtle,
        disabledTrailingContentColor = colors.fgSubtle,
        disabledSupportingContentColor = colors.fgSubtle,
        selectedContainerColor = container,
        selectedContentColor = colors.fg,
        selectedLeadingContentColor = colors.fgMuted,
        selectedTrailingContentColor = colors.fgMuted,
        selectedSupportingContentColor = colors.fgMuted,
    )
}

@Composable
fun GroupRow(
    title: String,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    text: String? = null,
    textColor: Color = WizarrTheme.colors.fgMuted,

    textLeading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,

    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,

    wide: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val below = trailing.takeIf { wide && largeText }
    val beside = trailing.takeIf { below == null }
    val lines = if (largeText) 6 else 2
    val about: (@Composable () -> Unit)? =
        text?.let {
            {
                val words: @Composable () -> Unit = { Words(it, MaterialTheme.typography.bodyMedium, color = textColor, maxLines = lines) }
                if (textLeading == null) words()
                else
                    Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        textLeading()
                        words()
                    }
            }
        }
    val supporting: (@Composable () -> Unit)? =
        if (below == null) about
        else {
            {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    about?.invoke()
                    below()
                }
            }
        }
    val headline: @Composable () -> Unit = {
        Words(title, MaterialTheme.typography.titleMedium, titleModifier, maxLines = lines)
    }
    val padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    if (onClick == null) {
        SegmentedListItem(
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            leadingContent = leading,
            trailingContent = beside,
            supportingContent = supporting,
            verticalAlignment = Alignment.CenterVertically,
            colors = rowColors(selected),
            contentPadding = padding,
            content = headline,
        )
    } else {
        SegmentedListItem(
            onClick = onClick,
            shapes = shapes,
            modifier = modifier,
            enabled = enabled,
            leadingContent = leading,
            trailingContent = beside,
            supportingContent = supporting,
            verticalAlignment = Alignment.CenterVertically,
            onLongClick = onLongClick,
            colors = rowColors(selected),
            contentPadding = padding,
            content = headline,
        )
    }
}

@Composable
fun SwitchRow(
    title: String,
    on: Boolean,
    onChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    text: String? = null,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    SegmentedListItem(
        checked = on,
        onCheckedChange = {
            haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChange(it)
        },

        shapes = shapes.copy(selectedShape = shapes.shape),
        modifier = modifier.semantics { role = Role.Switch },
        enabled = enabled,
        leadingContent = leading,
        trailingContent = { WizarrSwitch(on, enabled) },
        supportingContent =
            text?.let { { Words(it, MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted) } },
        verticalAlignment = Alignment.CenterVertically,
        colors = rowColors(selected = false),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        content = { Words(title, MaterialTheme.typography.titleMedium) },
    )
}

@Composable
fun WizarrSwitch(on: Boolean, enabled: Boolean = true) {
    val colors = WizarrTheme.colors
    Switch(
        on,
        null,
        enabled = enabled,
        thumbContent = if (on) ({ Glyph(R.drawable.ic_check, size = 16.dp) }) else null,
        colors =
            SwitchDefaults.colors(
                checkedTrackColor = colors.accentFill,
                checkedThumbColor = colors.onAccentFill,
                checkedIconColor = colors.accentFill,
                uncheckedTrackColor = colors.surface3,
                uncheckedThumbColor = colors.fgSubtle,
                uncheckedBorderColor = colors.fgSubtle,
            ),
    )
}

@Composable
fun GlyphTile(@DrawableRes icon: Int, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral, size: Dp = 40.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(tone.soft),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, size = size * 0.52f, tint = tone.text)
    }
}

@Composable
fun Banner(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    @DrawableRes icon: Int,
    tone: Tone = Tone.Neutral,
    actions: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (tone == Tone.Neutral) WizarrTheme.colors.surface else tone.soft,
        contentColor = WizarrTheme.colors.fg,
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Glyph(icon, size = 22.dp, tint = tone.text)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
                if (actions != null) Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
            }
        }
    }
}

@Composable
fun Rows(vararg rows: (@Composable (Int, Int) -> Unit)?, modifier: Modifier = Modifier) {
    val shown = rows.filterNotNull()
    if (shown.isEmpty()) return
    Group(modifier) { shown.forEachIndexed { index, row -> row(index, shown.size) } }
}

@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GroupGap), content = content)
}
