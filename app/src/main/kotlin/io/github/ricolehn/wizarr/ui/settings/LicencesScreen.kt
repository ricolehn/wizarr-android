package io.github.ricolehn.wizarr.ui.settings

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrSheet
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

private enum class Licence(val label: String, @RawRes val text: Int) {
    Apache("Apache License 2.0", R.raw.apache_2_0),
    Mit("MIT License", R.raw.mit),
    Ofl("SIL Open Font License 1.1", R.raw.ofl_1_1),
    Cc0("CC0 1.0 Universal", R.raw.cc0_1_0),
}

private enum class Work(val title: String, val holder: String, val licence: Licence, val link: String) {
    Wizarr("Wizarr", "Copyright (c) 2025 Wizarr", Licence.Mit, "https://github.com/wizarrrr/wizarr"),
    Inter("Inter", "Copyright (c) 2016-2018 The Inter Project Authors", Licence.Ofl, "https://github.com/rsms/inter"),
    Symbols("Material Symbols", "Google", Licence.Apache, "https://github.com/google/material-design-icons"),
    SimpleIcons("Simple Icons", "Simple Icons Collaborators", Licence.Cc0, "https://github.com/simple-icons/simple-icons"),
    AndroidX("Android Jetpack with Compose", "The Android Open Source Project", Licence.Apache, "https://github.com/androidx/androidx"),
    Kotlin("Kotlin, coroutines and serialization", "JetBrains s.r.o. and contributors", Licence.Apache, "https://github.com/JetBrains/kotlin"),
    OkHttp("OkHttp and Okio", "Square, Inc.", Licence.Apache, "https://github.com/square/okhttp"),
    Coil("Coil", "Coil Contributors", Licence.Apache, "https://github.com/coil-kt/coil"),
    Jsoup("jsoup", "Copyright (c) 2009-2026 Jonathan Hedley", Licence.Mit, "https://github.com/jhy/jsoup"),
    ZXing("ZXing", "ZXing authors", Licence.Apache, "https://github.com/zxing/zxing"),
}

@Composable
fun LicencesScreen() {
    var shown by rememberSaveable { mutableStateOf<Work?>(null) }
    val scroll = rememberScrollState()
    Page(stringResource(R.string.licences_title), rememberFold(scroll)) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 4.dp, bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            val width = Modifier.widthIn(max = 640.dp)
            Text(
                stringResource(R.string.licences_text),
                width.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge,
                color = WizarrTheme.colors.fgMuted,
            )
            Group(width) {
                Work.entries.forEachIndexed { index, work ->
                    GroupRow(
                        work.title,
                        index,
                        Work.entries.size,
                        text = work.licence.label,
                        onClick = { shown = work },
                        trailing = { Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle) },
                    )
                }
            }
        }
    }
    shown?.let { LicenceSheet(it) { shown = null } }
}

@Composable
private fun LicenceSheet(work: Work, onClose: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val text = remember(work) { resources.openRawResource(work.licence.text).bufferedReader().use { it.readText() }.unwrapped() }
    WizarrSheet(onClose) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(work.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(work.holder, style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
            WizarrButton(
                stringResource(R.string.licences_project),
                { context.openLink(work.link) },
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                icon = R.drawable.ic_open_in_new,
            )
            SelectionContainer { Text(text, style = MaterialTheme.typography.bodySmall, color = WizarrTheme.colors.fgMuted) }
        }
    }
}

internal fun String.unwrapped(): String =
    replace("\r\n", "\n").trim().split(Regex("\n[ \t]*\n")).joinToString("\n\n") { paragraph ->
        paragraph.lines().joinToString(" ") { it.trim() }
    }
