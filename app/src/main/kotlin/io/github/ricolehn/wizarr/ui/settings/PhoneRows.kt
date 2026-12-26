package io.github.ricolehn.wizarr.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.SettingsStore
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.components.SwitchRow
import io.github.ricolehn.wizarr.ui.lock.AppLock
import io.github.ricolehn.wizarr.ui.lock.rememberIdentityCheck
import io.github.ricolehn.wizarr.ui.openSettings
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import io.github.ricolehn.wizarr.watch.Notices
import kotlinx.coroutines.launch

@Composable
internal fun NotificationRows() {
    val graph = LocalGraph.current
    val repository = LocalRepository.current
    val settings = LocalSettings.current
    val context = LocalContext.current
    val messages = LocalMessages.current
    val live by repository.live.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(graph.watch.notices.allowed) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = graph.watch.notices.allowed }
    var waiting by remember { mutableStateOf<(suspend SettingsStore.() -> Unit)?>(null) }
    val blocked = stringResource(R.string.notify_blocked)
    val open = stringResource(R.string.settings)

    fun refuse() = messages.show(blocked, icon = R.drawable.ic_notifications, action = open, onAction = { context.openNotificationSettings() })

    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = graph.watch.notices.allowed
            val change = waiting
            waiting = null
            if (granted && allowed) change?.let { scope.launch { graph.settings.it() } } else refuse()
        }

    fun set(on: Boolean, change: suspend SettingsStore.() -> Unit) {
        when {
            !on || allowed -> scope.launch { graph.settings.change() }
            Build.VERSION.SDK_INT >= 33 && !Notices.granted(context) -> {
                waiting = change
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            else -> refuse()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Rows(
            { index, count ->
                SwitchRow(
                    stringResource(R.string.notify_joined),
                    allowed && settings.notifyJoined,
                    { on -> set(on) { setNotifyJoined(on) } },
                    index,
                    count,
                    text = stringResource(R.string.notify_joined_text),
                    leading = { GlyphTile(R.drawable.ic_person_add) },
                )
            },
            { index, count ->
                SwitchRow(
                    stringResource(R.string.notify_expiring),
                    allowed && settings.notifyExpiring,
                    { on -> set(on) { setNotifyExpiring(on) } },
                    index,
                    count,
                    text = stringResource(R.string.notify_expiring_text),
                    leading = { GlyphTile(R.drawable.ic_calendar_clock) },
                )
            },
            { index, count ->
                val possible = live == WizarrRepository.Live.On
                SwitchRow(
                    stringResource(R.string.notify_servers),
                    allowed && possible && settings.notifyServers,
                    { on -> set(on) { setNotifyServers(on) } },
                    index,
                    count,
                    text = stringResource(if (possible) R.string.notify_servers_text else R.string.notify_servers_no_session),
                    enabled = possible,
                    leading = { GlyphTile(R.drawable.ic_cloud_off) },
                )
            },
        )
        Text(
            stringResource(if (repository.baseUrl == null) R.string.notify_demo else R.string.notify_how),
            Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = WizarrTheme.colors.fgSubtle,
        )
    }
}

@Composable
internal fun PrivacyRows() {
    val graph = LocalGraph.current
    val settings = LocalSettings.current
    val context = LocalContext.current
    val messages = LocalMessages.current
    val scope = rememberCoroutineScope()
    var wanted by remember { mutableStateOf(false) }
    val check = rememberIdentityCheck { passed ->
        if (passed) {
            graph.lock.open()
            scope.launch { graph.settings.setAppLock(wanted) }
        }
    }
    val missing = stringResource(R.string.lock_missing)
    val open = stringResource(R.string.settings)
    Rows({ index, count ->
        SwitchRow(
            stringResource(R.string.lock_setting),
            settings.appLock,
            { on ->
                wanted = on
                if (AppLock.available(context)) {
                    check()
                } else {
                    messages.show(missing, icon = R.drawable.ic_lock, action = open, onAction = { context.openSecuritySettings() })
                }
            },
            index,
            count,
            text = stringResource(R.string.lock_setting_text),
            leading = { GlyphTile(R.drawable.ic_fingerprint) },
        )
    })
}

private fun Context.openNotificationSettings() {
    openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
}

private fun Context.openSecuritySettings() {
    openSettings(Intent(Settings.ACTION_SECURITY_SETTINGS))
}
