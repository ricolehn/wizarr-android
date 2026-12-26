package io.github.ricolehn.wizarr.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.BuildConfig
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.Links
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalReveal
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.isDark
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.asPackage
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.Choices
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.ConfirmDialog
import io.github.ricolehn.wizarr.ui.components.CountBadge
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.GreetingLogo
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.SwitchRow
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.openSettings
import io.github.ricolehn.wizarr.ui.servers.page
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import io.github.ricolehn.wizarr.ui.theme.supportsDynamicColor
import io.github.ricolehn.wizarr.widget.WizarrWidgetReceiver
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val scroll = rememberScrollState()
    val entrance = rememberEntrance()
    Page(stringResource(R.string.settings), rememberFold(scroll)) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 8.dp, bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            val width = Modifier.widthIn(max = 640.dp)
            ConnectionCard(width.rise(entrance, 0))
            Section(null, width.rise(entrance, 1)) { ServerRows() }
            Section(stringResource(R.string.settings_look), width.rise(entrance, 2)) { LookRows() }
            Section(stringResource(R.string.settings_notifications), width.rise(entrance, 3)) { NotificationRows() }
            Section(stringResource(R.string.settings_privacy), width.rise(entrance, 4)) { PrivacyRows() }
            Section(stringResource(R.string.settings_about), width.rise(entrance, 5)) { AboutRows() }
            SignOut(width.rise(entrance, 6))
        }
    }
}

@Composable
private fun Section(title: String?, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) SectionHeader(title)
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
    val connection = connection()
    val name by repository.displayName.collectAsStateWithLifecycle()
    val version by repository.version.observe()
    val live by repository.live.collectAsStateWithLifecycle()
    var signIn by rememberSaveable { mutableStateOf(false) }
    var greetings by remember { mutableIntStateOf(0) }
    val address = repository.baseUrl?.let(ServerAddress::display)
    val glow = WizarrTheme.colors.accent.copy(alpha = if (WizarrTheme.colors.isDark) 0.2f else 0.1f)
    CinemaCard(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.largeIncreased) {
        Column(
            Modifier.drawBehind {
                drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(44.dp.toPx(), 40.dp.toPx()), size.width * 0.7f))
            }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GreetingLogo(56.dp, greetings, Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(); greetings++ } })
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                }
            }
            HorizontalDivider(color = WizarrTheme.colors.line)
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val who =
                        when {
                            address == null -> stringResource(R.string.settings_demo_text)
                            live == WizarrRepository.Live.On && connection?.username != null ->
                                stringResource(R.string.settings_signed_in, connection.username)
                            live == WizarrRepository.Live.Ended -> stringResource(R.string.live_ended_text)
                            else -> stringResource(R.string.settings_key_only)
                        }
                    Text(who, style = MaterialTheme.typography.bodyMedium)

                    val known = version.value?.ifBlank { null }
                    val shown by animateFloatAsState(if (known == null) 0f else 1f, Motion.enter(), label = "version")
                    Text(
                        known?.let { stringResource(R.string.settings_wizarr_version, it) }.orEmpty(),
                        Modifier.graphicsLayer { alpha = shown },
                        style = MaterialTheme.typography.bodySmall,
                        color = WizarrTheme.colors.fgSubtle,
                    )
                }
                if (address != null && live != WizarrRepository.Live.On) {
                    WizarrButton(stringResource(R.string.sign_in), { signIn = true }, size = ButtonSize.Small)
                }
            }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

@Composable
private fun Next() = Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle)

@Composable
private fun Outside() = Glyph(R.drawable.ic_arrow_outward, size = 18.dp, tint = WizarrTheme.colors.fgSubtle)

@Composable
private fun ServerRows() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val servers by repository.servers.observe()
    val public = LocalSettings.current.publicAddress
    var asking by rememberSaveable { mutableStateOf(false) }
    val web = repository.page("")
    Rows(
        { index, count ->
            GroupRow(
                stringResource(R.string.servers),
                index,
                count,
                onClick = { navigator.open(Route.Servers) },
                leading = { GlyphTile(R.drawable.ic_dns) },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        servers.value?.let { CountBadge(it.size) }
                        Next()
                    }
                },
            )
        },
        { index, count ->
            GroupRow(
                stringResource(R.string.keys_title),
                index,
                count,
                text = stringResource(R.string.keys_text),
                onClick = { navigator.open(Route.ApiKeys) },
                leading = { GlyphTile(R.drawable.ic_key) },
                trailing = { Next() },
            )
        },
        { index, count ->
            GroupRow(
                stringResource(R.string.admins_title),
                index,
                count,
                text = stringResource(R.string.admins_text),
                onClick = { navigator.open(Route.Admins) },
                leading = { GlyphTile(R.drawable.ic_admin_panel_settings) },
                trailing = { Next() },
            )
        },
        { index, count ->
            GroupRow(
                stringResource(R.string.address_title),
                index,
                count,
                text = public?.removePrefix("https://")?.trimEnd('/') ?: stringResource(R.string.settings_address_same),
                onClick = { asking = true },
                leading = { GlyphTile(R.drawable.ic_link) },
                trailing = { Next() },
            )
        },
        if (web == null) {
            null
        } else {
            { index, count ->
                GroupRow(
                    stringResource(R.string.settings_open_web),
                    index,
                    count,
                    text = stringResource(R.string.settings_open_web_text),
                    onClick = { context.openLink(web) },
                    leading = { GlyphTile(R.drawable.ic_public) },
                    trailing = { Outside() },
                )
            }
        },
    )
    if (asking) AddressDialog { asking = false }
}

@Composable
private fun LookRows() {
    val graph = LocalGraph.current
    val settings = LocalSettings.current
    val reveal = LocalReveal.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val widgets = remember(context) { AppWidgetManager.getInstance(context) }
    val dark = settings.isDark()
    val darkSystem = settings.copy(theme = ThemeMode.System).isDark()
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var touch by remember { mutableStateOf<Offset?>(null) }

    fun change(visible: Boolean, block: suspend () -> Unit) {
        val area = place?.takeIf { it.isAttached }
        if (visible && reveal != null && area != null) {
            reveal.play(touch?.let(area::localToRoot) ?: area.boundsInRoot().center, block)
        } else {
            scope.launch { block() }
        }
        touch = null
    }
    Column(
        Modifier.onGloballyPositioned { place = it }.pointerInput(Unit) {
            awaitEachGesture { touch = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position }
        },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Choices(
            ThemeMode.entries,
            settings.theme,
            { mode ->
                val next = if (mode == ThemeMode.System) darkSystem else mode == ThemeMode.Dark
                change(next != dark) { graph.settings.setTheme(mode) }
            },
        ) {
            stringResource(
                when (it) {
                    ThemeMode.System -> R.string.theme_system
                    ThemeMode.Light -> R.string.theme_light
                    ThemeMode.Dark -> R.string.theme_dark
                }
            )
        }
        Rows(
            if (!supportsDynamicColor) {
                null
            } else {
                { index, count ->
                    SwitchRow(
                        stringResource(R.string.settings_dynamic),
                        settings.dynamicColor,
                        { on -> change(true) { graph.settings.setDynamicColor(on) } },
                        index,
                        count,
                        text = stringResource(R.string.settings_dynamic_text),
                        leading = { GlyphTile(R.drawable.ic_palette) },
                    )
                }
            },
            if (Build.VERSION.SDK_INT < 33) null else { index, count -> LanguageRow(index, count) },
            if (!widgets.isRequestPinAppWidgetSupported) {
                null
            } else {
                { index, count ->
                    GroupRow(
                        stringResource(R.string.settings_widget),
                        index,
                        count,
                        text = stringResource(R.string.settings_widget_text),

                        onClick = { widgets.requestPinAppWidget(ComponentName(context, WizarrWidgetReceiver::class.java), null, null) },
                        leading = { GlyphTile(R.drawable.ic_widgets) },
                        trailing = { Glyph(R.drawable.ic_add, size = 20.dp, tint = WizarrTheme.colors.fgSubtle) },
                    )
                }
            },
        )
    }
}

@Composable
private fun LanguageRow(index: Int, count: Int) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    GroupRow(
        stringResource(R.string.settings_language),
        index,
        count,
        text = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) },
        onClick = {
            if (Build.VERSION.SDK_INT >= 33) context.openSettings(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, context.asPackage))
        },
        leading = { GlyphTile(R.drawable.ic_language) },
        trailing = { Outside() },
    )
}

@Composable
private fun AboutRows() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    @Composable
    fun Link(title: Int, icon: Int, url: String, index: Int, count: Int, text: Int? = null) =
        GroupRow(
            stringResource(title),
            index,
            count,
            text = text?.let { stringResource(it) },
            onClick = { context.openLink(url) },
            leading = { GlyphTile(icon) },
            trailing = { Outside() },
        )
    Rows(
        { index, count -> Link(R.string.settings_policy, R.drawable.ic_shield, Links.PRIVACY, index, count) },
        { index, count ->
            Link(R.string.settings_delete_data, R.drawable.ic_delete_forever, Links.DATA_DELETION, index, count, R.string.settings_delete_data_text)
        },
        { index, count -> Link(R.string.settings_docs, R.drawable.ic_help, Links.WIZARR_DOCS, index, count) },
        { index, count -> Link(R.string.settings_source, R.drawable.ic_code, Links.SOURCE, index, count) },
        { index, count ->
            GroupRow(
                stringResource(R.string.licences_title),
                index,
                count,
                onClick = { navigator.open(Route.Licences) },
                leading = { GlyphTile(R.drawable.ic_gavel) },
                trailing = { Next() },
            )
        },
        { index, count ->
            GroupRow(
                stringResource(R.string.settings_version),
                index,
                count,
                leading = { GlyphTile(R.drawable.ic_info) },
                trailing = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted) },
            )
        },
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
