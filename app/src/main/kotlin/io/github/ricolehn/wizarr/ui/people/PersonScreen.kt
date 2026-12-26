package io.github.ricolehn.wizarr.ui.people

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.data.model.RecentTitle
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.app.AbsentPage
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.ConfirmDialog
import io.github.ricolehn.wizarr.ui.components.Figure
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.Poster
import io.github.ricolehn.wizarr.ui.components.SectionHeader
import io.github.ricolehn.wizarr.ui.components.StatusPill
import io.github.ricolehn.wizarr.ui.components.TitlePoster
import io.github.ricolehn.wizarr.ui.components.Tone
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.Words
import io.github.ricolehn.wizarr.ui.components.largeText
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.softEnds
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.good
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
fun PersonScreen(key: String) {
    val repository = LocalRepository.current
    val accounts by repository.accounts.observe()
    val now by rememberNow(repository.clock)
    val found = remember(accounts.value, key) { accounts.value?.let(Person::group)?.firstOrNull { it.key == key } }

    var last by remember { mutableStateOf(found) }
    if (found != null) last = found
    var deleting by remember { mutableStateOf(false) }
    val person = found ?: last.takeIf { deleting }
    if (person == null) {
        AbsentPage(
            accounts,
            { repository.scope.launch { repository.accounts.refresh() } },
            R.string.person_gone,
            R.string.person_gone_text,
            R.drawable.ic_person_off,
        )
    } else {
        PersonPage(person, now) { deleting = true }
    }
}

@Composable
private fun PersonPage(person: Person, now: Instant, onDeleting: () -> Unit) {
    val repository = LocalRepository.current
    val model = viewModel(key = person.key) { PersonModel(repository, person) }
    val details by model.details.observe(Duration.ofMinutes(5))
    val month by model.month.observe(Duration.ofMinutes(5))
    val scroll = rememberScrollState()
    val hero = with(LocalDensity.current) { 170.dp.toPx() }
    val collapsed by remember { derivedStateOf { scroll.value > hero } }
    val entrance = rememberEntrance()
    Page(
        title = if (collapsed) person.name else "",
        fold = rememberFold(scroll),
        onRefresh = {
            repository.accounts.refresh()
            model.details.refresh()
            model.month.refresh()
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(padding.and(bottom = 32.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val side = Modifier.widthIn(max = 640.dp).padding(horizontal = 16.dp)
            Hero(person, now, side, Modifier.rise(entrance, 2))
            Spacer(Modifier.height(24.dp))
            AccessCard(person, now, side.rise(entrance, 1))
            Spacer(Modifier.height(28.dp))
            Accounts(person, model, details.value, side.rise(entrance, 2))
            Recent(details, Modifier.widthIn(max = 640.dp).rise(entrance, 3))
            MonthCard(month, side.rise(entrance, 4))
            Spacer(Modifier.height(28.dp))
            DeletePerson(person, side.rise(entrance, 5), onDeleting)
        }
    }
}

@Composable
private fun Hero(person: Person, now: Instant, modifier: Modifier, details: Modifier) {
    val colors = WizarrTheme.colors
    val tab = LocalTab.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        PersonAvatar(person, now, Modifier.travels("avatar:$tab:${person.key}"), 112.dp)
        Spacer(Modifier.height(16.dp))
        Text(
            person.name,
            Modifier.travels("name:$tab:${person.key}").semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        person.email?.let {
            Spacer(Modifier.height(2.dp))
            SelectionContainer(details) {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = colors.fgMuted, maxLines = usualLines, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(details, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                person.status(now),
                transitionSpec = {
                    (fadeIn(Motion.enter(220, 60)) togetherWith fadeOut(Motion.exit(90))).using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.CenterStart,
                label = "status",
            ) { status ->
                when (status) {
                    PersonStatus.Active -> StatusPill(stringResource(R.string.person_status_active), Tone.Success)
                    PersonStatus.Expiring -> StatusPill(stringResource(R.string.person_status_ending), Tone.Warning)
                    PersonStatus.Expired -> StatusPill(stringResource(R.string.person_status_ended), Tone.Danger)
                    PersonStatus.Disabled -> StatusPill(stringResource(R.string.person_status_off), Tone.Neutral)
                }
            }
            person.joined?.let {
                Text(
                    stringResource(R.string.person_joined, format.shortDate(it, now)),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgMuted,
                )
            }
        }
    }
}

@Composable
private fun Recent(details: Load<PersonDetails>, modifier: Modifier) {
    val titles: List<RecentTitle> = details.value?.recent ?: return
    if (titles.isEmpty()) return
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.person_recent), Modifier.padding(horizontal = 16.dp))
        val state = rememberLazyListState()
        LazyRow(Modifier.softEnds(state), state, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(titles) { title ->

                val width = 92.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
                Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Poster(title.poster, if (title.square) Modifier.size(width) else Modifier.size(width, width * 1.5f))
                    Text(title.title, style = MaterialTheme.typography.labelSmall, color = WizarrTheme.colors.fgMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MonthCard(month: Load<Month>, modifier: Modifier) {
    val value = month.value
    if (value == null && month.failure != null) return
    val colors = WizarrTheme.colors
    val format = format
    Column(modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.person_month))
        Arriving(value != null) {
            if (!it || value == null) {
                Bone(Modifier.fillMaxWidth().height(150.dp), MaterialTheme.shapes.large)
            } else if (value.plays == 0) {
                CinemaCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.person_month_none), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge, color = colors.fgMuted)
                }
            } else {
                CinemaCard(Modifier.fillMaxWidth()) {
                    FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Figure(format.duration(value.watchTime), stringResource(R.string.stat_watch_time))
                        Figure(format.number(value.plays), stringResource(R.string.stat_plays))
                    }
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        value.titles.forEach { title ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                TitlePoster(title.poster, title.kind)
                                val plays = format.plural(R.plurals.plays, title.plays.toLong())
                                Column(Modifier.weight(1f)) {
                                    Words(title.title, MaterialTheme.typography.bodyLarge, maxLines = usualLines + 1)
                                    if (largeText) Text(plays, style = MaterialTheme.typography.bodyMedium, color = colors.fgMuted)
                                }
                                if (!largeText) Text(plays, style = MaterialTheme.typography.bodyMedium, color = colors.fgMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeletePerson(person: Person, modifier: Modifier, onDeleting: () -> Unit) {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val messages = LocalMessages.current
    val work = rememberWork(repository.scope)
    val format = format
    var asking by rememberSaveable { mutableStateOf(false) }
    WizarrButton(
        stringResource(R.string.person_delete),
        { asking = true },
        modifier.fillMaxWidth(),
        kind = ButtonKind.Danger,
        icon = R.drawable.ic_delete,
        phase = work.phase,
    )
    if (asking) {
        val servers = person.accounts.map { it.serverName ?: it.serverType.label }.distinct().joinToString(", ")
        ConfirmDialog(
            title = stringResource(R.string.person_delete_title, person.name),
            text = pluralStringResource(R.plurals.person_delete_text, person.accounts.size, person.accounts.size, servers),
            confirm = stringResource(R.string.delete),
            icon = R.drawable.ic_delete_forever,
            onClose = { asking = false },
        ) {
            asking = false
            onDeleting()
            work.start(
                onDone = {
                    messages.good(format.text(R.string.person_deleted, person.name))
                    navigator.leave(Route.Person(person.key))
                }
            ) {
                person.accounts.forEach { repository.deleteAccount(it) }
            }
        }
    }
}
