package io.github.ricolehn.wizarr.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.BuildConfig
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.app.BackArrow
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.besideList
import io.github.ricolehn.wizarr.ui.app.isDark
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.ConfirmDialog
import io.github.ricolehn.wizarr.ui.components.CountBadge
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.GreetingLogo
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.components.SwitchRow
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.lock.AppLock
import io.github.ricolehn.wizarr.ui.lock.rememberIdentityCheck
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.openSettings
import io.github.ricolehn.wizarr.ui.servers.page
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val scroll = rememberScrollState()
    val entrance = rememberEntrance()
    Page(stringResource(R.string.settings), rememberFold(scroll), navigation = { BackArrow() }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 8.dp, bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            val width = Modifier.widthIn(max = 640.dp)
            ConnectionCard(width.rise(entrance, 0))
            Section(stringResource(R.string.settings_wizarr), width.rise(entrance, 1)) { WizarrRows() }
            Section(stringResource(R.string.settings_app), width.rise(entrance, 2)) { AppRows() }
            SignOut(width.rise(entrance, 3))
        }
    }
}

@Composable
private fun Section(title: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            Modifier.padding(horizontal = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = WizarrTheme.colors.fgMuted,
        )
        content()
    }
}

@Composable
internal fun connection(): Connection.Server? {
    val state by LocalGraph.current.connections.state.collectAsStateWithLifecycle()
    return (state as? ConnectionManager.State.Ready)?.connection as? Connection.Server
}

@Composable
private fun ConnectionCard(modifier: Modifier) {
    val repository = LocalRepository.current
    val context = LocalContext.current
    val connection = connection()
    val name by repository.displayName.collectAsStateWithLifecycle()
    val live by repository.live.collectAsStateWithLifecycle()
    var signIn by rememberSaveable { mutableStateOf(false) }
    var greetings by remember { mutableIntStateOf(0) }
    val address = repository.baseUrl?.let(ServerAddress::display)
    val web = repository.page("")
    val who =
        when {
            address == null -> stringResource(R.string.settings_demo_text)
            live == WizarrRepository.Live.On && connection?.username != null -> stringResource(R.string.settings_signed_in, connection.username)
            live == WizarrRepository.Live.Ended -> stringResource(R.string.live_ended_text)
            else -> stringResource(R.string.settings_key_only)
        }
    val settled = address == null || live == WizarrRepository.Live.On
    val glow = WizarrTheme.colors.accent.copy(alpha = if (WizarrTheme.colors.isDark) 0.2f else 0.1f)
    CinemaCard(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.largeIncreased) {
        Column(
            Modifier.drawBehind {
                drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(44.dp.toPx(), 40.dp.toPx()), size.width * 0.7f))
            }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GreetingLogo(56.dp, greetings, Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); greetings++ } })
                Column(
                    Modifier.weight(1f).padding(start = 16.dp, end = if (web == null) 12.dp else 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        name ?: address ?: stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val about = if (address == null) stringResource(R.string.home_demo) else address.takeIf { name != null }
                    if (about != null) {
                        Text(
                            about,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WizarrTheme.colors.fgMuted,
                            maxLines = if (address == null || largeText) 4 else 1,
                            overflow = if (address == null) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis,
                        )
                    }
                    if (settled) Text(who, style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
                }
                if (web != null) {
                    GlyphButton(
                        R.drawable.ic_open_in_new,
                        stringResource(R.string.settings_open_web),
                        { context.openLink(web) },
                        tint = WizarrTheme.colors.fgMuted,
                    )
                }
            }
            if (!settled) {
                HorizontalDivider(color = WizarrTheme.colors.line)
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(who, Modifier.weight(1f).padding(vertical = 4.dp), style = MaterialTheme.typography.bodyMedium)
                    WizarrButton(stringResource(R.string.sign_in), { signIn = true }, size = ButtonSize.Small)
                }
            }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

@Composable
internal fun Next() = Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle)

@Composable
internal fun Outside() = Glyph(R.drawable.ic_arrow_outward, size = 18.dp, tint = WizarrTheme.colors.fgSubtle)

@Composable
private fun TopicRow(
    route: Route,
    @StringRes title: Int,
    @DrawableRes icon: Int,
    index: Int,
    count: Int,
    text: String? = null,
    badge: Int? = null,
) {
    val navigator = LocalNavigator.current
    GroupRow(
        stringResource(title),
        index,
        count,
        text = text,
        selected = besideList && route in navigator.stack(LocalTab.current),
        onClick = { navigator.openBeside(Route.Settings, route) },
        leading = { GlyphTile(icon) },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (badge != null) CountBadge(badge)
                Next()
            }
        },
    )
}

@Composable
private fun WizarrRows() {
    val servers by LocalRepository.current.servers.observe()
    val public = LocalSettings.current.publicAddress
    var asking by rememberSaveable { mutableStateOf(false) }
    Rows(
        { index, count -> TopicRow(Route.Servers, R.string.servers, R.drawable.ic_dns, index, count, badge = servers.value?.size) },
        { index, count -> TopicRow(Route.ApiKeys, R.string.keys_title, R.drawable.ic_key, index, count, stringResource(R.string.keys_text)) },
        { index, count ->
            TopicRow(Route.Admins, R.string.admins_title, R.drawable.ic_admin_panel_settings, index, count, stringResource(R.string.admins_text))
        },
        { index, count ->
            GroupRow(
                stringResource(R.string.address_title),
                index,
                count,
                text = public?.removePrefix("https://")?.trimEnd('/') ?: stringResource(R.string.settings_address_same),
                onClick = { asking = true },
                leading = { GlyphTile(R.drawable.ic_link) },
                trailing = { Glyph(R.drawable.ic_edit, size = 18.dp, tint = WizarrTheme.colors.fgSubtle) },
            )
        },
    )
    if (asking) AddressDialog { asking = false }
}

@Composable
private fun AppRows() {
    Rows(
        { index, count -> TopicRow(Route.Look, R.string.settings_look, R.drawable.ic_palette, index, count, lookSummary()) },
        { index, count -> TopicRow(Route.Notifications, R.string.settings_notifications, R.drawable.ic_notifications, index, count, noticesSummary()) },
        { index, count -> LockRow(index, count) },
        { index, count ->
            TopicRow(Route.About, R.string.settings_about, R.drawable.ic_info, index, count, stringResource(R.string.settings_app_version, BuildConfig.VERSION_NAME))
        },
    )
}

@Composable
private fun LockRow(index: Int, count: Int) {
    val graph = LocalGraph.current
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
    SwitchRow(
        stringResource(R.string.lock_setting),
        LocalSettings.current.appLock,
        { on ->
            wanted = on
            if (AppLock.available(context)) {
                check()
            } else {
                messages.show(missing, icon = R.drawable.ic_lock, action = open, onAction = { context.openSettings(Intent(Settings.ACTION_SECURITY_SETTINGS)) })
            }
        },
        index,
        count,
        text = stringResource(R.string.lock_setting_text),
        leading = { GlyphTile(R.drawable.ic_fingerprint) },
    )
}

private enum class Leaving { Asking, Working, KeyStays }

@Composable
private fun SignOut(modifier: Modifier) {
    val graph = LocalGraph.current
    val connection = connection()
    val demo = LocalRepository.current.baseUrl == null
    var step by remember { mutableStateOf<Leaving?>(null) }

    fun leave() = graph.scope.launch { graph.connections.signOut() }
    fun revokeAndLeave() {
        step = Leaving.Working
        graph.scope.launch { if (graph.connections.revokeKey()) graph.connections.signOut() else step = Leaving.KeyStays }
    }
    Box(modifier.fillMaxWidth().background(Color.Transparent)) {
        WizarrButton(
            stringResource(if (demo) R.string.settings_leave_demo else R.string.sign_out),
            { if (demo) leave() else step = Leaving.Asking },
            Modifier.fillMaxWidth(),
            kind = ButtonKind.Danger,
            icon = R.drawable.ic_logout,
        )
    }
    when (step) {
        null -> {}
        Leaving.Asking,
        Leaving.Working ->
            ConfirmDialog(
                stringResource(R.string.sign_out_title),
                stringResource(if (connection?.ownsKey == false) R.string.sign_out_text_key else R.string.sign_out_text),
                stringResource(R.string.sign_out),
                R.drawable.ic_logout,
                { if (step != Leaving.Working) step = null },
                phase = if (step == Leaving.Working) Phase.Working else Phase.Idle,
                onConfirm = ::revokeAndLeave,
            )
        Leaving.KeyStays ->
            ConfirmDialog(
                stringResource(R.string.sign_out_key_stays),
                stringResource(R.string.sign_out_key_stays_text, connection?.keyName.orEmpty()),
                stringResource(R.string.sign_out_anyway),
                R.drawable.ic_key,
                { step = null },
                onConfirm = { leave() },
            )
    }
}
