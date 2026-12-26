package io.github.ricolehn.wizarr.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.repo.Attention
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.GlyphTile
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.SwipeAway
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Stable
private class Slot(attention: Attention, visible: Boolean) {
    var attention by mutableStateOf(attention)

    var outcome by mutableStateOf<String?>(null)
    val visibility = MutableTransitionState(visible).apply { targetState = true }

    fun leave() {
        visibility.targetState = false
    }
}

@Composable
fun NeedsYouCard(attentions: List<Attention>, now: Instant, modifier: Modifier = Modifier) {
    val slots = remember { mutableStateListOf<Slot>().apply { addAll(attentions.map { Slot(it, visible = true) }) } }
    LaunchedEffect(attentions) {
        val keys = attentions.map { it.key }
        slots.forEach { if (it.attention.key !in keys) it.visibility.targetState = false }
        attentions.forEachIndexed { index, attention ->
            val slot = slots.firstOrNull { it.attention.key == attention.key && it.visibility.targetState }
            if (slot != null) slot.attention = attention else slots.add(index.coerceAtMost(slots.size), Slot(attention, visible = false))
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            snapshotFlow { slots.firstOrNull { it.visibility.isIdle && !it.visibility.currentState } }
                .filter { it != null }
                .first()
                .let(slots::remove)
        }
    }
    var all by rememberSaveable { mutableStateOf(false) }

    val limit = if (all || slots.size <= FIRST + 1) slots.size else FIRST
    CinemaCard(modifier.fillMaxWidth()) {
        AnimatedContent(
            slots.isEmpty(),
            transitionSpec = { fadeIn(Motion.enter(320, 60)) togetherWith fadeOut(Motion.exit(100)) },
            label = "needs you",
        ) { clear ->
            if (clear) {
                AllClear()
            } else {
                Column {
                    slots.forEachIndexed { index, slot ->
                        if (index >= limit) return@forEachIndexed
                        key(slot) {
                            AnimatedVisibility(
                                slot.visibility,
                                enter = expandVertically(Motion.move(320)) + fadeIn(Motion.enter(240, 80)),

                                exit =
                                    (if (slot.outcome == null) 0 else READ_MILLIS).let { wait ->
                                        shrinkVertically(Motion.move(320, wait)) + fadeOut(Motion.exit(160, wait))
                                    },
                            ) {
                                Column {
                                    if (index > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = WizarrTheme.colors.line)
                                    AttentionRow(slot, now)
                                }
                            }
                        }
                    }
                    AnimatedVisibility(limit < slots.size, exit = shrinkVertically(Motion.move(220)) + fadeOut(Motion.exit(90))) {
                        Column {
                            HorizontalDivider(color = WizarrTheme.colors.line)
                            Text(
                                format.plural(R.plurals.needs_more, (slots.size - limit).coerceAtLeast(1).toLong()),
                                Modifier.fillMaxWidth().clickable { all = true }.padding(16.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = WizarrTheme.colors.fgMuted,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val READ_MILLIS = 1_100
private const val FIRST = 3

@Composable
private fun AllClear() {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphTile(R.drawable.ic_done_all, tone = Tone.Success)
        Column {
            Text(stringResource(R.string.needs_you_none), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.needs_you_none_text), style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
        }
    }
}

@Composable
private fun AttentionRow(slot: Slot, now: Instant) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val settings = LocalGraph.current.settings
    val work = rememberWork(repository.scope)
    val format = format
    val attention = slot.attention
    val dismiss: () -> Unit = { repository.scope.launch { settings.dismiss(attention.key) } }
    when (attention) {
        is Attention.ServerDown ->
            Frame(
                slot,
                attention.server.name,
                stringResource(R.string.needs_server_text),
                leading = { ServerTile(attention.server.type, size = 40.dp) },
                onOpen = { navigator.open(Route.Server(attention.server.id)) },
                onDismiss = dismiss,
            ) {
                val label = stringResource(R.string.open)
                WizarrButton(
                    label,
                    { navigator.open(Route.Server(attention.server.id)) },
                    kind = ButtonKind.Secondary,
                    size = ButtonSize.Small,
                    spoken = "$label, ${attention.server.name}",
                )
            }
        is Attention.AccessEnding ->
            Frame(
                slot,
                attention.person.name,
                stringResource(R.string.needs_access_text, format.until(attention.expires, now)),
                leading = { PersonAvatar(attention.person, now, size = 40.dp) },
                onOpen = { navigator.open(Route.Person(attention.person.key)) },
                onDismiss = dismiss,
            ) {
                val label = format.plural(R.plurals.add_days, EXTEND_DAYS.toLong())
                WizarrButton(
                    label,
                    {
                        work.start {
                            val until = repository.extendEnding(attention.person, EXTEND_DAYS)
                            if (until != null) slot.outcome = format.text(R.string.needs_access_done, format.shortDate(until, now))
                        }
                    },
                    kind = ButtonKind.Secondary,
                    size = ButtonSize.Small,
                    phase = work.phase,
                    spoken = "$label, ${attention.person.name}",
                )
            }
        is Attention.InviteEnding ->
            Frame(
                slot,
                attention.invite.title,
                stringResource(R.string.needs_invite_ending_text, format.until(attention.expires, now)),
                leading = { GlyphTile(R.drawable.ic_confirmation_number, tone = Tone.Warning) },
                onOpen = { navigator.jump(Tab.Invites, Route.Invite(attention.invite.id)) },
                onDismiss = dismiss,
            ) {
                val label = stringResource(R.string.open)
                WizarrButton(
                    label,
                    { navigator.jump(Tab.Invites, Route.Invite(attention.invite.id)) },
                    kind = ButtonKind.Secondary,
                    size = ButtonSize.Small,
                    spoken = "$label, ${attention.invite.title}",
                )
            }
        is Attention.InviteUnused ->
            Frame(
                slot,
                attention.invite.title,
                stringResource(R.string.needs_invite_unused_text, format.ago(attention.expired, now, inside = true)),
                leading = { GlyphTile(R.drawable.ic_event_busy, tone = Tone.Neutral) },
                onOpen = { navigator.jump(Tab.Invites, Route.Invite(attention.invite.id)) },
                onDismiss = dismiss,
            ) {
                val label = stringResource(R.string.delete)
                WizarrButton(
                    label,
                    {
                        work.start {
                            repository.deleteInvite(attention.invite)
                            slot.outcome = format.text(R.string.needs_invite_deleted)
                        }
                    },
                    kind = ButtonKind.Secondary,
                    size = ButtonSize.Small,
                    phase = work.phase,
                    spoken = "$label, ${attention.invite.title}",
                )
            }
    }
}

private const val EXTEND_DAYS = 30

@Composable
private fun Frame(
    slot: Slot,
    title: String,
    text: String,
    leading: @Composable () -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    action: @Composable () -> Unit,
) {
    SwipeAway(
        stringResource(R.string.needs_put_aside),
        R.drawable.ic_visibility_off,
        onGone = {
            slot.leave()
            onDismiss()
        },
        enabled = slot.outcome == null,
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(WizarrTheme.colors.surface)
                .clickable(onClickLabel = stringResource(R.string.open), onClick = onOpen)
                .padding(16.dp, 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = usualLines, overflow = TextOverflow.Ellipsis)
                AnimatedContent(
                    slot.outcome to text,
                    transitionSpec = { fadeIn(Motion.enter(220, 40)) togetherWith fadeOut(Motion.exit(90)) },
                    contentKey = { (outcome, _) -> outcome != null },
                    label = "outcome",
                ) { (outcome, reason) ->
                    Text(
                        outcome ?: reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (outcome != null) WizarrTheme.colors.success else WizarrTheme.colors.fgMuted,
                        maxLines = usualLines + 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (largeText) Box(Modifier.padding(top = 10.dp)) { action() }
            }
            if (!largeText) action()
        }
    }
}
