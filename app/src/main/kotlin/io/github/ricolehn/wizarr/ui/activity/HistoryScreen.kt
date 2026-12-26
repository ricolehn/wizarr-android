package io.github.ricolehn.wizarr.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.minus
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.BoneRow
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.Chip
import io.github.ricolehn.wizarr.ui.components.Face
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GroupGap
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.SearchField
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.TitlePoster
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.bleed
import io.github.ricolehn.wizarr.ui.components.icon
import io.github.ricolehn.wizarr.ui.components.itemMotion
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.softEnds
import io.github.ricolehn.wizarr.ui.connect.SignInAgainSheet
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.people.rememberDirectory
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.launch

class HistoryModel(private val repository: WizarrRepository) : ViewModel() {
    data class History(val days: Int, val events: List<WatchEvent>)

    private var days = STEPS.first()

    val history = Feed(viewModelScope, repository.clock) { days.let { History(it, repository.history(it).orEmpty()) } }

    fun earlier() {
        days = STEPS.firstOrNull { it > days } ?: return
        viewModelScope.launch { history.refresh() }
    }

    companion object {

        val STEPS = listOf(30, 90, 365, 36_500)
    }
}

@Composable
fun HistoryScreen(route: Route.History) {
    val repository = LocalRepository.current
    val model = viewModel { HistoryModel(repository) }
    val load by model.history.observe(ActivityModel.INTERVAL)
    val live by repository.live.collectAsStateWithLifecycle()
    val now by rememberNow(repository.clock)
    val search = rememberTextFieldState(route.search)
    val people = rememberDirectory()
    var kind by rememberSaveable { mutableStateOf<MediaKind?>(null) }
    var signIn by rememberSaveable { mutableStateOf(false) }
    val format = format

    val history = load.value
    val query = search.text.toString().trim()
    val kinds = remember(history) { history?.events?.map { it.kind }?.distinct()?.sorted().orEmpty() }
    val days: List<Pair<LocalDate, List<WatchEvent>>> =
        remember(history, people, query, kind, format.zone) {
            history
                ?.events
                .orEmpty()
                .filter { event ->
                    (kind == null || event.kind == kind) &&
                        (query.isEmpty() || listOfNotNull(event.title, event.person, people.of(event)?.name, event.device).any { it.contains(query, ignoreCase = true) })
                }
                .groupBy { it.startedAt.atZone(format.zone).toLocalDate() }
                .toList()
        }

    val list = rememberLazyListState()
    Page(
        stringResource(R.string.history),
        rememberFold(list),
        onRefresh = if (live == WizarrRepository.Live.On) ({ model.history.refresh() }) else null,
    ) { padding ->

        val bar = PaddingValues(top = padding.calculateTopPadding())
        val failure = load.failure
        when {
            live != WizarrRepository.Live.On ->
                Notice(
                    stringResource(R.string.live_off),
                    Modifier.padding(padding).fillMaxSize(),
                    stringResource(R.string.activity_sign_in_text),
                    art = { Glyph(R.drawable.ic_history, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                ) {
                    WizarrButton(stringResource(R.string.sign_in), { signIn = true })
                }
            history == null && failure != null ->
                FailureNotice(failure, { repository.scope.launch { model.history.refresh() } }, Modifier.padding(padding).fillMaxSize())
            else ->
                Box(Modifier.padding(bar).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        Modifier.widthIn(max = 720.dp).fillMaxSize(),
                        list,
                        contentPadding = (padding - bar).and(16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(GroupGap),
                    ) {
                        item("search", "search") {
                            Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SearchField(search, stringResource(R.string.history_search))
                                if (kinds.size > 1) {
                                    val sideways = rememberScrollState()
                                    Row(
                                        Modifier.bleed(16.dp).softEnds(sideways).horizontalScroll(sideways).padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        kinds.forEach { one -> Chip(stringResource(one.label), kind == one, icon = one.icon) { kind = if (kind == one) null else one } }
                                    }
                                }
                            }
                        }
                        if (history == null) {
                            items(8, contentType = { "bone" }) { BoneRow(itemMotion(), poster = true) }
                        }
                        days.forEach { (day, events) ->
                            stickyHeader("day:$day", "day") {
                                Text(
                                    when (day) {
                                        now.atZone(format.zone).toLocalDate() -> stringResource(R.string.history_today)
                                        now.atZone(format.zone).toLocalDate().minusDays(1) -> stringResource(R.string.history_yesterday)
                                        else -> format.pattern(if (day.year == now.atZone(format.zone).year) "EEEEMMMMd" else "EEEEMMMMdyyyy").format(day)
                                    },
                                    Modifier.fillMaxWidth()
                                        .background(WizarrTheme.colors.canvas)
                                        .padding(top = 14.dp, bottom = 8.dp)
                                        .semantics { heading() },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = WizarrTheme.colors.fgMuted,
                                )
                            }
                            itemsIndexed(events, key = { _, event -> event.id }, contentType = { _, _ -> "event" }) { index, event ->
                                EventRow(event, people.of(event), now, index, events.size, dated = false, itemMotion())
                            }
                        }
                        if (history != null && days.isEmpty()) {
                            item("none") {
                                val filtered = history.events.isNotEmpty()
                                Notice(
                                    stringResource(if (filtered) R.string.history_no_match else R.string.history_none),
                                    Modifier.padding(vertical = 40.dp),
                                    if (filtered && history.days < HistoryModel.STEPS.last()) stringResource(R.string.history_no_match_text, format.days(history.days)) else null,
                                    art = { Glyph(R.drawable.ic_history, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                                )
                            }
                        }
                        if (history != null && history.days < HistoryModel.STEPS.last()) {
                            item("earlier") {
                                Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
                                    WizarrButton(
                                        stringResource(R.string.history_earlier),
                                        model::earlier,
                                        kind = ButtonKind.Secondary,
                                        icon = R.drawable.ic_history,
                                        phase = if (load.loading) Phase.Working else Phase.Idle,
                                    )
                                }
                            }
                        }
                    }
                }
        }
    }
    if (signIn) SignInAgainSheet { signIn = false }
}

private val MediaKind.label: Int
    get() =
        when (this) {
            MediaKind.Movie -> R.string.kind_movies
            MediaKind.Series -> R.string.kind_series
            MediaKind.Music -> R.string.kind_music
            MediaKind.Book -> R.string.kind_books
            MediaKind.Other -> R.string.kind_other
        }

@Composable
internal fun EventRow(event: WatchEvent, person: Person?, now: Instant, index: Int, count: Int, dated: Boolean, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    val format = format
    val open: (() -> Unit)? = person?.let { { navigator.open(Route.Person(it.key)) } }
    val name = person?.name ?: event.person
    GroupRow(
        event.title,
        index,
        count,
        modifier,
        text = listOfNotNull(name.ifBlank { null }, event.device).joinToString(" · "),
        textLeading = if (name.isBlank()) null else ({ Face(name, person?.photo) }),
        onClick = open,
        leading = { TitlePoster(event.poster, event.kind) },
        wide = true,
        trailing = {
            if (event.active) {
                StatusPill(stringResource(R.string.history_now), Tone.Success)
            } else {
                val today = event.startedAt.atZone(format.zone).toLocalDate() == now.atZone(format.zone).toLocalDate()
                Moment(if (dated && !today) format.shortDate(event.startedAt, now) else format.time(event.startedAt), event.watched?.let(format::duration))
            }
        },
    )
}

@Composable
private fun Moment(time: String, length: String?) {
    val texts: @Composable () -> Unit = {
        Text(time, style = MaterialTheme.typography.labelLarge, color = WizarrTheme.colors.fgMuted)
        if (length != null) Text(length, style = MaterialTheme.typography.bodySmall, color = WizarrTheme.colors.fgSubtle, textAlign = TextAlign.End)
    }
    if (largeText) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) { texts() }
    else Column(horizontalAlignment = Alignment.End) { texts() }
}
