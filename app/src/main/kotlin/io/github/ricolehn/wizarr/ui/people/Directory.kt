package io.github.ricolehn.wizarr.ui.people

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.observe

class Directory(accounts: List<Account>) {
    private val names = HashMap<String, Person>()
    private val numbers = HashMap<Int, Person>()

    init {
        val people = Person.group(accounts)
        people.forEach { person ->
            person.accounts.forEach {
                names.putIfAbsent(it.username.lowercase(), person)
                numbers[it.id] = person
            }
        }
        people.forEach { names.putIfAbsent(it.name.lowercase(), it) }
    }

    fun named(username: String?): Person? = username?.let { names[it.lowercase()] }

    fun of(event: WatchEvent): Person? = event.accountId?.let(numbers::get) ?: named(event.person)
}

@Composable
fun rememberDirectory(): Directory {
    val accounts by LocalRepository.current.accounts.observe()
    return remember(accounts.value) { Directory(accounts.value.orEmpty()) }
}
