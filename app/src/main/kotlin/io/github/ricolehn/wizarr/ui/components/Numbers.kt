package io.github.ricolehn.wizarr.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.delay

@Composable
fun Stepper(
    value: Int,
    range: IntRange,
    label: String,
    less: String,
    more: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var typing by remember { mutableStateOf(false) }
    val format = format
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        StepButton(R.drawable.ic_remove, less, value > range.first) { onChange((value - 1).coerceIn(range)) }
        Box(
            Modifier.clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = stringResource(R.string.number_type)) { typing = true }
                .heightIn(min = 48.dp)
                .widthIn(min = 72.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            RollingNumber(value, style = MaterialTheme.typography.headlineSmall, color = WizarrTheme.colors.fg) { format.number(it) }
        }
        StepButton(R.drawable.ic_add, more, value < range.last) { onChange((value + 1).coerceIn(range)) }
    }
    if (typing) {
        NumberDialog(label, value, range, onClose = { typing = false }) {
            typing = false
            onChange(it)
        }
    }
}

@Composable
private fun StepButton(icon: Int, label: String, enabled: Boolean, onStep: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    var counted by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, enabled) {
        if (!pressed || !enabled) return@LaunchedEffect
        counted = false
        delay(420)
        var pause = 130L
        while (true) {
            counted = true
            step()
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            delay(pause)
            pause = (pause * 0.92f).toLong().coerceAtLeast(28)
        }
    }
    IconButton(

        onClick = {
            if (!counted) {
                step()
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            counted = false
        },
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(48.dp),
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(WizarrTheme.colors.surface3, WizarrTheme.colors.fg),
        interactionSource = interaction,
    ) {
        Glyph(icon, label, size = 22.dp)
    }
}

@Composable
fun NumberDialog(title: String, value: Int?, range: IntRange, onClose: () -> Unit, onSet: (Int) -> Unit) {
    val text = value?.toString().orEmpty()
    val field = rememberTextFieldState(text, TextRange(0, text.length))
    val number = field.text.toString().toIntOrNull()
    val valid = number != null && number in range
    val focus = remember { FocusRequester() }
    val format = format
    LaunchedEffect(Unit) { focus.requestFocus() }
    FormDialog(title, stringResource(R.string.done), valid, onClose, { number?.takeIf { valid }?.let(onSet) }) {
        WizarrField(
            field,
            stringResource(R.string.number_range, format.number(range.first), format.number(range.last)),
            Modifier.focusRequester(focus),
            error = if (number != null && !valid) stringResource(R.string.number_range, format.number(range.first), format.number(range.last)) else null,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            transformation = InputTransformation.maxLengthReject(range.last.toString().length).then { if (!asCharSequence().all(Char::isDigit)) revertAllChanges() },
            onDone = { if (valid) onSet(number) },
        )
    }
}
