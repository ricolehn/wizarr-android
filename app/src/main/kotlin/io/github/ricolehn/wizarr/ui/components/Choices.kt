package io.github.ricolehn.wizarr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun <T> Choices(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,

    about: String? = null,
    label: @Composable (T) -> String,
) {
    val haptics = LocalHapticFeedback.current
    fun choose(option: T) {
        if (option == selected) return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onSelect(option)
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val labels = options.map { label(it) }
        val widths = segmentWidths(labels, maxWidth - ButtonGroupDefaults.ConnectedSpaceBetween * (options.size - 1))
        if (widths != null) {
            Segments(options, selected, labels, about, widths) { choose(it) }
        } else {
            FlowRow(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(CHIP_ROWS),
            ) {
                options.forEachIndexed { index, option -> Chip(labels[index], option == selected, about = about) { choose(option) } }
            }
        }
    }
}

@Composable
private fun segmentWidths(labels: List<String>, room: Dp): List<Dp>? {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    return remember(labels, room, style, density) {
        val needed = labels.map { with(density) { measurer.measure(it, style, maxLines = 1).size.width.toDp() } + SEGMENT_PADDING * 2 + 1.dp }
        val spare = room - needed.fold(0.dp) { sum, width -> sum + width }
        when {
            needed.max() <= room / labels.size -> labels.map { room / labels.size }
            spare >= 0.dp -> needed.map { it + spare / labels.size }
            else -> null
        }
    }
}

private val SEGMENT_PADDING = 8.dp

@Composable
private fun <T> Segments(
    options: List<T>,
    selected: T?,
    labels: List<String>,
    about: String?,
    widths: List<Dp>,
    onChoose: (T) -> Unit,
) {
    val colors = WizarrTheme.colors
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val chosen = option == selected
            ToggleButton(
                checked = chosen,
                onCheckedChange = { onChoose(option) },
                modifier =
                    Modifier.weight(widths[index].value).heightIn(min = 48.dp).semantics {
                        role = Role.RadioButton
                        this.selected = chosen
                        if (about != null) contentDescription = "$about, ${labels[index]}"
                    },
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                colors =
                    ToggleButtonDefaults.colors(
                        containerColor = if (colors.isDark) colors.surface2 else colors.surface,
                        contentColor = colors.fgMuted,
                        checkedContainerColor = colors.fg,
                        checkedContentColor = colors.canvas,
                    ),
                contentPadding = PaddingValues(horizontal = SEGMENT_PADDING, vertical = 8.dp),
            ) {
                Text(labels[index], style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

val CHIP_ROWS = 12.dp

@Composable
fun Chip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    server: ServerType? = null,
    icon: Int? = null,

    about: String? = null,
    onClick: () -> Unit,
) {
    val colors = WizarrTheme.colors
    val haptics = LocalHapticFeedback.current
    FilterChip(
        selected,
        {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        label = { Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier.height(36.dp).semantics { if (about != null) contentDescription = "$about, $text" },
        leadingIcon =
            when {
                server != null -> ({ ServerTile(server, size = 22.dp) })
                icon != null -> ({ Glyph(icon, size = 18.dp) })
                else -> null
            },
        shape = MaterialTheme.shapes.medium,
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = colors.surface,
                labelColor = colors.fgMuted,
                iconColor = colors.fgMuted,
                selectedContainerColor = colors.fg,
                selectedLabelColor = colors.canvas,
                selectedLeadingIconColor = colors.canvas,
            ),
        border = FilterChipDefaults.filterChipBorder(true, selected, borderColor = colors.line, selectedBorderColor = colors.fg),
    )
}
