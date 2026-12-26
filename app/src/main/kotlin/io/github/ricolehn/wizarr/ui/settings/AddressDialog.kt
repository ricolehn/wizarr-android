package io.github.ricolehn.wizarr.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.components.FormDialog
import io.github.ricolehn.wizarr.ui.components.WizarrField
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

@Composable
fun AddressDialog(onClose: () -> Unit) {
    val graph = LocalGraph.current
    val scope = rememberCoroutineScope()
    val field = rememberTextFieldState(LocalSettings.current.publicAddress.orEmpty())
    val text = field.text.toString().trim()
    val address = if (text.isEmpty()) null else ServerAddress.candidates(text).firstOrNull()
    val valid = text.isEmpty() || address != null
    fun save() {
        if (!valid) return
        scope.launch {
            graph.settings.setPublicAddress(address?.toString())
            onClose()
        }
    }
    FormDialog(stringResource(R.string.address_title), stringResource(R.string.save), valid, onClose, ::save) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.address_text), style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
            WizarrField(
                field,
                stringResource(R.string.address_field),
                placeholder = "https://wizarr.example.com",
                error = if (valid) null else stringResource(R.string.address_invalid),
                icon = R.drawable.ic_public,
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                onDone = { save() },
            )
        }
    }
}
