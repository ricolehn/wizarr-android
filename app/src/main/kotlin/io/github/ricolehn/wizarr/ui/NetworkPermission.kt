package io.github.ricolehn.wizarr.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.LocalNetwork
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.WizarrButton

enum class NetworkAnswer { Open, No, Final }

@Composable
fun NetworkPermissionButton(
    answer: NetworkAnswer,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Small,
    onAnswer: (NetworkAnswer?) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val answered by rememberUpdatedState(onAnswer)
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val again = activity?.shouldShowRequestPermissionRationale(LocalNetwork.PERMISSION) == true
            answered(if (granted) null else if (again) NetworkAnswer.No else NetworkAnswer.Final)
        }
    LifecycleResumeEffect(context) {
        if (LocalNetwork.granted(context)) answered(null)
        onPauseOrDispose {}
    }
    val final = answer == NetworkAnswer.Final
    WizarrButton(
        stringResource(if (final) R.string.local_settings else R.string.local_allow),
        {
            if (final) context.openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, context.asPackage))
            else ask.launch(LocalNetwork.PERMISSION)
        },
        modifier,
        kind = ButtonKind.Secondary,
        size = size,
    )
}

@Composable
fun NetworkPermissionButton(onAllowed: () -> Unit, modifier: Modifier = Modifier, size: ButtonSize = ButtonSize.Small) {
    var answer by rememberSaveable { mutableStateOf(NetworkAnswer.Open) }
    NetworkPermissionButton(answer, modifier, size) { if (it == null) onAllowed() else answer = it }
}
