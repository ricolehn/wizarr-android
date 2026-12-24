package io.github.ricolehn.wizarr.ui

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.ApiFailure.Offline.Kind
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

data class Explanation(val title: String, val text: String, val icon: Int)

fun ApiFailure.explain(resources: Resources, server: String? = null): Explanation {
    val name = server ?: resources.getString(R.string.your_server)

    fun words(text: Int) = resources.getString(text, name).let { if (server == null) it.replaceFirstChar(Char::titlecase) else it }
    fun of(title: Int, text: Int, icon: Int) = Explanation(resources.getString(title), words(text), icon)
    return when (this) {
        is ApiFailure.Offline ->
            when (kind) {
                Kind.UnknownHost -> of(R.string.failure_offline, R.string.failure_unknown_host_text, R.drawable.ic_wifi_off)
                Kind.Timeout -> of(R.string.failure_timeout, R.string.failure_timeout_text, R.drawable.ic_cloud_off)
                Kind.Certificate -> of(R.string.failure_certificate, R.string.failure_certificate_text, R.drawable.ic_lock_open)
                Kind.Unreachable, Kind.Interrupted ->
                    of(R.string.failure_offline, R.string.failure_offline_text, R.drawable.ic_cloud_off)
            }
        is ApiFailure.LocalNetworkBlocked -> of(R.string.failure_local, R.string.failure_local_text, R.drawable.ic_router)
        is ApiFailure.Unauthorized -> of(R.string.failure_key, R.string.failure_key_text, R.drawable.ic_key)
        is ApiFailure.SessionEnded -> of(R.string.failure_session, R.string.failure_session_text, R.drawable.ic_lock)
        is ApiFailure.NotFound -> of(R.string.failure_not_found, R.string.failure_not_found_text, R.drawable.ic_search)
        is ApiFailure.RateLimited -> of(R.string.failure_busy, R.string.failure_busy_text, R.drawable.ic_hourglass_empty)
        is ApiFailure.Refused ->
            Explanation(
                resources.getString(R.string.failure_refused),
                reason?.takeIf { it.isNotBlank() } ?: resources.getString(R.string.failure_refused_text),
                R.drawable.ic_block,
            )
        is ApiFailure.Unexpected -> of(R.string.failure_unexpected, R.string.failure_unexpected_text, R.drawable.ic_error)
    }
}

@Composable
fun FailureNotice(failure: ApiFailure, onRetry: () -> Unit, modifier: Modifier = Modifier, server: String? = null) {
    val words = failure.explain(LocalResources.current, server)
    Notice(
        title = words.title,
        text = words.text,
        modifier = modifier,
        art = { Glyph(words.icon, modifier = Modifier.size(48.dp), size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (failure is ApiFailure.LocalNetworkBlocked) NetworkPermissionButton(onRetry, size = ButtonSize.Medium)
                else WizarrButton(stringResource(R.string.retry), onRetry, kind = ButtonKind.Secondary, icon = R.drawable.ic_refresh)
            }
        },
    )
}
