package io.github.ricolehn.wizarr.ui.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.besideList
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.BoneRow
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.openLink
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

internal fun WizarrRepository.page(section: String): String? = baseUrl?.newBuilder()?.addPathSegment("admin")?.fragment(section)?.build()?.toString()

@Composable
fun ServersScreen() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val servers by repository.servers.observe()
    val health by repository.health.observe(WizarrRepository.HEALTH_INTERVAL)
    val list = servers.value
    val failure = servers.failure
    val entrance = rememberEntrance(list != null)
    val beside = besideList
    val scroll = rememberScrollState()
    Page(
        stringResource(R.string.servers),
        rememberFold(scroll),

        navigation = {
            GlyphButton(R.drawable.ic_arrow_back, stringResource(R.string.back), { navigator.backFrom(Route.Servers) })
        },
        onRefresh = {
            repository.servers.refresh()
            repository.health.refresh()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 8.dp, bottom = 8.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Arriving(list != null, Modifier.widthIn(max = 720.dp)) { there ->
                when {
                    !there && failure != null -> FailureNotice(failure, { repository.scope.launch { repository.servers.refresh() } })
                    !there -> Column { repeat(3) { BoneRow(Modifier.rise(entrance, it).padding(vertical = 10.dp), avatar = 40.dp) } }
                    list.isNullOrEmpty() ->
                        Notice(
                            stringResource(R.string.servers_none),
                            Modifier.padding(vertical = 48.dp),
                            stringResource(R.string.servers_none_text),
                            art = { Glyph(R.drawable.ic_dns, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                        )
                    else ->
                        Group {
                            list.forEachIndexed { index, server ->
                                ServerRow(
                                    server,
                                    health.value?.get(server.id),
                                    index,
                                    list.size,
                                    Modifier.rise(entrance, index),
                                    selected = beside && (navigator.current as? Route.Server)?.id == server.id,
                                ) {
                                    navigator.open(Route.Server(server.id))
                                }
                            }
                        }
                }
            }
            repository.page("servers")?.let { page ->
                if (list != null) {
                    WizarrButton(
                        stringResource(R.string.servers_manage),
                        { context.openLink(page) },
                        Modifier.widthIn(max = 720.dp).fillMaxWidth().rise(entrance, 4),
                        kind = ButtonKind.Secondary,
                        icon = R.drawable.ic_open_in_new,
                    )
                }
            }
        }
    }
}

@Composable
fun ServerRow(
    server: Server,
    health: ServerHealth?,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val about =
        listOfNotNull(
                listOfNotNull(server.type.label, health?.version).joinToString(" "),

                health?.people?.let { format.plural(R.plurals.server_people, it.toLong()).replace(' ', '\u00A0') },
            )
            .joinToString(" · ")
    GroupRow(
        server.name,
        index,
        count,
        modifier,
        text = about,
        selected = selected,
        onClick = onClick,
        leading = { ServerTile(server.type, Modifier.travels("server:${server.id}")) },
        wide = health?.reachable != null,
        trailing = {
            when (health?.reachable) {
                true -> StatusPill(stringResource(R.string.online), Tone.Success)
                false -> StatusPill(stringResource(R.string.offline), Tone.Danger)
                null -> Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle)
            }
        },
    )
}
