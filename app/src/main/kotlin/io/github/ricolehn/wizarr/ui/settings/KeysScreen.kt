package io.github.ricolehn.wizarr.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.model.Admin
import io.github.ricolehn.wizarr.data.model.ApiKey
import io.github.ricolehn.wizarr.data.model.CreatedKey
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Avatar
import io.github.ricolehn.wizarr.ui.components.BoneRow
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.ConfirmDialog
import io.github.ricolehn.wizarr.ui.components.CopyButton
import io.github.ricolehn.wizarr.ui.components.FormDialog
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrField
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.explain
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.servers.page
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import kotlinx.coroutines.launch

class AccessModel(private val repository: WizarrRepository) : ViewModel() {
    val keys = Feed(viewModelScope, repository.clock) { repository.rest { repository.api.apiKeys() } }
    val admins = Feed(viewModelScope, repository.clock) { repository.rest { repository.api.admins() } }

    suspend fun delete(key: ApiKey) {
        repository.rest {
            try {
                repository.api.deleteApiKey(key.id)
            } catch (_: ApiFailure.NotFound) {

            }
        }
        keys.edit { list -> list.filterNot { it.id == key.id } }
    }

    suspend fun create(name: String): CreatedKey {
        val key = repository.web { createApiKey(name) } ?: throw ApiFailure.SessionEnded()

        viewModelScope.launch { keys.refresh() }
        return key
    }
}

private val INTERVAL: Duration = Duration.ofMinutes(1)

@Composable
fun KeysScreen() {
    val repository = LocalRepository.current
    val model = viewModel { AccessModel(repository) }
    val keys by model.keys.observe(INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val now by rememberNow(repository.clock)
    val own = if (repository.baseUrl == null) DemoBackend.KEY_NAME else connection()?.keyName
    val format = format
    val work = rememberWork(repository.scope)
    var doomed by remember { mutableStateOf<ApiKey?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var created by remember { mutableStateOf<CreatedKey?>(null) }
    AccessPage(
        stringResource(R.string.keys_title),
        stringResource(R.string.keys_about),
        keys,
        { model.keys.refresh() },
        end = {
            if (live == WizarrRepository.Live.On) {
                WizarrButton(stringResource(R.string.keys_new), { naming = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary, icon = R.drawable.ic_add)
            }
        },
        empty = {
            Notice(
                stringResource(R.string.keys_none),
                Modifier.padding(vertical = 40.dp),
                stringResource(R.string.keys_none_text),
                art = { Glyph(R.drawable.ic_key, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
            )
        },
        id = { it.id },
    ) { item, index, count, modifier ->
        val used = item.lastUsedAt
        GroupRow(
            item.name,
            index,
            count,
            modifier,
            text = if (used == null) stringResource(R.string.keys_unused) else stringResource(R.string.keys_used, format.ago(used, now, inside = true)),
            leading = { GlyphTile(R.drawable.ic_key) },
            wide = item.name == own,
            trailing = {
                if (item.name == own) {
                    StatusPill(stringResource(R.string.keys_own), Tone.Neutral, dot = false)
                } else {
                    val label = stringResource(R.string.delete)
                    GlyphButton(
                        R.drawable.ic_delete,
                        label,
                        { doomed = item },
                        tint = WizarrTheme.colors.fgMuted,
                        spoken = "$label, ${item.name}",
                    )
                }
            },
        )
    }
    doomed?.let { item ->
        ConfirmDialog(
            stringResource(R.string.keys_delete_title, item.name),
            stringResource(R.string.keys_delete_text),
            stringResource(R.string.delete),
            R.drawable.ic_key,
            { doomed = null },
        ) {
            doomed = null
            work.start { model.delete(item) }
        }
    }
    if (naming) {
        val making = rememberWork(repository.scope)
        val field = rememberTextFieldState()
        val focus = remember { FocusRequester() }
        val name = field.text.toString().trim()

        var failure by remember { mutableStateOf<ApiFailure?>(null) }
        val words = failure?.explain(LocalResources.current)
        fun create() {
            if (name.isEmpty()) return
            failure = null
            making.start({ naming = false }, { failure = it }) { created = model.create(name) }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
        FormDialog(stringResource(R.string.keys_new), stringResource(R.string.keys_create), name.isNotEmpty(), { naming = false }, ::create, making.phase) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.keys_new_text), style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
                WizarrField(
                    field,
                    stringResource(R.string.keys_name),
                    Modifier.focusRequester(focus),
                    error = words?.let { "${it.title}. ${it.text}" },
                    icon = R.drawable.ic_label,
                    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    transformation = InputTransformation.maxLengthTrim(80),
                    onDone = { create() },
                )
            }
        }
    }
    created?.let { FreshKey(it) { created = null } }
}

@Composable
private fun FreshKey(key: CreatedKey, onClose: () -> Unit) {
    AlertDialog(

        onDismissRequest = {},
        confirmButton = { WizarrButton(stringResource(R.string.done), onClose, size = ButtonSize.Small) },
        icon = { Glyph(R.drawable.ic_key, size = 28.dp, tint = WizarrTheme.colors.success) },
        title = { Text(key.name, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.keys_created_text), style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
                Surface(color = WizarrTheme.colors.field, contentColor = WizarrTheme.colors.fg, shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SelectionContainer(Modifier.weight(1f)) {
                            Text(key.value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                        }
                        CopyButton(stringResource(R.string.connect_api_key), key.value, secret = true)
                    }
                }
            }
        },
        containerColor = WizarrTheme.colors.surface2,
        shape = MaterialTheme.shapes.extraLargeIncreased,
    )
}

@Composable
fun AdminsScreen() {
    val repository = LocalRepository.current
    val context = LocalContext.current
    val model = viewModel { AccessModel(repository) }
    val admins by model.admins.observe(INTERVAL)
    val connection = connection()
    val format = format
    AccessPage(
        stringResource(R.string.admins_title),
        stringResource(R.string.admins_about),
        admins,
        { model.admins.refresh() },
        end = {
            repository.page("settings")?.let { page ->
                WizarrButton(
                    stringResource(R.string.admins_manage),
                    { context.openLink(page) },
                    Modifier.fillMaxWidth(),
                    kind = ButtonKind.Secondary,
                    icon = R.drawable.ic_open_in_new,
                )
            }
        },
        empty = {},
        id = Admin::id,
    ) { admin, index, count, modifier ->
        val since = admin.createdAt?.let { stringResource(R.string.admins_since, format.date(it)) }
        val passkeys = if (admin.passkeys > 0) format.plural(R.plurals.admins_passkeys, admin.passkeys.toLong()) else null
        GroupRow(
            admin.username,
            index,
            count,
            modifier,
            text = listOfNotNull(passkeys, since).joinToString(" · ").ifEmpty { null },
            leading = { Avatar(admin.username, size = 40.dp) },
            wide = true,
            trailing =
                if (admin.username != connection?.username) null
                else ({ StatusPill(stringResource(R.string.admins_you), Tone.Neutral, dot = false) }),
        )
    }
}

@Composable
private fun <T : Any> AccessPage(
    title: String,
    about: String,
    load: Load<List<T>>,
    onRefresh: suspend () -> Unit,
    end: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    id: (T) -> Any,
    row: @Composable (T, Int, Int, Modifier) -> Unit,
) {
    val scope = LocalRepository.current.scope
    val list = load.value
    val failure = load.failure
    val entrance = rememberEntrance(list != null)
    val scroll = rememberScrollState()
    Page(title, rememberFold(scroll), onRefresh = onRefresh) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 4.dp, bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            val width = Modifier.widthIn(max = 640.dp)
            Text(about, width.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, color = WizarrTheme.colors.fgMuted)
            Arriving(list != null, width) { there ->
                when {
                    !there && failure != null -> FailureNotice(failure, { scope.launch { onRefresh() } })
                    !there -> Column { repeat(2) { BoneRow(Modifier.rise(entrance, it).padding(vertical = 10.dp), avatar = 40.dp) } }
                    list.isNullOrEmpty() -> empty()
                    else ->
                        Group {
                            list.forEachIndexed { index, item ->
                                key(id(item)) { row(item, index, list.size, Modifier.rise(entrance, index)) }
                            }
                        }
                }
            }
            if (list != null) Column(width.rise(entrance, 3)) { end() }
        }
    }
}
