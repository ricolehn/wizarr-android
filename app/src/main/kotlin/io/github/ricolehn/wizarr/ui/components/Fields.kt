package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
private fun fieldColors(): TextFieldColors {
    val colors = WizarrTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.field,
        unfocusedContainerColor = colors.field,
        disabledContainerColor = colors.field,
        errorContainerColor = colors.field,
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.fieldLine.copy(alpha = 0.6f),
        focusedLabelColor = colors.accentText,
        unfocusedLabelColor = colors.fgMuted,
        cursorColor = colors.accentText,
        focusedLeadingIconColor = colors.fgMuted,
        unfocusedLeadingIconColor = colors.fgSubtle,
        focusedPlaceholderColor = colors.fgSubtle,
        unfocusedPlaceholderColor = colors.fgSubtle,
        focusedSupportingTextColor = colors.fgMuted,
        unfocusedSupportingTextColor = colors.fgMuted,
    )
}

@Composable
fun WizarrField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    help: String? = null,
    error: String? = null,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    lines: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    transformation: InputTransformation? = null,
    onDone: KeyboardActionHandler? = null,
) {
    val note = error ?: help
    OutlinedTextField(
        state,
        modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        leadingIcon = icon?.let { { Glyph(it, size = 22.dp) } },
        supportingText = note?.let { { Text(it) } },
        isError = error != null,
        keyboardOptions = keyboard,
        onKeyboardAction = onDone,
        lineLimits = lines,
        inputTransformation = transformation,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
    )
}

@Composable
fun PasswordField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    help: String? = null,
    error: String? = null,
    @DrawableRes icon: Int = R.drawable.ic_lock,
    enabled: Boolean = true,
    onDone: KeyboardActionHandler? = null,
) {
    var visible by remember { mutableStateOf(false) }
    val note = error ?: help
    OutlinedSecureTextField(
        state,
        modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = { Glyph(icon, size = 22.dp) },
        trailingIcon = {
            GlyphButton(
                if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                stringResource(if (visible) R.string.hide_password else R.string.show_password),
                { visible = !visible },
            )
        },
        supportingText = note?.let { { Text(it) } },
        isError = error != null,
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Go, autoCorrectEnabled = false),
        onKeyboardAction = onDone,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
    )
}

@Composable
fun Modifier.shakes(refusals: Int): Modifier {
    val offset = remember { Animatable(0f) }
    var seen by remember { mutableIntStateOf(refusals) }
    LaunchedEffect(refusals) {
        if (refusals == seen) return@LaunchedEffect
        seen = refusals
        offset.animateTo(
            0f,
            keyframes {
                durationMillis = 380
                0f at 0
                -1f at 60
                0.8f at 130
                -0.55f at 200
                0.3f at 270
                -0.12f at 330
            },
        )
    }
    return graphicsLayer { translationX = offset.value * 10.dp.toPx() }
}
