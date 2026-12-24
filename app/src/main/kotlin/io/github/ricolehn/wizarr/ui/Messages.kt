package io.github.ricolehn.wizarr.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.theme.CinemaDark
import io.github.ricolehn.wizarr.ui.theme.CinemaLight
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Mood { Good, Hint, Bad }

@Stable
class Messages(private val scope: CoroutineScope, private val explain: (ApiFailure) -> Explanation) {
    internal class Visuals(
        override val message: String,
        override val actionLabel: String?,
        override val duration: SnackbarDuration,
        val icon: Int?,
        val mood: Mood,
    ) : SnackbarVisuals {
        override val withDismissAction = false
    }

    val host = SnackbarHostState()

    var height by mutableIntStateOf(0)
        internal set

    fun show(
        text: String,
        icon: Int? = null,
        action: String? = null,
        mood: Mood = Mood.Hint,
        onGone: () -> Unit = {},
        onAction: () -> Unit = {},
    ) {
        dismiss()
        scope.launch(Dispatchers.Main.immediate) {
            val duration = if (action != null || mood == Mood.Bad) SnackbarDuration.Long else SnackbarDuration.Short
            var used = false
            try {
                used = host.showSnackbar(Visuals(text, action, duration, icon, mood)) == SnackbarResult.ActionPerformed
            } finally {
                if (used) onAction() else onGone()
            }
        }
    }

    fun dismiss() {
        host.currentSnackbarData?.dismiss()
    }

    fun failure(failure: ApiFailure) {
        val words = explain(failure)
        show("${words.title}. ${words.text}", icon = words.icon, mood = Mood.Bad)
    }
}

val LocalMessages = staticCompositionLocalOf<Messages> { error("No messages") }

@Composable
fun rememberMessages(scope: CoroutineScope, server: String?): Messages {
    val resources = LocalResources.current
    return remember(scope, resources) { Messages(scope) { it.explain(resources, server) } }
}

@Composable
fun MessageHost(messages: Messages, modifier: Modifier = Modifier) {
    SnackbarHost(messages.host, modifier) { data ->
        DisposableEffect(data) { onDispose { messages.height = 0 } }
        val visuals = data.visuals as? Messages.Visuals

        val inverse = if (WizarrTheme.colors.isDark) CinemaLight else CinemaDark
        Surface(
            Modifier.onSizeChanged { messages.height = it.height }
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 560.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 6.dp,
        ) {
            Row(
                Modifier.heightIn(min = 52.dp).padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                visuals?.icon?.let {
                    val tint =
                        when (visuals.mood) {
                            Mood.Good -> inverse.success
                            Mood.Hint -> inverse.fgMuted
                            Mood.Bad -> inverse.danger
                        }
                    Glyph(it, size = 20.dp, tint = tint)
                }
                Text(data.visuals.message, Modifier.weight(1f, fill = false).padding(vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
                val label = data.visuals.actionLabel
                if (label != null) {
                    TextButton(
                        onClick = data::performAction,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Stable
class Work(private val scope: CoroutineScope, private val messages: Messages) {
    var phase by mutableStateOf(Phase.Idle)
        private set

    private var turn = 0
    private var doneAt = 0L

    fun start(onDone: () -> Unit = {}, onFailure: (ApiFailure) -> Unit = messages::failure, block: suspend () -> Unit): Boolean {
        if (phase == Phase.Working || phase == Phase.Done && SystemClock.uptimeMillis() - doneAt < AGAIN_MILLIS) return false
        phase = Phase.Working
        val mine = ++turn
        scope.launch(Dispatchers.Main.immediate) {
            try {
                block()
                phase = Phase.Done
                doneAt = SystemClock.uptimeMillis()
                onDone()
                delay(DONE_MILLIS)
            } catch (failure: ApiFailure) {
                onFailure(failure)
            } finally {
                if (turn == mine) phase = Phase.Idle
            }
        }
        return true
    }

    private companion object {

        const val DONE_MILLIS = 1_300L
        const val AGAIN_MILLIS = 450L
    }
}

@Composable
fun rememberWork(scope: CoroutineScope): Work {
    val messages = LocalMessages.current
    return remember(scope, messages) { Work(scope, messages) }
}

fun Messages.good(text: String) = show(text, icon = R.drawable.ic_check_circle, mood = Mood.Good)
