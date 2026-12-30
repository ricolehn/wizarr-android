package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun SearchField(state: TextFieldState, label: String, modifier: Modifier = Modifier) {
    val colors = WizarrTheme.colors
    val focus = LocalFocusManager.current
    val hint = MaterialTheme.typography.bodyLarge
    TextField(
        state,
        modifier.fillMaxWidth(),
        placeholder = { Text(label, style = hint, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = shrinking(hint, 8f)) },
        leadingIcon = { Glyph(R.drawable.ic_search, size = 22.dp) },
        trailingIcon = {
            AnimatedVisibility(
                state.text.isNotEmpty(),
                enter = fadeIn(Motion.enter(160)) + scaleIn(Motion.pop(), 0.6f),
                exit = fadeOut(Motion.exit(90)) + scaleOut(Motion.exit(110), 0.6f),
            ) {
                GlyphButton(R.drawable.ic_close, stringResource(R.string.people_clear_search), { state.clearText() })
            }
        },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = CircleShape,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = colors.surface2,
                unfocusedContainerColor = colors.surface,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = colors.accentText,
                focusedLeadingIconColor = colors.fg,
                unfocusedLeadingIconColor = colors.fgMuted,
                focusedPlaceholderColor = colors.fgSubtle,
                unfocusedPlaceholderColor = colors.fgSubtle,
            ),
    )
}
