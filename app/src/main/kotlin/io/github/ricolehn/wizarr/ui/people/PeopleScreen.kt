package io.github.ricolehn.wizarr.ui.people

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Page
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.app.Tab
import io.github.ricolehn.wizarr.ui.app.and
import io.github.ricolehn.wizarr.ui.app.besideList
import io.github.ricolehn.wizarr.ui.app.rememberFold
import io.github.ricolehn.wizarr.ui.components.BoneRow
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.Chip
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.GroupGap
import io.github.ricolehn.wizarr.ui.components.GroupRow
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.SearchField
import io.github.ricolehn.wizarr.ui.components.ServerTile
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.components.WizarrLogo
import io.github.ricolehn.wizarr.ui.components.bleed
import io.github.ricolehn.wizarr.ui.components.itemMotion
import io.github.ricolehn.wizarr.ui.components.rememberEntrance
import io.github.ricolehn.wizarr.ui.components.rise
import io.github.ricolehn.wizarr.ui.components.softEnds
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.observe
import io.github.ricolehn.wizarr.ui.rememberNow
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import kotlinx.coroutines.launch

enum class PeopleFilter(val label: Int, val status: PersonStatus) {
    Ending(R.string.people_filter_ending, PersonStatus.Expiring),
    Ended(R.string.people_filter_ended, PersonStatus.Expired),
    Off(R.string.people_filter_off, PersonStatus.Disabled),
}

enum class PeopleSort(val label: Int, val order: Comparator<Person>) {
    Name(R.string.people_sort_name, compareBy { it.name.lowercase() }),
    Newest(R.string.people_sort_newest, compareByDescending<Person> { it.joined ?: Instant.EPOCH }.thenBy { it.name.lowercase() }),
    Ending(R.string.people_sort_ending, compareBy<Person> { it.expires ?: Instant.MAX }.thenBy { it.name.lowercase() }),
}

fun Person.matches(query: String): Boolean {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    val haystack = (listOfNotNull(email) + accounts.flatMap { listOfNotNull(it.username, it.nickname) }).joinToString(" ").lowercase()
    return words.all { it in haystack }
}

@Composable
fun PeopleScreen() {
    val repository = LocalRepository.current
    val navigator = LocalNavigator.current
    val accounts by repository.accounts.observe()
    val now by rememberNow(repository.clock)
    val people = remember(accounts.value) { accounts.value?.let(Person::group) }
    val query = rememberTextFieldState()
    var filter by rememberSaveable { mutableStateOf<PeopleFilter?>(null) }
    var server by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(PeopleSort.Name) }
    val list = rememberLazyListState()
    val fold = rememberFold(list)
    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }
    val format = format

    val shown =
        remember(people, query.text, filter, server, sort, now) {
            people
                ?.filter { person ->
                    (filter == null || person.status(now) == filter?.status) &&
                        (server == null || person.accounts.any { it.serverName == server }) &&
                        person.matches(query.text.toString())
                }
                ?.sortedWith(sort.order)
        }
    val searchHidden by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }

    Page(
        title = stringResource(R.string.tab_people),
        fold = fold,

        subtitle = people?.let { format.crowd(it) }.orEmpty(),
        root = true,
        actions = {
            AnimatedVisibility(searchHidden, enter = fadeIn(Motion.enter(200)), exit = fadeOut(Motion.exit(100))) {
                GlyphButton(
                    R.drawable.ic_search,
                    stringResource(R.string.people_search),
                    {
                        scope.launch {
                            fold.toTop()
                            searchFocus.requestFocus()
                        }
                    },
                )
            }
            SortMenu(sort) { sort = it }
        },
        onRefresh = { repository.accounts.refresh() },
    ) { padding ->
        val failure = accounts.failure
        val entrance = rememberEntrance(people != null)

        LazyColumn(
            Modifier.fillMaxSize(),
            list,
            contentPadding = padding.and(16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            if (people == null || people.isNotEmpty()) {
                item("search") {
                    SearchField(query, stringResource(R.string.people_search), Modifier.focusRequester(searchFocus).padding(bottom = 8.dp))
                }
            }
            if (!people.isNullOrEmpty()) {
                item("filters") {
                    Filters(people, now, filter, { filter = it }, server, { server = it }, itemMotion().rise(entrance, 0))
                }
            }
            when {
                shown == null && failure != null ->
                    item("failure") { FailureNotice(failure, { repository.scope.launch { repository.accounts.refresh() } }) }
                shown == null -> items(9, contentType = { "bone" }) { BoneRow(itemMotion().rise(entrance, it)) }
                people?.isEmpty() == true -> item("none") { NobodyYet(itemMotion()) }
                shown.isEmpty() ->
                    item("no match") {
                        Notice(
                            stringResource(R.string.people_no_match),
                            itemMotion(),
                            stringResource(R.string.people_no_match_text),
                            art = { Glyph(R.drawable.ic_person_search, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                        ) {
                            WizarrButton(
                                stringResource(R.string.people_reset_filters),
                                {
                                    query.clearText()
                                    filter = null
                                    server = null
                                },
                                kind = ButtonKind.Secondary,
                            )
                        }
                    }
                else ->
                    itemsIndexed(shown, key = { _, person -> person.key }, contentType = { _, _ -> "person" }) { index, person ->
                        PersonRow(
                            person,
                            now,
                            index,
                            shown.size,
                            selected = besideList && Route.Person(person.key) in navigator.stack(Tab.People),
                            modifier =
                                itemMotion().rise(entrance, index),
                        ) {
                            navigator.open(Route.Person(person.key))
                        }
                    }
            }
        }
    }
}

@Composable
private fun NobodyYet(modifier: Modifier) {
    val navigator = LocalNavigator.current
    Notice(
        stringResource(R.string.people_none),
        modifier,
        stringResource(R.string.people_none_text),
        art = { WizarrLogo(72.dp) },
    ) {
        WizarrButton(stringResource(R.string.new_invite), { navigator.open(Route.NewInvite()) }, icon = R.drawable.ic_add)
    }
}

@Composable
private fun SortMenu(sort: PeopleSort, onSort: (PeopleSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        GlyphButton(R.drawable.ic_swap_vert, stringResource(R.string.people_sort), { open = true })
        DropdownMenu(open, { open = false }, shape = MaterialTheme.shapes.large, containerColor = WizarrTheme.colors.surface2) {
            PeopleSort.entries.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(stringResource(choice.label), style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        onSort(choice)
                        open = false
                    },
                    trailingIcon = { if (choice == sort) Glyph(R.drawable.ic_check, size = 20.dp, tint = WizarrTheme.colors.accentText) },
                )
            }
        }
    }
}

@Composable
private fun Filters(
    people: List<Person>,
    now: Instant,
    filter: PeopleFilter?,
    onFilter: (PeopleFilter?) -> Unit,
    server: String?,
    onServer: (String?) -> Unit,
    modifier: Modifier,
) {
    val servers =
        remember(people) {
            people.flatMap { it.servers }.mapNotNull { (name, type) -> name?.let { it to type } }.distinctBy { it.first }.sortedBy { it.first }
        }
    val statuses = PeopleFilter.entries.map { it to people.count { person -> person.status(now) == it.status } }.filter { (it, count) -> count > 0 || it == filter }
    if (statuses.isEmpty() && servers.size < 2) return

    val state = rememberLazyListState()
    LazyRow(
        modifier.bleed(16.dp).softEnds(state),
        state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(statuses, key = { it.first }) { (choice, count) ->
            Chip("${stringResource(choice.label)}  $count", choice == filter, Modifier.animateItem()) {
                onFilter(if (choice == filter) null else choice)
            }
        }
        if (servers.size > 1) {
            if (statuses.isNotEmpty()) {
                item("divider") { VerticalDivider(Modifier.height(20.dp).padding(horizontal = 2.dp), color = WizarrTheme.colors.line) }
            }
            items(servers, key = { it.first }) { (name, type) ->
                Chip(name, name == server, Modifier.animateItem(), type) { onServer(if (name == server) null else name) }
            }
        }
    }
}

private fun Format.crowd(people: List<Person>): String {
    val servers = people.flatMap { it.servers }.distinct().size
    return plural(R.plurals.people_on_servers, servers.toLong(), people.size, servers)
}

fun Person.summary(now: Instant, format: Format): String {
    val end = expires
    return when (status(now)) {
        PersonStatus.Disabled -> format.text(R.string.person_off)
        PersonStatus.Expired -> format.text(R.string.person_ended, format.ago(end ?: now, now, inside = true))
        else -> if (end != null) format.left(end, now) else email ?: format.text(R.string.person_no_end)
    }
}

@Composable
private fun PersonRow(
    person: Person,
    now: Instant,
    index: Int,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = WizarrTheme.colors
    val tab = LocalTab.current
    GroupRow(
        person.name,
        index,
        count,
        modifier,
        text = person.summary(now, format),
        textColor =
            when (person.status(now)) {
                PersonStatus.Expiring -> colors.warning
                PersonStatus.Expired -> colors.danger
                else -> colors.fgMuted
            },
        selected = selected,
        onClick = onClick,
        titleModifier = Modifier.travels("name:$tab:${person.key}"),
        leading = { PersonAvatar(person, now, Modifier.travels("avatar:$tab:${person.key}")) },
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                person.servers.take(3).forEach { (_, type) -> ServerTile(type, Modifier.width(28.dp), 28.dp) }
            }
        },
    )
}
