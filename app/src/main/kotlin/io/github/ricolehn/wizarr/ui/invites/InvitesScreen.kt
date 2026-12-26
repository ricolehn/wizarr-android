package io.github.ricolehn.wizarr.ui.invites

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.Messages
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.NewInviteButton
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.besideList
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.Choices
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.SwipeAway
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.fitting
import io.github.ricolehn.wizarr.ui.components.itemMotion
import io.github.ricolehn.wizarr.ui.components.morphs
import io.github.ricolehn.wizarr.ui.components.pressScale
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.rememberGuestLinks
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.shareText
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import kotlinx.coroutines.launch

private enum class InviteFilter(val label: Int, val empty: Int, val status: InviteStatus?) {
    Open(R.string.invites_filter_open, R.string.invites_empty_open, InviteStatus.Pending),
    Used(R.string.invites_filter_used, R.string.invites_empty_used, InviteStatus.Used),
    Expired(R.string.invites_filter_expired, R.string.invites_empty_expired, InviteStatus.Expired),
    All(R.string.invites_filter_all, R.string.invites_none, null),
}

internal fun ticketKey(tab: Tab, id: Int) = "ticket:$tab:$id"

@Composable
fun InvitesScreen() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val messages = LocalMessages.current
    val invites by repository.invites.observe()
    val now by rememberNow(repository.clock)
    var filter by rememberSaveable { mutableStateOf(InviteFilter.Open) }
    val list = rememberLazyListState()
    val fold = rememberFold(list)
    val format = format

    val all = invites.value
    val shown = remember(all, filter, now) { all?.filter { filter.status == null || it.statusAt(now) == filter.status } }
    val open = remember(all, now) { all?.count { it.statusAt(now) == InviteStatus.Pending } }

    Page(
        title = stringResource(R.string.tab_invites),
        fold = fold,

        subtitle = open?.let { if (it == 0) stringResource(R.string.invites_none_open) else format.plural(R.plurals.invites_open, it.toLong()) }.orEmpty(),
        root = true,
        fab = { NewInviteButton(expanded = fold.atEase) },
        onRefresh = { repository.invites.refresh() },
    ) { padding ->
        val entrance = rememberEntrance(all != null)
        val failure = invites.failure
        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            contentPadding = padding.and(16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when {
                all == null && failure != null ->
                    item("failure") { FailureNotice(failure, { repository.scope.launch { repository.invites.refresh() } }) }
                shown == null ->
                    items(5, contentType = { "bone" }) {
                        Bone(itemMotion().rise(entrance, it).fillMaxWidth().height(84.dp), MaterialTheme.shapes.largeIncreased)
                    }
                all?.isEmpty() == true ->
                    item("none") {
                        Notice(
                            stringResource(R.string.invites_none),
                            itemMotion(),
                            stringResource(R.string.invites_none_text),
                            art = { Glyph(R.drawable.ic_local_activity, size = 56.dp, tint = WizarrTheme.colors.accentText) },
                        ) {
                            WizarrButton(
                                stringResource(R.string.new_invite),
                                { navigator.open(Route.NewInvite()) },
                                icon = R.drawable.ic_add,
                            )
                        }
                    }
                else -> {
                    item("filter") {
                        Choices(InviteFilter.entries, filter, { filter = it }, itemMotion().rise(entrance, 0).padding(bottom = 6.dp)) { stringResource(it.label) }
                    }
                    if (shown.isEmpty()) {
                        item("empty") {
                            Notice(
                                stringResource(filter.empty),
                                itemMotion(),
                                stringResource(R.string.invites_empty_text),
                                art = { Glyph(R.drawable.ic_local_activity, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                            )
                        }
                    }
                    itemsIndexed(shown, key = { _, invite -> invite.id }, contentType = { _, _ -> "invite" }) { index, invite ->
                        SwipeAway(
                            stringResource(R.string.delete),
                            R.drawable.ic_delete,
                            onGone = { messages.deleteWithUndo(invite, repository, format) },
                            modifier =
                                itemMotion().rise(entrance, index),
                            tone = Tone.Danger,
                            shape = MaterialTheme.shapes.largeIncreased,
                            bothWays = false,
                        ) {
                            InviteRow(
                                invite,
                                now,
                                selected = besideList && navigator.stack(Tab.Invites).any { it is Route.Invite && it.id == invite.id },
                            ) {
                                navigator.open(Route.Invite(invite.id))
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun Messages.deleteWithUndo(invite: Invite, repository: WizarrRepository, format: Format) {
    repository.hideInvite(invite)
    show(
        format.text(R.string.invite_deleted),
        icon = R.drawable.ic_delete,
        action = format.text(R.string.undo),
        onGone = {
            repository.scope.launch {
                try {
                    repository.settle(invite)
                } catch (failure: ApiFailure) {
                    repository.restoreInvite(invite)
                    failure(failure)
                }
            }
        },
        onAction = { repository.restoreInvite(invite) },
    )
}

private val Stub = 76.dp

@Composable
private fun InviteRow(invite: Invite, now: Instant, selected: Boolean, onOpen: () -> Unit) {
    val colors = WizarrTheme.colors
    val tab = LocalTab.current
    val context = LocalContext.current
    val links = rememberGuestLinks()
    val status = invite.statusAt(now)
    val open = status == InviteStatus.Pending
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RowShape(Stub) }
    val stubColor = if (open) colors.accentSoft.compositeOver(colors.surface) else colors.surface2
    Surface(
        onOpen,
        Modifier.fillMaxWidth()
            .pressScale(interaction, 0.98f)
            .morphs(ticketKey(tab, invite.id), shape = shape, resize = scaleTicket()),
        shape = shape,
        color = if (selected) colors.accentSoft.compositeOver(colors.surface) else colors.surface,
        contentColor = colors.fg,
        interactionSource = interaction,
    ) {
        Row(Modifier.height(IntrinsicSize.Min).heightIn(min = 84.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(Stub).fillMaxHeight().background(stubColor),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val ink = if (open) colors.accentText else colors.fgSubtle
                when {
                    status == InviteStatus.Used -> Glyph(R.drawable.ic_check, size = 26.dp, tint = ink)
                    status == InviteStatus.Expired -> Glyph(R.drawable.ic_event_busy, size = 26.dp, tint = ink)
                    else -> {
                        val left = invite.admits?.let { it - invite.placesUsed }
                        if (left == null) Glyph(R.drawable.ic_all_inclusive, size = 28.dp, tint = ink)
                        else Text(format.number(left), style = MaterialTheme.typography.headlineSmall, color = ink, maxLines = 1)
                        val guests = format.plural(R.plurals.invite_guests, left?.toLong() ?: 2)
                        Text(guests, style = fitting(guests, MaterialTheme.typography.labelSmall, Stub - 10.dp), color = ink, maxLines = 1)
                    }
                }
            }
            Tearline()
            Column(Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp)) {
                Text(invite.title, style = MaterialTheme.typography.titleMedium, maxLines = usualLines, overflow = TextOverflow.Ellipsis)
                Text(
                    invite.summary(now, format),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.fgMuted,
                    maxLines = usualLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (invite.serverNames.isNotEmpty()) {
                    Text(
                        invite.serverNames.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.fgSubtle,
                        maxLines = usualLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                if (open) {
                    val label = stringResource(R.string.invite_share)
                    GlyphButton(
                        R.drawable.ic_share,
                        label,
                        { context.shareText(links.to(invite.path)) },
                        tint = colors.fgMuted,
                        spoken = "$label, ${invite.title}",
                    )
                } else {
                    Glyph(R.drawable.ic_chevron_right, size = 20.dp, tint = colors.fgSubtle)
                }
            }
        }
    }
}

@Composable internal fun scaleTicket() = androidx.compose.animation.SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter)

@Composable
private fun Tearline() {
    val line = WizarrTheme.colors.fgSubtle.copy(alpha = 0.45f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Spacer(
        Modifier.width(0.dp).fillMaxHeight().drawBehind {
            val dash = 4.dp.toPx()
            val inset = 12.dp.toPx()
            val x = if (rtl) -1f else 1f
            drawLine(
                line,
                Offset(x, inset),
                Offset(x, size.height - inset),
                1.5.dp.toPx(),
                StrokeCap.Round,
                PathEffect.dashPathEffect(floatArrayOf(dash, dash * 1.4f)),
            )
        }
    )
}

internal fun Invite.summary(now: Instant, format: Format): String =
    when (statusAt(now)) {
        InviteStatus.Used -> usedAt?.let { format.text(R.string.invite_used, format.ago(it, now, inside = true)) } ?: format.text(R.string.invites_filter_used)
        InviteStatus.Expired -> format.text(R.string.invite_expired, format.ago(expires ?: now, now, inside = true))
        InviteStatus.Pending -> {
            val end = expires?.let { format.left(it, now) } ?: format.text(R.string.invite_no_end)
            if (placesUsed > 0 && maxPeople != null) "${format.text(R.string.invite_places, placesUsed, maxPeople)} · $end" else end
        }
    }
