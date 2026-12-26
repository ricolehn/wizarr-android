package io.github.ricolehn.wizarr.ui.activity

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Avatar
import io.github.ricolehn.wizarr.ui.components.Banner
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.BoneRow
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.Choices
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.Entrance
import io.github.ricolehn.wizarr.ui.components.Figure
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Group
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.RollingText
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.TitlePoster
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.Words
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rememberReturning
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.people.rememberDirectory
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.format.TextStyle
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun ActivityScreen() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val model = viewModel { ActivityModel(repository) }
    var span by rememberSaveable { mutableStateOf(Span.Month) }
    val report = model.report(span)
    val summary by report.summary.observe(ActivityModel.INTERVAL)
    val chart by report.chart.observe(ActivityModel.INTERVAL)
    val latest by model.latest.observe(WizarrRepository.LIST_INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val now by rememberNow(repository.clock)
    val scroll = rememberScrollState()
    var signIn by rememberSaveable { mutableStateOf(false) }

    var shown by remember { mutableStateOf(summary.value) }
    summary.value?.takeIf { it.span == span }?.let { shown = it }
    val stale by animateFloatAsState(if (shown != null && shown?.span != span) 0.45f else 1f, Motion.move(180), label = "stale")
    val failure = summary.failure
    val entrance = rememberEntrance()

    Page(
        stringResource(R.string.tab_activity),
        rememberFold(scroll),
        root = true,
        onRefresh = {
            coroutineScope {
                val latest = async { model.latest.refresh() }
                report.refresh()
                latest.await()
            }
        },
    ) { padding ->
        BoxWithConstraints {
            val twoColumns = maxWidth >= 840.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(16.dp, top = 4.dp, bottom = 32.dp)),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Choices(Span.entries, span, { span = it }, Modifier.widthIn(max = 560.dp).rise(entrance, 0)) { stringResource(it.label) }
                val nothing = shown?.span == span && shown?.now?.sessions == 0
                val card: @Composable () -> Unit = {
                    WatchTime(span, shown, chart.value?.takeIf { it.span == span }, { stale }, Modifier.rise(entrance, 1))
                }
                val top: @Composable () -> Unit = {
                    TopPeople(shown, now, { stale }, Modifier.rise(entrance, 2))
                    TopTitles(shown, live == WizarrRepository.Live.On, { stale }, Modifier.rise(entrance, 3))
                }
                val history: @Composable () -> Unit = {
                    Latest(latest, live, now, entrance) { signIn = true }
                }
                when {
                    shown == null && failure != null -> FailureNotice(failure, { repository.scope.launch { report.refresh() } })
                    nothing -> {
                        Notice(
                            stringResource(R.string.activity_none),
                            Modifier.padding(vertical = 40.dp),
                            stringResource(R.string.activity_none_text),
                            art = { Glyph(R.drawable.ic_monitoring, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                        )
                        history()
                    }
                    twoColumns ->
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                                card()
                                history()
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) { top() }
                        }
                    else -> {
                        card()
                        top()
                        history()
                    }
                }
            }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

@Composable
private fun WatchTime(span: Span, summary: Summary?, chart: Chart?, stale: () -> Float, modifier: Modifier) {
    val colors = WizarrTheme.colors
    val format = format
    var selected by remember(span) { mutableStateOf<Int?>(null) }
    val bars = chart?.bars
    val chosen = selected?.let { bars?.getOrNull(it) }
    val totals = chosen?.totals ?: summary?.now
    val heading = stringResource(span.heading)

    CinemaCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).graphicsLayer { alpha = stale() }) {
            Text(
                stringResource(R.string.activity_watched_in, chosen?.let { format.name(it.bucket, span.step) } ?: heading),
                style = MaterialTheme.typography.labelLarge,
                color = colors.fgMuted,
                maxLines = usualLines,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Arriving(totals != null) {
                if (!it || totals == null) {
                    Bone(Modifier.padding(vertical = 6.dp).height(40.dp).widthIn(min = 150.dp))
                } else {
                    RollingText(
                        format.duration(totals.watchTime),
                        totals.watchTime.toMinutes().toInt(),
                        Modifier.heightIn(min = 52.dp),
                        MaterialTheme.typography.displaySmall,
                        rolls = chosen == null,
                    )
                }
            }

            val change by animateFloatAsState(if (chosen == null) 1f else 0f, Motion.move(140), label = "change")
            Box(Modifier.heightIn(min = 24.dp).graphicsLayer { alpha = change }) {
                if (summary != null) Change(summary.now.watchTime, summary.before.watchTime)
            }
        }
        val ceiling = remember(bars) { bars?.let { niceCeiling(it.maxOf { bar -> bar.totals.watchTime.toMinutes() }) } }
        val data =
            remember(bars) {
                if (bars == null || ceiling == null) null else BarData(bars.map { it.totals.watchTime.toMinutes().toFloat() }, ceiling.toFloat())
            }
        fun words(index: Int): String =
            bars?.getOrNull(index)
                ?.let {
                    format.text(
                        R.string.activity_chart_bar,
                        format.name(it.bucket, span.step),
                        format.duration(it.totals.watchTime),
                        format.plural(R.plurals.plays, it.totals.sessions.toLong()),
                    )
                }
                .orEmpty()
        val most = bars?.maxByOrNull { it.totals.watchTime }
        BarChart(
            data = data,
            count = span.bars,
            selected = selected,
            onSelect = { selected = it },
            ticks = remember(bars, format.locale) { bars?.let { format.ticks(it, span) }.orEmpty() },
            lines = ceiling?.let { format.duration(Duration.ofMinutes(it)) to format.duration(Duration.ofMinutes(it / 2)) },
            summary =
                if (most == null) heading
                else stringResource(R.string.activity_chart, heading, format.duration(most.totals.watchTime), format.name(most.bucket, span.step)),
            describe = ::words,
            modifier = Modifier.padding(start = 16.dp, end = 12.dp).fillMaxWidth().height(196.dp),
        )
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = colors.line)
        Arriving(totals != null, Modifier.graphicsLayer { alpha = stale() }) {
            FlowRow(
                Modifier.padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!it || totals == null) {
                    repeat(3) { Bone(Modifier.height(44.dp).widthIn(min = 72.dp)) }
                } else {
                    val rolls = chosen == null
                    Figure(format.number(totals.sessions), stringResource(R.string.stat_plays), order = totals.sessions, rolls = rolls)
                    Figure(format.number(totals.people), stringResource(R.string.activity_people), order = totals.people, rolls = rolls)
                    val average = totals.averageSession.toMinutes().toInt()
                    Figure(format.duration(totals.averageSession), stringResource(R.string.activity_average), order = average, rolls = rolls)
                }
            }
        }
    }
}

@Composable
private fun Change(now: Duration, before: Duration) {
    if (before.isZero || before.isNegative) return
    val colors = WizarrTheme.colors
    val part = (now.toMinutes() - before.toMinutes()).toDouble() / before.toMinutes().coerceAtLeast(1)
    val percent = NumberFormat.getPercentInstance(format.locale).format(abs(part))
    val turn by
        animateFloatAsState(if (part >= 0.03) 0f else if (part <= -0.03) 90f else 45f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "arrow")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(R.drawable.ic_arrow_outward, modifier = Modifier.graphicsLayer { rotationZ = turn }, size = 18.dp, tint = colors.fgMuted)
        AnimatedContent(
            when {
                part >= 0.03 -> stringResource(R.string.activity_more, percent)
                part <= -0.03 -> stringResource(R.string.activity_less, percent)
                else -> stringResource(R.string.activity_same)
            },
            transitionSpec = { fadeIn(Motion.enter(200, 60)) togetherWith fadeOut(Motion.exit(90)) },
            label = "change",
        ) {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.fgMuted)
        }
    }
}

@Composable
private fun TopPeople(summary: Summary?, now: Instant, stale: () -> Float, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val tab = LocalTab.current
    val people = rememberDirectory()
    val format = format

    val top =
        remember(summary?.people, people) {
            summary?.people
                ?.groupBy { people.named(it.username)?.key ?: it.username.lowercase() }
                ?.map { (key, names) -> Triple(key, names.first().username, names.fold(Duration.ZERO) { sum, it -> sum + it.watchTime }) }
                ?.sortedByDescending { it.third }
        }
    val most = top?.firstOrNull()?.third?.toMinutes() ?: 0
    Ranking(
        stringResource(R.string.activity_top_people),
        top?.map { (key, username, watched) ->
            val person = people.named(username)
            Rank(
                key = key,
                title = person?.name ?: username,
                value = format.roughDuration(watched),
                share = if (most > 0) watched.toMinutes().toFloat() / most else 0f,
                leading = {
                    if (person != null) PersonAvatar(person, now, Modifier.travels("avatar:$tab:${person.key}"), 40.dp) else Avatar(username, size = 40.dp)
                },
                onClick = person?.let { { navigator.open(Route.Person(it.key)) } },
            )
        },
        stale,
        modifier,
    )
}

@Composable
private fun TopTitles(summary: Summary?, history: Boolean, stale: () -> Float, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val format = format
    val most = summary?.titles?.maxOfOrNull { it.plays } ?: 0
    Ranking(
        stringResource(R.string.activity_top_titles),
        summary?.titles?.map { top ->
            Rank(
                key = top.title,
                title = top.title,
                value = format.plural(R.plurals.plays, top.plays.toLong()),
                share = if (most > 0) top.plays.toFloat() / most else 0f,
                leading = { TitlePoster(top.poster, top.kind) },
                onClick = if (history) ({ navigator.open(Route.History(top.title)) }) else null,
            )
        },
        stale,
        modifier,
        posters = true,
    )
}

private class Rank(
    val key: String,
    val title: String,
    val value: String,
    val share: Float,
    val leading: @Composable () -> Unit,
    val onClick: (() -> Unit)?,
)

@Composable
private fun Ranking(title: String, ranks: List<Rank>?, stale: () -> Float, modifier: Modifier, posters: Boolean = false) {
    if (ranks != null && ranks.isEmpty()) return

    val returning = rememberReturning()
    var still by remember { mutableStateOf(returning) }
    LaunchedEffect(Unit) { still = false }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title)
        CinemaCard(Modifier.fillMaxWidth()) {
            Arriving(ranks != null) {
                if (!it || ranks == null) {
                    Column(Modifier.padding(vertical = 6.dp)) { repeat(5) { RankBone(posters) } }
                } else {
                    LookaheadScope {
                        Column(Modifier.padding(vertical = 6.dp).graphicsLayer { alpha = stale() }) {
                            ranks.forEachIndexed { index, rank -> key(rank.key) { RankRow(rank, index, still, Modifier.animateBounds(this@LookaheadScope)) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankBone(poster: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (poster) Bone(Modifier.size(40.dp, 60.dp)) else Bone(Modifier.size(40.dp), CircleShape)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Bone(Modifier.fillMaxWidth(0.5f).height(14.dp))
            Bone(Modifier.fillMaxWidth().height(6.dp), RoundedCornerShape(3.dp))
        }
    }
}

@Composable
private fun RankRow(rank: Rank, index: Int, still: Boolean, modifier: Modifier) {
    val colors = WizarrTheme.colors
    val appear = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, Motion.enter(260, index * Motion.STAGGER)) }
    val grown = remember { Animatable(if (still) rank.share else 0f) }
    LaunchedEffect(rank.share) { grown.animateTo(rank.share, Motion.move(560, index * 45)) }
    Row(
        modifier
            .then(if (rank.onClick != null) Modifier.clickable(onClick = rank.onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .graphicsLayer { alpha = appear.value },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        rank.leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val value: @Composable () -> Unit = { Text(rank.value, style = MaterialTheme.typography.bodyMedium, color = colors.fgMuted, maxLines = 1) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Words(rank.title, MaterialTheme.typography.titleSmall, maxLines = usualLines + 1)
                    if (largeText) value()
                }
                if (!largeText) value()
            }
            Box(
                Modifier.fillMaxWidth().height(6.dp).graphicsLayer {
                    clip = true
                }
            ) {

                Box(
                    Modifier.fillMaxWidth()
                        .height(6.dp)
                        .graphicsLayer { translationX = -size.width * (1f - grown.value) }
                        .background(colors.accent, RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                )
            }
        }
    }
}

@Composable
private fun Latest(latest: Load<List<WatchEvent>>, live: WizarrRepository.Live, now: Instant, entrance: Entrance, onSignIn: () -> Unit) {
    val navigator = LocalNavigator.current
    val events = latest.value
    val people = rememberDirectory()
    if (live == WizarrRepository.Live.On && events != null && events.isEmpty()) return
    Column(Modifier.rise(entrance, 4), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.history)) {
            if (live == WizarrRepository.Live.On) {
                WizarrButton(
                    stringResource(R.string.show_all),
                    { navigator.open(Route.History()) },
                    kind = ButtonKind.Quiet,
                    size = ButtonSize.Small,
                )
            }
        }
        when {
            live != WizarrRepository.Live.On ->
                Banner(
                    stringResource(R.string.live_off),
                    text = stringResource(R.string.activity_sign_in_text),
                    icon = R.drawable.ic_history,
                ) {
                    WizarrButton(stringResource(R.string.sign_in), onSignIn, kind = ButtonKind.Secondary, size = ButtonSize.Small)
                }
            else ->
                Arriving(events != null) {
                    if (!it || events == null) {
                        CinemaCard(Modifier.fillMaxWidth()) { repeat(ActivityModel.LATEST) { BoneRow(poster = true) } }
                    } else {
                        Group {
                            events.forEachIndexed { index, event -> key(event.id) { EventRow(event, people.of(event), now, index, events.size, dated = true) } }
                        }
                    }
                }
        }
    }
}

internal fun Format.name(bucket: Bucket, step: Step): String =
    when (step) {
        Step.Day -> pattern("EEEMMMd").format(bucket.day)
        Step.Week -> text(R.string.activity_week, pattern("MMMd").format(bucket.day), pattern("MMMd").format(bucket.day.plusDays(6)))
        Step.Month -> pattern("MMMMyyyy").format(bucket.day)
    }

private fun Format.ticks(bars: List<Bar>, span: Span): List<Tick> {
    val days = bars.map { it.bucket.day }
    return when (span) {
        Span.Week -> days.mapIndexed { index, day -> Tick(index, day.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale)) }
        Span.Month -> days.indices.filter { (days.lastIndex - it) % 7 == 0 }.map { Tick(it, pattern("MMMd").format(days[it])) }
        Span.Quarter -> {
            val starts = days.indices.filter { it == 0 || days[it].month != days[it - 1].month }

            val named = if (starts.size > 1 && starts[1] < 3) starts.drop(1) else starts
            named.map { Tick(it, days[it].month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)) }
        }
        Span.Year -> days.mapIndexed { index, day -> Tick(index, day.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)) }
    }
}

internal fun niceCeiling(minutes: Long): Long {
    val steps = longArrayOf(10, 20, 30, 60, 120, 240, 360, 480, 600, 720, 960, 1200, 1440, 1800, 2400, 3000, 3600, 4800, 6000)
    steps.firstOrNull { it >= minutes }?.let { return it }
    val hours = minutes / 60.0
    val power = 10.0.pow(ceil(log10(hours)) - 1)
    val nice = listOf(1.2, 1.6, 2.0, 2.4, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0).first { it * power >= hours } * power
    return nice.toLong() * 60
}
