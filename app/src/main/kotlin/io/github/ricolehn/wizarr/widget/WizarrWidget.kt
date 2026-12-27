package io.github.ricolehn.wizarr.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.SquareIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.MainActivity
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.store.AppSettings
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.theme.CinemaDark
import io.github.ricolehn.wizarr.ui.theme.CinemaLight
import io.github.ricolehn.wizarr.ui.theme.supportsDynamicColor
import io.github.ricolehn.wizarr.ui.theme.toColorScheme
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first

class WizarrWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL, LARGE))
    override val previewSizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = AppGraph.of(context)
        val snapshots = graph.widgetStore.current()
        val initialSettings = graph.settings.settings.first()
        provideContent {
            val snapshot by snapshots.collectAsState()
            val settings by graph.settings.settings.collectAsState(initialSettings)
            WidgetTheme(settings) { Content(snapshot, Instant.now(), names = !settings.appLock) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val now = Instant.now()
        provideContent { WidgetTheme(AppSettings()) { Content(sample(now), now, names = true) } }
    }

    companion object {
        internal val SMALL = DpSize(110.dp, 100.dp)
        internal val WIDE = DpSize(230.dp, 100.dp)
        internal val TALL = DpSize(230.dp, 190.dp)
        internal val LARGE = DpSize(230.dp, 290.dp)

        internal fun sample(now: Instant) =
            WidgetSnapshot(
                name = "Northlight",
                at = now.epochSecond,
                people = 15,
                openInvites = 3,
                notes =
                    listOf(
                        WidgetSnapshot.Note(WidgetSnapshot.Kind.AccessEnding, "noah.b", now.plus(Duration.ofDays(3).plusHours(1)).epochSecond, Route.People),
                        WidgetSnapshot.Note(WidgetSnapshot.Kind.InviteEnding, "Paul", now.plus(Duration.ofDays(1).plusHours(1)).epochSecond, Route.Invites),
                    ),
            )
    }
}

class WizarrWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = WizarrWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        AppGraph.of(context).widgetStore.onWidgetsChanged(any = true)
    }

    override fun onDisabled(context: Context) {
        AppGraph.of(context).widgetStore.onWidgetsChanged(any = false)
        super.onDisabled(context)
    }
}

@Composable
internal fun WidgetTheme(settings: AppSettings, content: @Composable () -> Unit) {
    if (settings.dynamicColor && supportsDynamicColor) return GlanceTheme(content = content)
    val light = CinemaLight.toColorScheme()
    val dark = CinemaDark.toColorScheme()
    val colors: ColorProviders =
        when (settings.theme) {
            ThemeMode.System -> ColorProviders(light, dark)
            ThemeMode.Light -> ColorProviders(light, light)
            ThemeMode.Dark -> ColorProviders(dark, dark)
        }
    GlanceTheme(colors, content)
}

@Composable
internal fun Content(snapshot: WidgetSnapshot?, now: Instant, names: Boolean) {
    val size = LocalSize.current
    Box(
        GlanceModifier.fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.surface)
            .rounded()
            .clickable(open(Route.Home))
    ) {
        when {
            snapshot == null -> Welcome()
            size.width < WizarrWidget.WIDE.width -> Small(snapshot)
            else -> Wide(snapshot, now, rows = if (!names) 0 else if (size.height >= WizarrWidget.LARGE.height) 4 else if (size.height >= WizarrWidget.TALL.height) 2 else 0)
        }
    }
}

@Composable
private fun GlanceModifier.rounded(): GlanceModifier =
    if (Build.VERSION.SDK_INT >= 31) cornerRadius(android.R.dimen.system_app_widget_background_radius) else cornerRadius(24.dp)

@Composable
private fun Welcome() {
    Column(GlanceModifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Wizard(32)
        Spacer(GlanceModifier.height(8.dp))
        Line(LocalContext.current.getString(R.string.widget_connect), 14.sp, strong = true)
    }
}

@Composable
private fun Small(snapshot: WidgetSnapshot) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxSize().padding(14.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Wizard(26)
            Spacer(GlanceModifier.defaultWeight())
            NewInvite(40)
        }
        Spacer(GlanceModifier.defaultWeight())
        val waiting = snapshot.notes.size
        Line(waiting.toString(), 32.sp, strong = true, tint = if (waiting > 0) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface)
        Line(context.getString(if (waiting > 0) R.string.needs_you else R.string.needs_you_none), 13.sp, quiet = true)
    }
}

@Composable
private fun Wide(snapshot: WidgetSnapshot, now: Instant, rows: Int) {
    val context = LocalContext.current
    val format = Format(context.resources, ZoneId.systemDefault())
    Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Wizard(28)
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Line(snapshot.name ?: context.getString(R.string.app_name), 15.sp, strong = true)
                Line(context.getString(R.string.widget_as_of, format.time(snapshot.at.asInstant())), 11.sp, quiet = true)
            }
            NewInvite(40)
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            Figure(snapshot.people, R.string.tab_people, Route.People, GlanceModifier.defaultWeight())
            Figure(snapshot.openInvites, R.string.widget_invites, Route.Invites, GlanceModifier.defaultWeight())
            Figure(snapshot.notes.size, R.string.needs_you, Route.Home, GlanceModifier.defaultWeight(), hot = snapshot.notes.isNotEmpty())
        }
        val shown = snapshot.notes.take(rows)
        if (rows > 0) {
            Spacer(GlanceModifier.height(12.dp))
            Column(GlanceModifier.fillMaxWidth()) {
                if (shown.isEmpty()) Line(context.getString(R.string.needs_you_none_text), 13.sp, quiet = true)
                shown.forEach { NoteRow(it, now, format) }
            }
        }
        if (rows > shown.size) Spacer(GlanceModifier.defaultWeight())
    }
}

@Composable
private fun Figure(value: Int, label: Int, route: Route, modifier: GlanceModifier, hot: Boolean = false) {
    Column(modifier.clickable(open(route))) {
        Line(value.toString(), 26.sp, strong = true, tint = if (hot) GlanceTheme.colors.primary else GlanceTheme.colors.onSurface)
        Line(LocalContext.current.getString(label), 12.sp, quiet = true)
    }
}

@Composable
private fun NoteRow(note: WidgetSnapshot.Note, now: Instant, format: Format) {
    val context = LocalContext.current
    val at = note.at?.asInstant() ?: now
    val (icon, text) =
        when (note.kind) {
            WidgetSnapshot.Kind.ServerDown -> R.drawable.ic_cloud_off to context.getString(R.string.needs_server_text)
            WidgetSnapshot.Kind.AccessEnding -> R.drawable.ic_calendar_clock to context.getString(R.string.needs_access_text, format.until(at, now))
            WidgetSnapshot.Kind.InviteEnding -> R.drawable.ic_confirmation_number to context.getString(R.string.needs_invite_ending_text, format.until(at, now))
            WidgetSnapshot.Kind.InviteUnused -> R.drawable.ic_confirmation_number to context.getString(R.string.needs_invite_unused_text, format.ago(at, now, inside = true))
        }
    Column {
        Row(
            GlanceModifier.fillMaxWidth().background(GlanceTheme.colors.surfaceVariant).cornerRadius(12.dp).padding(horizontal = 12.dp, vertical = 7.dp).clickable(open(note.route)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(ImageProvider(icon), null, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurfaceVariant))
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Line(note.name ?: context.getString(R.string.app_name), 13.sp, strong = true)
                Line(text, 11.sp, quiet = true)
            }
        }
        Spacer(GlanceModifier.height(4.dp))
    }
}

@Composable
private fun NewInvite(size: Int) {
    SquareIconButton(
        ImageProvider(R.drawable.ic_add),
        LocalContext.current.getString(R.string.new_invite),
        open(Route.NewInvite()),
        GlanceModifier.size(size.dp),
        backgroundColor = GlanceTheme.colors.primary,
        contentColor = GlanceTheme.colors.onPrimary,
    )
}

@Composable
private fun Wizard(size: Int) {
    val name = LocalContext.current.getString(R.string.app_name)
    Image(ImageProvider(R.drawable.widget_wizard), null, GlanceModifier.size(size.dp).semantics { contentDescription = name })
}

@Composable
private fun Line(text: String, size: TextUnit, strong: Boolean = false, quiet: Boolean = false, tint: ColorProvider? = null) {
    val color = tint ?: if (quiet) GlanceTheme.colors.onSurfaceVariant else GlanceTheme.colors.onSurface
    Text(text, style = TextStyle(color, size, if (strong) FontWeight.Bold else FontWeight.Normal), maxLines = 1)
}

@Composable
private fun open(route: Route) = actionStartActivity(MainActivity.intent(LocalContext.current, route))
