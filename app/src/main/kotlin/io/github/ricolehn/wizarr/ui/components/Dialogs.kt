package io.github.ricolehn.wizarr.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun FormDialog(
    title: String,
    confirm: String,
    ready: Boolean,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    phase: Phase = Phase.Idle,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { WizarrButton(confirm, onConfirm, size = ButtonSize.Small, enabled = ready, phase = phase) },
        dismissButton = { WizarrButton(stringResource(R.string.cancel), onClose, kind = ButtonKind.Faint, size = ButtonSize.Small) },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { content() },
        containerColor = WizarrTheme.colors.surface2,
        shape = MaterialTheme.shapes.extraLargeIncreased,
    )
}

@Composable
fun WizarrSheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onClose,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = WizarrTheme.colors.surface,
        content = content,
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    @DrawableRes icon: Int,
    onClose: () -> Unit,
    phase: Phase = Phase.Idle,
    onConfirm: () -> Unit,
) {
    val colors = WizarrTheme.colors
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { WizarrButton(confirm, onConfirm, kind = ButtonKind.Danger, size = ButtonSize.Small, phase = phase) },
        dismissButton = {
            WizarrButton(stringResource(R.string.cancel), onClose, kind = ButtonKind.Faint, size = ButtonSize.Small, enabled = phase == Phase.Idle)
        },
        icon = { Glyph(icon, size = 28.dp, tint = colors.danger) },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center) },
        text = { Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.fgMuted) },
        containerColor = colors.surface2,
        shape = MaterialTheme.shapes.extraLargeIncreased,
    )
}
