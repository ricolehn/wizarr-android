package io.github.ricolehn.wizarr.ui.invites

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.net.WizarrJson
import io.github.ricolehn.wizarr.data.store.InviteHabits
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.LocalGraph
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.NEW_INVITE
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CHIP_ROWS
import io.github.ricolehn.wizarr.ui.components.Chip
import io.github.ricolehn.wizarr.ui.components.Choices
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.NumberDialog
import io.github.ricolehn.wizarr.ui.components.Stepper
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrField
import io.github.ricolehn.wizarr.ui.components.morphs
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.people.ToggleRow
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class InviteDraft(

    val servers: Set<Int> = emptySet(),

    val libraries: Set<Int> = emptySet(),
    val validDays: Int? = 7,
    val accessDays: Int? = null,

    val people: Int? = 1,

    val permissions: Map<Permission, Boolean> = emptyMap(),
) {
    companion object {
        fun from(like: Invite?, habits: InviteHabits, servers: List<Server>): InviteDraft {
            if (like == null) return InviteDraft(habits.serverIds.toSet(), validDays = habits.validDays, accessDays = habits.accessDays)
            return InviteDraft(
                servers = servers.filter { it.name in like.serverNames }.map { it.id }.toSet(),
                libraries = like.libraryIds.toSet(),
                validDays =
                    like.expires?.let { end ->
                        val days = like.createdAt?.let { Duration.between(it, end).toHours() / 24.0 } ?: 7.0
                        VALID_DAYS.filterNotNull().minBy { kotlin.math.abs(it - days) }
                    },
                accessDays = like.accessDays,
                people = like.admits,
            )
        }
    }
}

private val VALID_DAYS = listOf(1, 7, 30, null)
private val ACCESS_DAYS = listOf(null, 30, 90, 365)
private const val SEVERAL = 5

private val DraftSaver =
    Saver<InviteDraft, String>(
        save = { WizarrJson.encodeToString(InviteDraft.serializer(), it) },
        restore = { runCatching { WizarrJson.decodeFromString(InviteDraft.serializer(), it) }.getOrNull() },
    )

@Composable
fun NewInviteScreen(route: Route.NewInvite) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val servers by repository.servers.observe()
    val failure = servers.failure
    val list = servers.value
    val close: @Composable () -> Unit = {
        GlyphButton(R.drawable.ic_close, stringResource(R.string.close), { navigator.backFrom(route) })
    }
    val grown = Modifier.morphs(NEW_INVITE, shape = FloatingActionButtonDefaults.extendedFabShape, resize = scaleTicket())
    if (list.isNullOrEmpty()) {
        val scroll = rememberScrollState()
        Page(title = stringResource(R.string.new_invite), fold = rememberFold(scroll), modifier = grown, navigation = close) { padding ->
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(padding), verticalArrangement = Arrangement.Center) {
                when {
                    list != null ->
                        Notice(
                            stringResource(R.string.form_no_servers),
                            text = stringResource(R.string.form_no_servers_text),
                            art = { Glyph(R.drawable.ic_dns, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                        )
                    failure != null -> FailureNotice(failure, { repository.scope.launch { repository.servers.refresh() } })
                }
            }
        }
    } else {
        InviteForm(route, list, grown, close)
    }
}

@Composable
private fun InviteForm(route: Route.NewInvite, servers: List<Server>, modifier: Modifier, close: @Composable () -> Unit) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val graph = LocalGraph.current
    val libraries by repository.libraries.observe()
    val invites by repository.invites.observe()
    val now by rememberNow(repository.clock)
    val work = rememberWork(repository.scope)
    val habits = LocalSettings.current.lastInvite
    val like = remember { route.like?.let { id -> invites.value?.firstOrNull { it.id == id } } }

    val name = rememberTextFieldState(like?.guestName.orEmpty())
    val message = rememberTextFieldState(like?.guestMessage.orEmpty())
    val note = rememberTextFieldState(like?.label.orEmpty())
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(InviteDraft.from(like, habits, servers)) }

    val chosen = servers.filter { it.id in draft.servers }.ifEmpty { servers.take(1) }
    val offered = libraries.value.orEmpty().filter { it.enabled && it.serverId in chosen.map(Server::id) }
    val permissions = chosen.flatMap { it.type.invitePermissions }.distinct().sorted()

    fun create() {
        var made: Invite? = null
        work.start(
            onDone = { made?.let { navigator.replace(route, Route.Invite(it.id, fresh = true)) } }
        ) {
            made =
                repository.createInvite(
                    NewInvite(
                        serverIds = chosen.map { it.id },

                        libraryIds = if (libraries.value == null) draft.libraries.toList() else draft.libraryIds(chosen, offered),
                        validDays = draft.validDays,
                        accessDays = draft.accessDays,
                        uses =
                            when (val people = draft.people) {
                                null -> NewInvite.Uses.Unlimited
                                1 -> NewInvite.Uses.Once
                                else -> NewInvite.Uses.Several(people)
                            },
                        guestName = name.text.toString(),
                        guestMessage = message.text.toString(),
                        label = note.text.toString(),
                        allowDownloads = draft.allows(Permission.Downloads, chosen),
                        allowLiveTv = draft.allows(Permission.LiveTv, chosen),
                        allowMobileUploads = draft.allows(Permission.CameraUpload, chosen),
                    )
                )
            graph.settings.setLastInvite(InviteHabits(chosen.map { it.id }, draft.validDays, draft.accessDays))
        }
    }

    val displayName by repository.displayName.collectAsStateWithLifecycle()
    val paper: @Composable (Modifier) -> Unit = { place ->
        TicketTop(
            format.preview(draft, displayName ?: chosen.joinToString(", ") { it.name }, name, message, now),
            place.travels(NEW_TICKET),
        )
    }
    val button: @Composable () -> Unit = {
        WizarrButton(
            stringResource(R.string.form_create),
            ::create,
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            icon = R.drawable.ic_local_activity,
            phase = work.phase,
        )
    }
    val entrance = rememberEntrance()
    BoxWithConstraints(modifier.fillMaxSize()) {

        val wide = maxWidth >= 760.dp
        val scroll = rememberScrollState()
        val ticketScroll = rememberScrollState()
        Page(
            title = stringResource(R.string.new_invite),
            fold = rememberFold(scroll, ticketScroll),
            navigation = close,
            bottom = { if (!wide) Docked(button) },
        ) { padding ->
            Row(
                Modifier.fillMaxSize().padding(horizontal = if (wide) 24.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
            ) {
                Column(
                    Modifier.weight(1f, fill = !wide).widthIn(max = 640.dp).verticalScroll(scroll).padding(padding.and(bottom = 16.dp)),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    val side = Modifier.padding(horizontal = 16.dp)
                    if (!wide) paper(side)
                    GuestSection(name, message, note, side.rise(entrance, 1))
                    ServerSection(servers, chosen, offered, draft, side.rise(entrance, 2)) { draft = it }
                    ValiditySection(draft, side.rise(entrance, 3)) { draft = it }
                    UsesSection(draft, side.rise(entrance, 4)) { draft = it }
                    AccessSection(draft, side.rise(entrance, 5)) { draft = it }
                    if (permissions.isNotEmpty()) {
                        Section(stringResource(R.string.form_allowed), side.rise(entrance, 6)) {
                            Column {
                                permissions.forEach { permission ->
                                    ToggleRow(stringResource(permission.label), draft.allows(permission, chosen)) { on ->
                                        draft = draft.copy(permissions = draft.permissions + (permission to on))
                                    }
                                }
                            }
                        }
                    }
                }
                if (wide) {
                    Column(
                        Modifier.widthIn(max = 380.dp).weight(0.7f, fill = false).verticalScroll(ticketScroll).padding(padding.and(top = 8.dp, bottom = 8.dp)),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        paper(Modifier)
                        button()
                    }
                }
            }
        }
    }
}

internal fun InviteDraft.libraryIds(chosen: List<Server>, offered: List<Library>): List<Int> {
    val limited = chosen.any { server -> !everything(offered.filter { it.serverId == server.id }) }
    if (!limited) return emptyList()
    return chosen.flatMap { server ->
        val own = offered.filter { it.serverId == server.id }
        own.map { it.id }.filter { everything(own) || it in libraries }
    }
}

private fun InviteDraft.everything(own: List<Library>): Boolean = own.none { it.id in libraries } || own.all { it.id in libraries }

private fun InviteDraft.allows(permission: Permission, servers: List<Server>): Boolean {
    val possible = servers.filter { permission in it.type.invitePermissions }
    if (possible.isEmpty()) return false
    return permissions[permission]
        ?: possible.any {
            when (permission) {
                Permission.Downloads -> it.allowDownloads
                Permission.LiveTv -> it.allowLiveTv
                Permission.CameraUpload -> it.allowMobileUploads
            }
        }
}

val Permission.label: Int
    get() =
        when (this) {
            Permission.Downloads -> R.string.permission_downloads
            Permission.LiveTv -> R.string.permission_live_tv
            Permission.CameraUpload -> R.string.permission_camera_upload
        }

private fun Format.preview(draft: InviteDraft, place: String, name: TextFieldState, message: TextFieldState, now: Instant): TicketText {
    val end = Int.MAX_VALUE
    return TicketText(
        place = place,
        guest = name.text.toString().trim().ifEmpty { null },
        message = message.text.toString().trim().ifEmpty { null },
        until = draft.validDays?.let { shortDate(now.plus(Duration.ofDays(it.toLong())), now) } ?: text(R.string.ticket_no_end),
        access = access(draft.accessDays),
        admits = admits(draft.people),
        order = Triple(draft.validDays ?: end, draft.accessDays ?: end, draft.people ?: end),
    )
}

@Composable
internal fun Docked(content: @Composable () -> Unit) {
    val canvas = WizarrTheme.colors.canvas
    Box(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to canvas.copy(alpha = 0f), 0.3f to canvas.copy(alpha = 0.94f), 1f to canvas))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {

        Box(Modifier.widthIn(max = 608.dp)) { content() }
    }
}

@Composable
internal fun Section(title: String, modifier: Modifier = Modifier, text: String? = null, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        content()
        if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = WizarrTheme.colors.fgSubtle)
    }
}

@Composable
internal fun Unfold(visible: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(220, 60)),
        exit = shrinkVertically(Motion.move(240)) + fadeOut(Motion.exit(100)),
    ) {
        content()
    }
}

@Composable
private fun GuestSection(name: TextFieldState, message: TextFieldState, note: TextFieldState, modifier: Modifier) {
    var withMessage by rememberSaveable { mutableStateOf(message.text.isNotEmpty()) }
    var withNote by rememberSaveable { mutableStateOf(note.text.isNotEmpty()) }

    var focus by remember { mutableStateOf<FocusRequester?>(null) }
    val messageFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus?.requestFocus() }
    val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
    Column(modifier.fillMaxWidth()) {
        WizarrField(
            name,
            stringResource(R.string.form_name),
            icon = R.drawable.ic_person,
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            transformation = InputTransformation.maxLengthTrim(100),
        )
        Unfold(withMessage) {
            WizarrField(
                message,
                stringResource(R.string.form_message),
                Modifier.padding(top = 8.dp).focusRequester(messageFocus),
                icon = R.drawable.ic_format_quote,
                keyboard = sentences,
                lines = TextFieldLineLimits.MultiLine(maxHeightInLines = 5),
                transformation = InputTransformation.maxLengthTrim(1000),
            )
        }
        Unfold(withNote) {
            WizarrField(
                note,
                stringResource(R.string.form_note),
                Modifier.padding(top = 8.dp).focusRequester(noteFocus),
                help = stringResource(R.string.form_note_help),
                icon = R.drawable.ic_label,
                keyboard = sentences,
                transformation = InputTransformation.maxLengthTrim(100),
            )
        }
        Unfold(!withMessage || !withNote) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimatedVisibility(!withMessage) {
                    Chip(stringResource(R.string.form_add_message), false, icon = R.drawable.ic_add) {
                        withMessage = true
                        focus = messageFocus
                    }
                }
                AnimatedVisibility(!withNote) {
                    Chip(stringResource(R.string.form_add_note), false, icon = R.drawable.ic_add) {
                        withNote = true
                        focus = noteFocus
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerSection(
    servers: List<Server>,
    chosen: List<Server>,
    offered: List<Library>,
    draft: InviteDraft,
    modifier: Modifier,
    onChange: (InviteDraft) -> Unit,
) {
    val ids = chosen.map { it.id }.toSet()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (servers.size > 1) {
            Section(stringResource(R.string.form_servers)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(CHIP_ROWS)) {
                    servers.forEach { server ->
                        Chip(server.name, server.id in ids, server = server.type) {

                            val next = if (server.id in ids) ids - server.id else ids + server.id
                            if (next.isNotEmpty()) onChange(draft.copy(servers = next))
                        }
                    }
                }
            }
        }
        val choices = chosen.map { server -> server to offered.filter { it.serverId == server.id } }.filter { (_, own) -> own.size > 1 }
        if (choices.isNotEmpty()) {
            Section(stringResource(R.string.form_libraries)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    choices.forEach { (server, own) ->
                        key(server.id) { LibraryChips(server.name.takeIf { chosen.size > 1 }, own, draft, onChange) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryChips(name: String?, own: List<Library>, draft: InviteDraft, onChange: (InviteDraft) -> Unit) {
    val every = own.map { it.id }.toSet()
    val all = draft.everything(own)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (name != null) Text(name, style = MaterialTheme.typography.labelLarge, color = WizarrTheme.colors.fgMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(CHIP_ROWS)) {
            Chip(stringResource(R.string.form_libraries_all), all, about = name) { onChange(draft.copy(libraries = draft.libraries - every)) }
            own.forEach { library ->
                Chip(library.name, library.id in draft.libraries && !all, about = name) {
                    val picked = if (all) emptySet() else draft.libraries intersect every
                    val next = if (library.id in picked) picked - library.id else picked + library.id

                    onChange(draft.copy(libraries = draft.libraries - every + if (next == every) emptySet() else next))
                }
            }
        }
    }
}

@Composable
private fun ValiditySection(draft: InviteDraft, modifier: Modifier, onChange: (InviteDraft) -> Unit) {
    val format = format
    val title = stringResource(R.string.form_valid)
    Section(title, modifier) {
        Choices(VALID_DAYS, draft.validDays, { onChange(draft.copy(validDays = it)) }, about = title) {
            it?.let(format::days) ?: stringResource(R.string.form_forever)
        }
    }
}

private enum class Uses(val label: Int) {
    Once(R.string.form_uses_once),
    Several(R.string.form_uses_several),
    Unlimited(R.string.form_uses_unlimited),
}

@Composable
private fun UsesSection(draft: InviteDraft, modifier: Modifier, onChange: (InviteDraft) -> Unit) {
    val uses =
        when (draft.people) {
            null -> Uses.Unlimited
            1 -> Uses.Once
            else -> Uses.Several
        }
    Section(stringResource(R.string.form_uses), modifier) {
        Column {
            Choices(
                Uses.entries,
                uses,
                {
                    onChange(
                        draft.copy(
                            people =
                                when (it) {
                                    Uses.Once -> 1
                                    Uses.Several -> SEVERAL
                                    Uses.Unlimited -> null
                                }
                        )
                    )
                },
            ) {
                stringResource(it.label)
            }
            Unfold(uses == Uses.Several) {

                var shown by remember { mutableIntStateOf(SEVERAL) }
                draft.people?.takeIf { it > 1 }?.let { shown = it }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.form_people), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Stepper(
                        shown,
                        2..1000,
                        stringResource(R.string.form_people),
                        stringResource(R.string.form_fewer),
                        stringResource(R.string.form_more),
                        { onChange(draft.copy(people = it)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessSection(draft: InviteDraft, modifier: Modifier, onChange: (InviteDraft) -> Unit) {
    val format = format
    val haptics = LocalHapticFeedback.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val own = draft.accessDays?.takeIf { it !in ACCESS_DAYS }
    val title = stringResource(R.string.form_access)
    Section(title, modifier, stringResource(R.string.form_access_text)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(CHIP_ROWS)) {
            ACCESS_DAYS.forEach { days ->
                Chip(format.access(days), draft.accessDays == days, about = title) { onChange(draft.copy(accessDays = days)) }
            }
            Chip(own?.let(format::days) ?: stringResource(R.string.form_access_other), own != null, about = title) { asking = true }
        }
    }
    if (asking) {
        NumberDialog(stringResource(R.string.form_access_days), draft.accessDays, 1..3650, onClose = { asking = false }) {
            asking = false
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onChange(draft.copy(accessDays = it))
        }
    }
}
