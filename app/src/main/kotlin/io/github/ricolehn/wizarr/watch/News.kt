package io.github.ricolehn.wizarr.watch

import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.data.model.Server
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

sealed interface News {
    data class Joined(val people: List<Person>) : News

    data class Ending(val person: Person, val expires: Instant) : News

    data class Settled(val account: Int) : News

    data class ServerDown(val server: Server) : News

    data class ServerBack(val id: Int) : News
}

@Serializable
data class WatchMemory(

    val accounts: Map<Int, Long>? = null,

    val announced: Map<Int, Long> = emptyMap(),

    val down: Set<Int> = emptySet(),
) {

    fun seen(accounts: List<Account>) = copy(accounts = accounts.associate { it.id to it.made })

    fun joined(accounts: List<Account>): Pair<WatchMemory, List<News>> {
        val known = this.accounts ?: return seen(accounts) to emptyList()
        fun isKnown(account: Account): Boolean {
            val made = known[account.id] ?: return false
            return made == account.made || made == 0L || account.made == 0L
        }
        val fresh = accounts.filterNot(::isKnown).mapTo(mutableSetOf()) { it.id }

        val people = Person.group(accounts).filter { person -> person.accounts.all { it.id in fresh } }
        return seen(accounts) to if (people.isEmpty()) emptyList() else listOf(News.Joined(people))
    }

    fun ending(accounts: List<Account>, now: Instant): Pair<WatchMemory, List<News>> {
        val (memory, settled) = settled(accounts, now)
        val news = soon(accounts, now).filterNot { (person, _) -> person.primary.id in memory.announced }
        return memory.copy(announced = memory.announced + news.map { (person, end) -> person.primary.id to end.epochSecond }) to
            settled + news.map { (person, end) -> News.Ending(person, end) }
    }

    fun settled(accounts: List<Account>, now: Instant): Pair<WatchMemory, List<News>> {
        val ends = soon(accounts, now).associate { (person, end) -> person.primary.id to end.epochSecond }
        val over = announced.filter { (id, end) -> ends[id] != end }.keys
        return copy(announced = announced - over) to over.map { News.Settled(it) }
    }

    private val Account.made: Long
        get() = createdAt?.epochSecond ?: 0

    private fun soon(accounts: List<Account>, now: Instant): List<Pair<Person, Instant>> =
        Person.group(accounts)
            .filter { it.status(now) == PersonStatus.Expiring }
            .mapNotNull { person -> person.expires?.let { person to it } }
            .filter { (_, end) -> Duration.between(now, end) <= ENDING_SOON }

    fun servers(servers: List<Server>, reachable: Map<Int, Boolean>): Pair<WatchMemory, List<News>> {
        val gone = servers.filter { reachable[it.id] == false }
        val back = down.filter { id -> reachable[id] == true || servers.none { it.id == id } }
        return copy(down = down - back.toSet() + gone.map { it.id }) to
            gone.filterNot { it.id in down }.map { News.ServerDown(it) } + back.map { News.ServerBack(it) }
    }

    companion object {

        val ENDING_SOON: Duration = Duration.ofDays(3)
    }
}
