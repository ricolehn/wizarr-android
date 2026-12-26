package io.github.ricolehn.wizarr.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.app.AbsentPage
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Banner
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.CopyButton
import io.github.ricolehn.wizarr.ui.components.Figure
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.invites.label
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.people.Faces
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

@Composable
fun ServerScreen(id: Int) {
    val repository = LocalRepository.current
    val servers by repository.servers.observe()
    val server = servers.value?.firstOrNull { it.id == id }
    if (server == null) {
        AbsentPage(
            servers,
            { repository.scope.launch { repository.servers.refresh() } },
            R.string.server_gone,
            R.string.server_gone_text,
            R.drawable.ic_dns,
        )
        return
    }
    val health by repository.health.observe(WizarrRepository.HEALTH_INTERVAL)
    val libraries by repository.libraries.observe()
    val accounts by repository.accounts.observe()
    val now by rememberNow(repository.clock)
    val people = remember(accounts.value, server.name) { accounts.value?.filter { it.serverName == server.name }?.let(Person::group) }
    val scroll = rememberScrollState()
    val hero = with(LocalDensity.current) { 130.dp.toPx() }
    val collapsed by remember { derivedStateOf { scroll.value > hero } }
    val entrance = rememberEntrance()
    val state = health.value?.get(id)
    Page(if (collapsed) server.name else "", rememberFold(scroll), onRefresh = { repository.refreshAll() }) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val side = Modifier.widthIn(max = 640.dp).padding(horizontal = 16.dp)
            Hero(server, state, side, Modifier.rise(entrance, 1))
            Spacer(Modifier.height(24.dp))
            Now(state, health.pending, side.rise(entrance, 1))
            if (!people.isNullOrEmpty()) {
                Column(Modifier.widthIn(max = 640.dp).padding(top = 28.dp).rise(entrance, 2), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(stringResource(R.string.stat_people), Modifier.padding(horizontal = 16.dp), count = people.size)
                    Faces(people, now, 16.dp) { null }
                }
            }
            Libraries(libraries.value?.filter { it.serverId == id }, side.rise(entrance, 3))
            Addresses(server, side.rise(entrance, 4))
            Defaults(server, side.rise(entrance, 5))
            repository.page("servers")?.let { page ->
                val context = LocalContext.current
                WizarrButton(
                    stringResource(R.string.server_edit),
                    { context.openLink(page) },
                    side.padding(top = 28.dp).fillMaxWidth().rise(entrance, 6),
                    kind = ButtonKind.Secondary,
                    icon = R.drawable.ic_open_in_new,
                )
            }
        }
    }
}

@Composable
private fun Hero(server: Server, health: ServerHealth?, modifier: Modifier, details: Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ServerTile(server.type, Modifier.travels("server:${server.id}"), size = 88.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            server.name,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(details, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            when (health?.reachable) {
                true -> StatusPill(stringResource(R.string.online), Tone.Success)
                false -> StatusPill(stringResource(R.string.offline), Tone.Danger)
                null -> {}
            }
            Text(
                listOfNotNull(server.type.label, health?.version).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                color = WizarrTheme.colors.fgMuted,
            )
        }
    }
}

@Composable
private fun Now(health: ServerHealth?, pending: Boolean, modifier: Modifier) {
    val live by LocalRepository.current.live.collectAsStateWithLifecycle()
    val format = format
    if (live != WizarrRepository.Live.On || (health == null && !pending)) return
    Arriving(health?.reachable, modifier) { reachable ->
        when (reachable) {
            null -> Bone(Modifier.fillMaxWidth().height(84.dp), MaterialTheme.shapes.large)
            false ->
                Banner(
                    stringResource(R.string.server_offline),
                    text = stringResource(R.string.server_offline_text),
                    icon = R.drawable.ic_cloud_off,
                    tone = Tone.Danger,
                )
            true ->
                CinemaCard(Modifier.fillMaxWidth()) {
                    if (health == null) return@CinemaCard
                    FlowRow(
                        Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Figure(format.number(health.sessions), stringResource(R.string.server_streams), order = health.sessions)
                        Figure(format.number(health.transcodes), stringResource(R.string.server_transcodes), order = health.transcodes)
                        health.people?.let { Figure(format.number(it), stringResource(R.string.server_accounts), order = it) }
                    }
                }
        }
    }
}

@Composable
private fun Libraries(libraries: List<Library>?, modifier: Modifier) {
    if (libraries.isNullOrEmpty()) return
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.account_libraries), count = libraries.size)
        Group {
            libraries.forEachIndexed { index, library ->
                GroupRow(
                    library.name,
                    index,
                    libraries.size,
                    text = if (library.enabled) null else stringResource(R.string.server_library_hidden),
                    leading = { GlyphTile(R.drawable.ic_library_books, size = 36.dp) },
                )
            }
        }
    }
}

@Composable
private fun Addresses(server: Server, modifier: Modifier) {
    val addresses =
        listOfNotNull(
            server.externalUrl?.let { Triple(it, R.string.server_address_guests, R.drawable.ic_public) },
            server.url.ifBlank { null }?.let { Triple(it, R.string.server_address_wizarr, R.drawable.ic_lan) },
        )
    if (addresses.isEmpty()) return
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.server_addresses))
        Group {
            addresses.forEachIndexed { index, (address, about, icon) ->
                GroupRow(
                    address.removePrefix("https://").trimEnd('/'),
                    index,
                    addresses.size,
                    text = stringResource(about),
                    leading = { GlyphTile(icon) },
                    trailing = { stringResource(R.string.copy).let { CopyButton(it, address, spoken = "$it, $address") } },
                )
            }
        }
    }
}

@Composable
private fun Defaults(server: Server, modifier: Modifier) {
    val rows =
        listOf(
                Permission.Downloads to server.allowDownloads,
                Permission.LiveTv to server.allowLiveTv,
                Permission.CameraUpload to server.allowMobileUploads,
            )
            .filter { it.first in server.type.invitePermissions }
    if (rows.isEmpty()) return
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.server_defaults))
        Group {
            rows.forEachIndexed { index, (permission, allowed) ->
                GroupRow(
                    stringResource(permission.label),
                    index,
                    rows.size,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val tint = if (allowed) WizarrTheme.colors.success else WizarrTheme.colors.fgSubtle
                            Glyph(if (allowed) R.drawable.ic_check else R.drawable.ic_block, size = 18.dp, tint = tint)
                            Text(
                                stringResource(if (allowed) R.string.server_allowed else R.string.server_not_allowed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = WizarrTheme.colors.fgMuted,
                            )
                        }
                    },
                )
            }
        }
    }
}
