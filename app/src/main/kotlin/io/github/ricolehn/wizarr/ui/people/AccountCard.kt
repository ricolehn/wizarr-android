package io.github.ricolehn.wizarr.ui.people

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.AccountState
import io.github.ricolehn.wizarr.data.model.LibraryAccess
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.ResetLink
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CHIP_ROWS
import io.github.ricolehn.wizarr.ui.components.Chip
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.CopyButton
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrSheet
import io.github.ricolehn.wizarr.ui.components.WizarrSwitch
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.invites.label
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.rememberGuestLinks
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.shareText
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import kotlinx.coroutines.launch

@Composable
fun Accounts(person: Person, model: PersonModel, details: PersonDetails?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.accounts), count = person.accounts.size.takeIf { it > 1 })
        person.accounts.forEach { account ->
            AccountCard(person, account, model, details?.accounts?.get(account.id), startsOpen = person.accounts.size == 1)
        }
    }
}

@Composable
private fun AccountCard(person: Person, account: Account, model: PersonModel, state: AccountState?, startsOpen: Boolean) {
    var open by rememberSaveable(account.id) { mutableStateOf(startsOpen) }
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "chevron")
    val colors = WizarrTheme.colors
    val toggle = stringResource(if (open) R.string.account_collapse else R.string.account_expand)
    CinemaCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = toggle) { open = !open }
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ServerTile(account.serverType)
            Column(Modifier.weight(1f)) {
                Text(
                    account.serverName ?: account.serverType.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = usualLines,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(account.username, style = MaterialTheme.typography.bodyMedium, color = colors.fgMuted, maxLines = usualLines, overflow = TextOverflow.Ellipsis)
            }
            if (account.disabled == true) StatusPill(stringResource(R.string.person_status_off), Tone.Neutral)
            Glyph(R.drawable.ic_keyboard_arrow_down, modifier = Modifier.graphicsLayer { rotationZ = turn }, tint = colors.fgSubtle)
        }
        AnimatedVisibility(
            open,
            enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(240, 80)),
            exit = shrinkVertically(Motion.move(260)) + fadeOut(Motion.exit(110)),
        ) {
            Column {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.line)
                AccountBody(person, account, model, state)
            }
        }
    }
}

@Composable
private fun AccountBody(person: Person, account: Account, model: PersonModel, state: AccountState?) {
    val repository = LocalRepository.current
    val live by repository.live.collectAsStateWithLifecycle()
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (live != WizarrRepository.Live.On) {
            Text(stringResource(R.string.account_needs_sign_in), style = MaterialTheme.typography.bodyMedium, color = WizarrTheme.colors.fgMuted)
        } else {
            Libraries(account, model)
            if (state != null && state.permissions.isNotEmpty()) Permissions(account, state)
        }
        AccountActions(person, account)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = WizarrTheme.colors.fgMuted)
}

@Composable
private fun Libraries(account: Account, model: PersonModel) {
    val repository = LocalRepository.current
    val feed = remember(account.id) { model.libraries(account.id) }
    val access by feed.observe(Duration.ofMinutes(5))
    val value = access.value
    if (value == null && access.failure != null || value?.libraries?.isEmpty() == true) return
    Arriving(value != null) {
        if (value == null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Label(stringResource(R.string.account_libraries))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { Bone(Modifier.width((72 + it * 16).dp).height(36.dp), MaterialTheme.shapes.medium) }
                }
            }
        } else if (it) {
            LibraryChoice(value) { chosen ->
                repository.web { setLibraries(account.id, chosen) } ?: throw ApiFailure.SessionEnded()
                feed.edit { old -> old.copy(granted = if (chosen.isEmpty()) emptySet() else old.libraries.filter { it.first in chosen }.map { it.second }.toSet()) }
            }
        }
    }
}

@Composable
private fun LibraryChoice(access: LibraryAccess, save: suspend (Set<Int>) -> Unit) {
    val repository = LocalRepository.current
    val work = rememberWork(repository.scope)
    val every = remember(access) { access.libraries.map { it.first }.toSet() }

    var chosen by remember(access) { mutableStateOf(access.grantedIds) }
    val changed = chosen != access.grantedIds
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Label(stringResource(R.string.account_libraries))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(CHIP_ROWS)) {
            Chip(stringResource(R.string.account_libraries_all), chosen == every) { chosen = if (chosen == every) emptySet() else every }
            access.libraries.forEach { (id, name) ->

                val all = chosen == every
                Chip(name, id in chosen && !all) { chosen = if (all) setOf(id) else if (id in chosen) chosen - id else chosen + id }
            }
        }
        AnimatedVisibility(
            changed || work.phase != Phase.Idle,
            enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(200)),
            exit = shrinkVertically(Motion.move(240)) + fadeOut(Motion.exit(100)),
        ) {
            WizarrButton(
                stringResource(if (chosen.isEmpty()) R.string.account_libraries_none else R.string.account_libraries_save),
                { work.start { save(if (chosen == every) emptySet() else chosen) } },
                Modifier.fillMaxWidth(),
                enabled = chosen.isNotEmpty(),
                phase = work.phase,
            )
        }
    }
}

@Composable
private fun Permissions(account: Account, state: AccountState) {
    val repository = LocalRepository.current
    val messages = LocalMessages.current
    val haptics = LocalHapticFeedback.current

    val switched = remember(account.id) { mutableStateMapOf<Permission, Boolean>() }
    Column {
        Label(stringResource(R.string.account_permissions))
        state.permissions.forEach { (permission, before) ->
            val on = switched[permission] ?: before
            ToggleRow(
                stringResource(permission.label),
                on,
            ) { wanted ->
                haptics.performHapticFeedback(if (wanted) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                switched[permission] = wanted
                repository.scope.launch {
                    try {
                        repository.web { setPermission(account.id, permission, wanted) } ?: throw ApiFailure.SessionEnded()
                    } catch (failure: ApiFailure) {
                        switched[permission] = !wanted
                        messages.failure(failure)
                    }
                }
            }
        }
    }
}

@Composable
fun ToggleRow(text: String, on: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier.fillMaxWidth()
            .toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        WizarrSwitch(on, enabled)
    }
}

@Composable
private fun AccountActions(person: Person, account: Account) {
    val repository = LocalRepository.current
    val reset = rememberWork(repository.scope)
    val power = rememberWork(repository.scope)
    var link by remember { mutableStateOf<ResetLink?>(null) }
    val off = account.disabled == true

    val canTurnOff = !account.serverType.disableDeletes
    if (!canTurnOff && !account.serverType.passwordReset) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (account.serverType.passwordReset) {
            WizarrButton(
                stringResource(R.string.account_reset),
                { reset.start { link = repository.resetPassword(account) } },
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                icon = R.drawable.ic_lock_reset,
                phase = reset.phase,
            )
        }
        if (canTurnOff) {
            WizarrButton(
                stringResource(if (off) R.string.account_turn_on else R.string.account_turn_off),
                { power.start { repository.setDisabled(account, !off) } },
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                icon = if (off) R.drawable.ic_person else R.drawable.ic_person_off,
                phase = power.phase,
            )
        }
    }
    link?.let { ResetSheet(person, it) { link = null } }
}

@Composable
private fun ResetSheet(person: Person, link: ResetLink, onClose: () -> Unit) {
    val repository = LocalRepository.current
    val context = LocalContext.current
    val url = rememberGuestLinks().to(link.path)
    val expires = link.expires
    WizarrSheet(onClose) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.reset_title), style = MaterialTheme.typography.headlineSmall)
            Text(
                if (expires != null) stringResource(R.string.reset_text, person.name, format.until(expires, repository.clock()))
                else stringResource(R.string.reset_text_open, person.name),
                style = MaterialTheme.typography.bodyLarge,
                color = WizarrTheme.colors.fgMuted,
            )
            CinemaCard(Modifier.fillMaxWidth(), color = WizarrTheme.colors.surface2) {
                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(url, Modifier.weight(1f).padding(vertical = 14.dp), style = MaterialTheme.typography.bodyMedium)
                    CopyButton(stringResource(R.string.reset_title), url, secret = true)
                }
            }
            WizarrButton(
                stringResource(R.string.reset_share),
                { context.shareText(url) },
                Modifier.fillMaxWidth(),
                size = ButtonSize.Large,
                icon = R.drawable.ic_share,
            )
        }
    }
}
