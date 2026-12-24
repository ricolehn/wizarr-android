package io.github.ricolehn.wizarr.ui.lock

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.biometric.AuthenticationRequest.Biometric
import androidx.biometric.AuthenticationRequest.Companion.biometricRequest
import androidx.biometric.AuthenticationResultCallback
import androidx.biometric.compose.rememberAuthenticationLauncher
import androidx.biometric.AuthenticationResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.landing
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.GreetingLogo
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun LockGate(on: Boolean, lock: AppLock, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val closed = on && lock.closed
    val held = rememberSaveableStateHolder()
    HiddenInRecents(on)
    Box(Modifier.fillMaxSize()) {
        if (!closed) held.SaveableStateProvider("app") { content() }
        AnimatedVisibility(
            closed,
            enter = EnterTransition.None,
            exit = fadeOut(Motion.exit(260)) + scaleOut(Motion.exit(260), targetScale = 1.08f),
            label = "lock",
        ) {
            LockScreen(lock::open)
        }
    }

    LaunchedEffect(closed) { if (closed && !AppLock.available(context)) lock.open() }
}

@Composable
private fun LockScreen(onOpen: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val ask = rememberIdentityCheck { if (it) onOpen() }
    LaunchedEffect(lifecycle) { lifecycle.withResumed { ask() } }
    val glow = WizarrTheme.colors.accent.copy(alpha = 0.16f)
    Box(
        Modifier.fillMaxSize().background(WizarrTheme.colors.canvas).drawBehind {
            drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width / 2, size.height * 0.4f), size.minDimension * 0.8f))
        },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            GreetingLogo(96.dp, 0, Modifier.landing())
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.lock_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(28.dp))
            WizarrButton(stringResource(R.string.unlock), ask, size = ButtonSize.Large, icon = R.drawable.ic_fingerprint)
        }
    }
}

@Composable
fun rememberIdentityCheck(onResult: (Boolean) -> Unit): () -> Unit {
    val latest = rememberUpdatedState(onResult)
    val callback = remember {
        object : AuthenticationResultCallback {
            override fun onAuthResult(result: AuthenticationResult) = latest.value(result.isSuccess())
        }
    }
    val launcher = rememberAuthenticationLauncher(callback)
    val title = stringResource(R.string.lock_prompt)
    return remember(launcher, title) {
        {
            launcher.launch(
                biometricRequest(title, Biometric.Fallback.DeviceCredential) {
                    setMinStrength(Biometric.Strength.Class2)
                    setIsConfirmationRequired(false)
                }
            )
        }
    }
}

@Composable
private fun HiddenInRecents(on: Boolean) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity, on) {
        if (on) activity.hideInRecents(true)
        onDispose { if (on) activity.hideInRecents(false) }
    }
}

private fun Activity.hideInRecents(hide: Boolean) {
    when {
        Build.VERSION.SDK_INT >= 33 -> setRecentsScreenshotEnabled(!hide)
        hide -> window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else -> window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
