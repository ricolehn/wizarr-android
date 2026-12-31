package io.github.ricolehn.wizarr.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.ricolehn.wizarr.BuildConfig
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.Links
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Rows
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun AboutScreen() {
    val navigator = LocalNavigator.current
    val server by LocalRepository.current.version.observe()
    TopicPage(
        stringResource(R.string.settings_about),
        {
            Rows(
                { index, count -> VersionRow(R.string.settings_version, R.drawable.ic_info, BuildConfig.VERSION_NAME, index, count) },
                { index, count -> VersionRow(R.string.settings_wizarr_version, R.drawable.ic_dns, server.value?.ifBlank { null }, index, count) },
                modifier = it,
            )
        },
        {
            Rows(
                { index, count -> LinkRow(R.string.settings_source, R.drawable.ic_code, Links.SOURCE, index, count) },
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
                modifier = it,
            )
        },
        {
            Rows(
                { index, count -> LinkRow(R.string.settings_docs, R.drawable.ic_help, Links.WIZARR_DOCS, index, count) },
                { index, count -> LinkRow(R.string.settings_policy, R.drawable.ic_shield, Links.PRIVACY, index, count) },
                { index, count ->
                    LinkRow(R.string.settings_delete_data, R.drawable.ic_delete_forever, Links.DATA_DELETION, index, count, R.string.settings_delete_data_text)
                },
                modifier = it,
            )
        },
    )
}

@Composable
private fun VersionRow(@StringRes title: Int, @DrawableRes icon: Int, version: String?, index: Int, count: Int) {
    val shown by animateFloatAsState(if (version == null) 0f else 1f, Motion.enter(), label = "version")
    GroupRow(
        stringResource(title),
        index,
        count,
        leading = { GlyphTile(icon) },
        wide = true,
        trailing = {
            Text(
                version.orEmpty(),
                Modifier.graphicsLayer { alpha = shown },
                style = MaterialTheme.typography.bodyMedium,
                color = WizarrTheme.colors.fgMuted,
            )
        },
    )
}

@Composable
private fun LinkRow(@StringRes title: Int, @DrawableRes icon: Int, url: String, index: Int, count: Int, @StringRes text: Int? = null) {
    val context = LocalContext.current
    GroupRow(
        stringResource(title),
        index,
        count,
        text = text?.let { stringResource(it) },
        onClick = { context.openLink(url) },
        leading = { GlyphTile(icon) },
        trailing = { Outside() },
    )
}
