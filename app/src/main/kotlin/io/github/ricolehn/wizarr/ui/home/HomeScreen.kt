package io.github.ricolehn.wizarr.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.ServerAddress
import io.github.ricolehn.wizarr.data.pictures.imageCache
import io.github.ricolehn.wizarr.data.repo.Attention
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.data.repo.Week
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.NetworkPermissionButton
import io.github.ricolehn.wizarr.ui.app.LocalLogoBeside
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalSettings
import io.github.ricolehn.wizarr.ui.app.NewInviteButton
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.landing
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.AmbientGlow
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Banner
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.Entrance
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.GreetingLogo
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.LocalStageScope
import io.github.ricolehn.wizarr.ui.components.RollingText
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rememberPosterColor
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.shrinking
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.connect.LOGO
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.people.Faces
import io.github.ricolehn.wizarr.ui.people.rememberDirectory
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.servers.ServerRow
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
fun HomeScreen() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val accounts by repository.accounts.observe()
    val invites by repository.invites.observe()
    val servers by repository.servers.observe()
    val health by repository.health.observe(WizarrRepository.HEALTH_INTERVAL)
    val playing by repository.nowPlaying.observe(WizarrRepository.NOW_PLAYING_INTERVAL)
    val week by repository.week.observe(WizarrRepository.WEEK_INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val access by repository.access.collectAsStateWithLifecycle()
    val name by repository.displayName.collectAsStateWithLifecycle()
    val now by rememberNow(repository.clock)
    val people = remember(accounts.value) { accounts.value?.let(Person::group) }
    val scroll = rememberScrollState()
    val fold = rememberFold(scroll)
    val sessions = rememberLazyListState()
    var signIn by rememberSaveable { mutableStateOf(false) }

    val films = playing.value.orEmpty()
    val front by remember(films) { derivedStateOf { films.getOrNull(sessions.firstVisibleItemIndex) ?: films.lastOrNull() } }
    val glow by rememberPosterColor(front?.poster)
    KeepPosters(films)

    val address = repository.baseUrl?.let(ServerAddress::display)
    Page(
        title = name ?: address ?: stringResource(R.string.app_name),
        fold = fold,
        subtitle = if (repository.baseUrl == null) stringResource(R.string.home_demo) else address.takeIf { name != null },
        root = true,
        large = false,
        navigation = { if (LocalLogoBeside.current) Spacer(Modifier.width(8.dp)) else HeaderLogo() },
        actions = {
            GlyphButton(R.drawable.ic_settings, stringResource(R.string.settings), { navigator.open(Route.Settings) })
        },
        fab = { NewInviteButton(expanded = fold.atEase) },
        background = {
            AmbientGlow(
                glow,
                Modifier.fillMaxWidth().height(480.dp).graphicsLayer {
                    translationY = -scroll.value * 0.6f
                    alpha = (1f - scroll.value / 480.dp.toPx()).coerceIn(0f, 1f)
                },
            )
        },
        onRefresh = { repository.refreshAll() },
    ) { padding ->
        val failure = accounts.failure
        if (accounts.value == null && failure != null) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(padding), verticalArrangement = Arrangement.Center) {
                FailureNotice(failure, { repository.scope.launch { repository.refreshAll() } }, server = address)
            }
            return@Page
        }
        val entrance = rememberEntrance(people != null)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val twoColumns = maxWidth >= 840.dp
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(top = 4.dp, bottom = 96.dp))) {
                val reason =
                    when {
                        access == WizarrRepository.Access.KeyRejected -> Reason.KeyRejected
                        accounts.value == null -> null

                        failure is ApiFailure.LocalNetworkBlocked -> Reason.Blocked
                        failure != null -> Reason.Offline(accounts.at)
                        else -> null
                    }
                Reasons(reason, now, onSignIn = { signIn = true }, onAllowed = { repository.scope.launch { repository.refreshAll() } })
                val nowPlaying: @Composable () -> Unit = {
                    NowPlayingSection(sessions, entrance, live) { signIn = true }
                }
                val needsYou: @Composable () -> Unit = {
                    NeedsYouSection(people, invites.value, servers.value, health.value.orEmpty(), now, Modifier.padding(horizontal = EDGE).rise(entrance, 2))
                }
                val stats: @Composable () -> Unit = {
                    Stats(people, invites.value, week, now, Modifier.padding(horizontal = EDGE).rise(entrance, 4))
                }
                val serverList: @Composable () -> Unit = {
                    Servers(servers.value, health.value.orEmpty(), Modifier.padding(horizontal = EDGE).rise(entrance, 6))
                }
                val joined: @Composable () -> Unit = { RecentlyJoined(people, now, Modifier.rise(entrance, 7)) }
                val apart = Arrangement.spacedBy(28.dp)
                if (twoColumns) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1.3f), verticalArrangement = apart) {
                            nowPlaying()
                            needsYou()
                            joined()
                        }
                        Column(Modifier.weight(1f), verticalArrangement = apart) {
                            stats()
                            serverList()
                        }
                    }
                } else {
                    Column(verticalArrangement = apart) {
                        nowPlaying()
                        needsYou()
                        stats()
                        serverList()
                        joined()
                    }
                }
            }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

private val EDGE = 16.dp

@Composable
private fun HeaderLogo() {
    var greetings by remember { mutableIntStateOf(0) }
    GreetingLogo(
        36.dp,
        greetings,
        Modifier.padding(start = 12.dp, end = 4.dp)
            .travels(LOGO, LocalStageScope.current)
            .landing()
            .clip(CircleShape)

            .clearAndSetSemantics {}
            .clickable { greetings++ },
    )
}

private sealed interface Reason {
    data object KeyRejected : Reason

    data object Blocked : Reason

    data class Offline(val since: Instant?) : Reason
}

@Composable
private fun Reasons(reason: Reason?, now: Instant, onSignIn: () -> Unit, onAllowed: () -> Unit) {

    var last by remember { mutableStateOf<Reason?>(null) }
    LaunchedEffect(reason) { if (reason != null) last = reason }
    AnimatedVisibility(
        reason != null,
        enter = expandVertically(Motion.glide()) + fadeIn(Motion.enter(200, 60)),
        exit = shrinkVertically(Motion.move(260)) + fadeOut(Motion.exit(100)),
    ) {
        val modifier = Modifier.padding(start = EDGE, end = EDGE, bottom = 28.dp)
        when (val why = reason ?: last) {
            Reason.KeyRejected ->
                Banner(
                    stringResource(R.string.key_rejected),
                    modifier,
                    stringResource(R.string.key_rejected_text),
                    R.drawable.ic_key,
                    Tone.Danger,
                ) {
                    WizarrButton(stringResource(R.string.sign_in), onSignIn, size = ButtonSize.Small)
                }
            Reason.Blocked ->
                Banner(
                    stringResource(R.string.failure_local),
                    modifier,
                    stringResource(R.string.failure_local_text),
                    R.drawable.ic_router,
                    Tone.Warning,
                ) {
                    NetworkPermissionButton(onAllowed)
                }
            is Reason.Offline ->
                Banner(
                    stringResource(R.string.failure_offline),
                    modifier,
                    why.since?.let { stringResource(R.string.stale, format.ago(it, now, inside = true)) },
                    R.drawable.ic_cloud_off,
                    Tone.Warning,
                )
            null -> Unit
        }
    }
}

@Composable
private fun NowPlayingSection(list: LazyListState, entrance: Entrance, live: WizarrRepository.Live, onSignIn: () -> Unit) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val playing by repository.nowPlaying.observe(WizarrRepository.NOW_PLAYING_INTERVAL)
    val films = playing.value
    Column(Modifier.rise(entrance, 0), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            stringResource(R.string.now_playing),
            Modifier.padding(horizontal = EDGE),
            leading = { LiveDot(active = !films.isNullOrEmpty()) },
            count = films?.size?.takeIf { it > 0 },
        )
        val state =
            when {
                live != WizarrRepository.Live.On -> Films.Off
                films == null -> if (playing.failure == null) Films.Waiting else Films.Unknown
                films.isEmpty() -> Films.None
                else -> Films.Some
            }
        Arriving(state) {
            when (it) {
                Films.Off ->
                    Banner(
                        stringResource(R.string.live_off),
                        Modifier.padding(horizontal = EDGE),
                        stringResource(if (live == WizarrRepository.Live.Ended) R.string.live_ended_text else R.string.live_off_text),
                        R.drawable.ic_smart_display,
                    ) {
                        WizarrButton(stringResource(R.string.sign_in), onSignIn, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                    }
                Films.Waiting ->
                    Bone(Modifier.padding(horizontal = EDGE).fillMaxWidth().height(148.dp), MaterialTheme.shapes.largeIncreased)
                Films.Unknown -> NothingPlaying(stringResource(R.string.now_playing_unknown), Modifier.padding(horizontal = EDGE))
                Films.None -> NothingPlaying(stringResource(R.string.now_playing_none), Modifier.padding(horizontal = EDGE))
                Films.Some ->
                    NowPlayingRow(
                        films.orEmpty(),
                        rememberDirectory(),
                        list,
                        EDGE,
                        onOpen = { navigator.open(Route.Person(it.key)) },
                    )
            }
        }
    }
}

@Composable
private fun KeepPosters(films: List<NowPlaying>) {
    val pictures = LocalRepository.current.pictures
    val context = LocalContext.current.applicationContext
    val posters = films.mapNotNull { it.poster }
    LaunchedEffect(pictures, posters) { pictures.prefetch(posters, SingletonImageLoader.get(context).imageCache(context)) }
}

private enum class Films {

    Off,
    Waiting,

    Unknown,
    None,
    Some,
}

@Composable
private fun NeedsYouSection(
    people: List<Person>?,
    invites: List<Invite>?,
    servers: List<Server>?,
    health: Map<Int, ServerHealth>,
    now: Instant,
    modifier: Modifier,
) {
    val dismissed = LocalSettings.current.dismissed
    val ready = people != null && invites != null && servers != null
    val attentions =
        remember(people, invites, servers, health, now, dismissed) {
            if (ready) Attention.find(people, invites, servers, health, now).filter { it.key !in dismissed } else emptyList()
        }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            stringResource(R.string.needs_you),
            count = attentions.size.takeIf { it > 0 },
            countTone = Tone.Warning,
        )
        Arriving(ready) {
            if (it) NeedsYouCard(attentions, now) else Bone(Modifier.fillMaxWidth().height(132.dp), MaterialTheme.shapes.large)
        }
    }
}

@Composable
private fun Stats(people: List<Person>?, invites: List<Invite>?, week: Load<Week>, now: Instant, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val format = format
    val month = now.minus(Duration.ofDays(30))
    val joined = people?.count { it.joined?.isAfter(month) == true }
    val open = invites?.count { it.statusAt(now) == InviteStatus.Pending }
    val used = invites?.count { it.usedAt?.isAfter(month) == true }
    val totals = week.value
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        add {
            Stat(
                stringResource(R.string.stat_people),
                R.drawable.ic_group,
                people?.size?.let(format::number),
                people?.size ?: 0,
                when (joined) {
                    null -> ""
                    0 -> stringResource(R.string.stat_people_steady)
                    else -> format.plural(R.plurals.stat_people_joined, joined.toLong())
                },
                { navigator.jump(Tab.People) },
                it,
            )
        }
        add {
            Stat(
                stringResource(R.string.stat_invites),
                R.drawable.ic_confirmation_number,
                open?.let(format::number),
                open ?: 0,
                when (used) {
                    null -> ""
                    0 -> stringResource(R.string.stat_invites_none_used)
                    else -> format.plural(R.plurals.stat_invites_used, used.toLong())
                },
                { navigator.jump(Tab.Invites) },
                it,
            )
        }
        val unknown = if (totals == null && week.failure != null) "–" else null
        add {
            Stat(
                stringResource(R.string.stat_watch_time),
                R.drawable.ic_schedule,
                totals?.now?.watchTime?.let(format::roughDuration) ?: unknown,
                totals?.now?.watchTime?.toMinutes()?.toInt() ?: 0,
                stringResource(R.string.stat_last_days),
                { navigator.jump(Tab.Activity) },
                it,
            )
        }
        add {
            Stat(
                stringResource(R.string.stat_plays),
                R.drawable.ic_play_arrow,
                totals?.now?.sessions?.let(format::number) ?: unknown,
                totals?.now?.sessions ?: 0,
                stringResource(R.string.stat_last_days),
                { navigator.jump(Tab.Activity) },
                it,
            )
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(if (largeText) 1 else 2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { row.forEach { it(Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun Stat(
    label: String,
    @DrawableRes icon: Int,
    value: String?,
    order: Int,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = WizarrTheme.colors
    CinemaCard(modifier, onClick) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(icon, size = 18.dp, tint = colors.fgMuted)
                val type = MaterialTheme.typography.labelMedium
                Text(label, style = type, color = colors.fgMuted, autoSize = shrinking(type), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Arriving(value != null) {
                if (it) RollingText(value.orEmpty(), order, Modifier.heightIn(min = 36.dp), MaterialTheme.typography.headlineLarge, colors.fg)
                else Bone(Modifier.width(64.dp).height(36.dp))
            }
            Spacer(Modifier.height(2.dp))
            val small = MaterialTheme.typography.bodySmall
            Text(caption, style = small, color = colors.fgSubtle, autoSize = shrinking(small), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Servers(servers: List<Server>?, health: Map<Int, ServerHealth>, modifier: Modifier) {
    val navigator = LocalNavigator.current
    if (servers != null && servers.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.servers))
        Arriving(servers != null) { there ->
            if (there) {
                Group {
                    servers?.forEachIndexed { index, server ->
                        ServerRow(server, health[server.id], index, servers.size) { navigator.open(Route.Server(server.id)) }
                    }
                }
            } else {
                Bone(Modifier.fillMaxWidth().height(72.dp), MaterialTheme.shapes.large)
            }
        }
    }
}

@Composable
private fun RecentlyJoined(people: List<Person>?, now: Instant, modifier: Modifier) {
    val recent = remember(people) { people?.filter { it.joined != null }?.sortedByDescending { it.joined }?.take(10) }
    if (recent != null && recent.isEmpty()) return
    val format = format
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.recently_joined), Modifier.padding(horizontal = EDGE))
        Faces(recent, now, EDGE) { person -> person.joined?.let { format.ago(it, now) } }
    }
}
