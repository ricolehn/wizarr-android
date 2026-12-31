package io.github.ricolehn.wizarr.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.store.ThemeMode
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalReveal
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.isDark
import io.github.ricolehn.wizarr.ui.asPackage
import io.github.ricolehn.wizarr.ui.components.Choices
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.components.SwitchRow
import io.github.ricolehn.wizarr.ui.openSettings
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import io.github.ricolehn.wizarr.ui.theme.supportsDynamicColor
import io.github.ricolehn.wizarr.widget.WizarrWidgetReceiver
import kotlinx.coroutines.launch

@Composable
fun LookScreen() {
    TopicPage(stringResource(R.string.settings_look), { ColourRows(it) }, { PhoneRows(it) })
}

@Composable
internal fun lookSummary(): String =
    listOfNotNull(
            stringResource(R.string.settings_theme),
            if (Build.VERSION.SDK_INT < 33) null else stringResource(R.string.settings_language),
            if (rememberWidgets() == null) null else stringResource(R.string.settings_widget),
        )
        .joinToString(" · ")

@Composable
private fun rememberWidgets(): AppWidgetManager? {
    val context = LocalContext.current
    return remember(context) { AppWidgetManager.getInstance(context).takeIf { it.isRequestPinAppWidgetSupported } }
}

@Composable
private fun ColourRows(modifier: Modifier) {
    val graph = LocalGraph.current
    val settings = LocalSettings.current
    val reveal = LocalReveal.current
    val scope = rememberCoroutineScope()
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
        modifier.onGloballyPositioned { place = it }.pointerInput(Unit) {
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
            about = stringResource(R.string.settings_theme),
        ) {
            stringResource(
                when (it) {
                    ThemeMode.System -> R.string.theme_system
                    ThemeMode.Light -> R.string.theme_light
                    ThemeMode.Dark -> R.string.theme_dark
                }
            )
        }
        if (supportsDynamicColor) {
            Rows({ index, count ->
                SwitchRow(
                    stringResource(R.string.settings_dynamic),
                    settings.dynamicColor,
                    { on -> change(true) { graph.settings.setDynamicColor(on) } },
                    index,
                    count,
                    text = stringResource(R.string.settings_dynamic_text),
                    leading = { GlyphTile(R.drawable.ic_image) },
                )
            })
        }
    }
}

@Composable
private fun PhoneRows(modifier: Modifier) {
    val context = LocalContext.current
    val widgets = rememberWidgets()
    Rows(
        if (Build.VERSION.SDK_INT < 33) null else { index, count -> LanguageRow(index, count) },
        if (widgets == null) {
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
        modifier = modifier,
    )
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
