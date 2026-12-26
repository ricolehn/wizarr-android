package io.github.ricolehn.wizarr.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ricolehn.wizarr.data.model.LibraryAccess
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.TopTitle
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import java.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class Month(val watchTime: Duration, val plays: Int, val titles: List<TopTitle>)

class PersonModel(private val repository: WizarrRepository, person: Person) : ViewModel() {
    private val accountId = person.primary.id

    private val usernames = person.accounts.map { it.username }.distinctBy { it.lowercase() }

    private val posters = person.accounts.any { it.serverType.openPictures }

    val details =
        Feed(viewModelScope, repository.clock) {
            val details = repository.web { person(accountId) } ?: PersonDetails(emptyMap(), emptyList())
            if (posters) details.copy(recent = details.recent.map { it.copy(poster = it.poster?.plus(Place.InHistory(it.title, null, DAYS))) }) else details
        }

    val month =
        Feed(viewModelScope, repository.clock) {
            repository.rest {
                coroutineScope {
                    val window = Window(repository.clock().minus(Duration.ofDays(DAYS.toLong())), repository.clock())
                    val totals = usernames.map { async { repository.api.totals(window, it) } }
                    val titles = usernames.map { async { repository.api.topTitles(window, 3, it) } }
                    Month(
                        totals.awaitAll().fold(Duration.ZERO) { sum, it -> sum + it.watchTime },
                        totals.awaitAll().sumOf { it.sessions },
                        titles.awaitAll().flatten().sortedByDescending { it.plays }.take(3).map { it.copy(poster = it.poster ?: Picture.ofTitle(it.title, it.kind, DAYS)) },
                    )
                }
            }
        }

    private val libraries = mutableMapOf<Int, Feed<LibraryAccess>>()

    fun libraries(accountId: Int): Feed<LibraryAccess> =
        libraries.getOrPut(accountId) {
            Feed(viewModelScope, repository.clock) {
                repository.web { libraryAccess(accountId) } ?: LibraryAccess(emptyList(), emptySet())
            }
        }

    private companion object {
        const val DAYS = 30
    }
}
