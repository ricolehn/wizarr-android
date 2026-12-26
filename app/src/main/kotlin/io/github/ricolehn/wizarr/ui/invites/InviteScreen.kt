package io.github.ricolehn.wizarr.ui.invites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.Mood
import io.github.ricolehn.wizarr.ui.app.AbsentPage
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Banner
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CopyButton
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.morphs
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.rememberGuestLinks
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.settings.AddressDialog
import io.github.ricolehn.wizarr.ui.shareText
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val NEW_TICKET = "ticket:new"

@Composable
fun InviteScreen(route: Route.Invite) {
    val repository = LocalRepository.current
    val invites by repository.invites.observe()
    val now by rememberNow(repository.clock)
    val found = invites.value?.firstOrNull { it.id == route.id }

    var last by remember { mutableStateOf(found) }
    if (found != null) last = found
    var leaving by remember { mutableStateOf(false) }
    val invite = found ?: last.takeIf { leaving }
    if (invite == null) {
        AbsentPage(
            invites,
            { repository.scope.launch { repository.invites.refresh() } },
            R.string.invite_gone,
            R.string.invite_gone_text,
            R.drawable.ic_local_activity,
        ) {
            Bone(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 440.dp).fillMaxWidth().height(440.dp), MaterialTheme.shapes.extraLarge)
        }
    } else {
        InvitePage(route, invite, now) { leaving = true }
    }
}

@Composable
private fun InvitePage(route: Route.Invite, invite: Invite, now: Instant, onLeaving: () -> Unit) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val messages = LocalMessages.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val tab = LocalTab.current
    val format = format
    val scope = rememberCoroutineScope()
    val links = rememberGuestLinks()
    val url = links.to(invite.path)
    val status = invite.statusAt(now)
    val place = rememberPlace(invite)
    val canvas = WizarrTheme.colors.canvas

    var printed by rememberSaveable { mutableStateOf(!route.fresh) }
    val motion = remember { TicketMotion(printed) }
    LaunchedEffect(Unit) {
        if (printed) return@LaunchedEffect
        delay(260)
        motion.print(haptics)
        printed = true
    }

    val picture = rememberGraphicsLayer()
    val entrance = rememberEntrance()
    val scroll = rememberScrollState()
    Page(title = "", fold = rememberFold(scroll)) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val side = Modifier.widthIn(max = 440.dp).padding(horizontal = 16.dp)
            Box(side.tilts()) {
                Ticket(
                    format.ticket(invite, place, now),
                    status,
                    invite.code,
                    url,
                    Modifier.drawWithContent {
                        picture.record { this@drawWithContent.drawContent() }
                        drawLayer(picture)
                    },
                    motion,
                    if (route.fresh) Modifier.travels(NEW_TICKET)
                    else Modifier.morphs(ticketKey(tab, invite.id), shape = TopShape, resize = scaleTicket()),
                )
            }
            Column(
                side.graphicsLayer { alpha = (1f - motion.tear.value * 2.5f).coerceAtLeast(0f) },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                if (status == InviteStatus.Pending) {
                    Row(
                        Modifier.rise(entrance, 3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WizarrButton(
                            stringResource(R.string.invite_share),
                            { context.shareText(url) },
                            Modifier.weight(1f),
                            size = ButtonSize.Large,
                            icon = R.drawable.ic_share,
                        )
                        CopyButton(stringResource(R.string.invite_copy), url, Modifier.size(56.dp), filled = true)
                        val words = stringResource(R.string.invite_message, place, url)
                        GlyphButton(
                            R.drawable.ic_image,
                            stringResource(R.string.invite_picture),
                            {
                                scope.launch {
                                    try {
                                        context.sharePicture(picture.toImageBitmap(), canvas, "ticket-${invite.code}", words)
                                    } catch (_: IOException) {
                                        messages.show(format.text(R.string.invite_picture_failed), R.drawable.ic_error, mood = Mood.Bad)
                                    }
                                }
                            },
                            Modifier.size(56.dp),
                            tint = WizarrTheme.colors.fg,
                            filled = true,
                        )
                    }
                    if (links.onlyAtHome) HomeOnly(Modifier.rise(entrance, 4))
                } else {
                    WizarrButton(
                        stringResource(R.string.invite_again),
                        { navigator.open(Route.NewInvite(invite.id)) },
                        Modifier.fillMaxWidth().rise(entrance, 3),
                        kind = ButtonKind.Secondary,
                        size = ButtonSize.Large,
                        icon = R.drawable.ic_add,
                    )
                }
                Facts(invite, now, Modifier.padding(top = 12.dp).rise(entrance, 5))
                WizarrButton(
                    stringResource(R.string.invite_delete),
                    {
                        onLeaving()
                        scope.launch {
                            try {
                                motion.tear(haptics)
                            } finally {

                                navigator.leave(route)
                                messages.deleteWithUndo(invite, repository, format)
                            }
                        }
                    },
                    Modifier.fillMaxWidth().padding(top = 4.dp).rise(entrance, 6),
                    kind = ButtonKind.Danger,
                    icon = R.drawable.ic_delete,
                )
            }
        }
    }
}

@Composable
private fun rememberPlace(invite: Invite): String =
    invite.displayName?.ifBlank { null } ?: invite.serverNames.joinToString(", ").ifBlank { null } ?: stringResource(R.string.app_name)

@Composable
private fun HomeOnly(modifier: Modifier) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Banner(
        stringResource(R.string.invite_home_only),
        modifier,
        stringResource(R.string.invite_home_only_text),
        R.drawable.ic_router,
        Tone.Warning,
    ) {
        WizarrButton(stringResource(R.string.invite_set_address), { asking = true }, kind = ButtonKind.Secondary, size = ButtonSize.Small)
    }
    if (asking) AddressDialog { asking = false }
}

@Composable
private fun Facts(invite: Invite, now: Instant, modifier: Modifier) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val libraries by repository.libraries.observe()
    val accounts by repository.accounts.observe()
    val format = format
    val names = libraries.value.orEmpty().filter { it.id in invite.libraryIds }.map { it.name }.distinct()
    val guest: Person? =
        remember(accounts.value, invite.usedById) {
            invite.usedById?.let { id -> accounts.value?.let(Person::group)?.firstOrNull { person -> person.accounts.any { it.id == id } } }
        }
    val rows = buildList<@Composable (Int, Int) -> Unit> {
        val used = invite.usedAt
        if (guest != null) {
            add { index, count ->
                GroupRow(
                    guest.name,
                    index,
                    count,
                    text = if (used != null) stringResource(R.string.invite_used, format.ago(used, now, inside = true)) else stringResource(R.string.invite_used_fact),
                    onClick = { navigator.open(Route.Person(guest.key)) },
                    leading = { PersonAvatar(guest, now) },
                    trailing = { Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = WizarrTheme.colors.fgSubtle) },
                )
            }
        } else if (used != null) {
            add { index, count ->
                GroupRow(format.date(used), index, count, text = stringResource(R.string.invite_used_fact), leading = { GlyphTile(R.drawable.ic_how_to_reg) })
            }
        }
        invite.maxPeople?.let { places ->
            add { index, count ->
                GroupRow(
                    stringResource(R.string.invite_places, invite.placesUsed, places),
                    index,
                    count,
                    text = stringResource(R.string.invite_places_fact),
                    leading = { GlyphTile(R.drawable.ic_group) },
                )
            }
        }
        invite.label?.ifBlank { null }?.let { label ->
            add { index, count ->
                GroupRow(label, index, count, text = "${stringResource(R.string.invite_note)} · ${stringResource(R.string.form_note_help)}", leading = { GlyphTile(R.drawable.ic_label) })
            }
        }
        if (invite.serverNames.isNotEmpty()) {
            add { index, count ->
                GroupRow(invite.serverNames.joinToString(", "), index, count, text = stringResource(R.string.invite_servers), leading = { GlyphTile(R.drawable.ic_dns) })
            }
        }
        if (names.isNotEmpty()) {
            add { index, count ->
                GroupRow(names.joinToString(", "), index, count, text = stringResource(R.string.invite_libraries), leading = { GlyphTile(R.drawable.ic_library_books) })
            }
        }
        invite.createdAt?.let { made ->
            add { index, count ->
                GroupRow(format.date(made), index, count, text = stringResource(R.string.invite_created), leading = { GlyphTile(R.drawable.ic_calendar_month) })
            }
        }
    }
    if (rows.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.invite_details))
        Group { rows.forEachIndexed { index, row -> row(index, rows.size) } }
    }
}
