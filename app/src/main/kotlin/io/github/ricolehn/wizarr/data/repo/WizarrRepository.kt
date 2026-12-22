package io.github.ricolehn.wizarr.data.repo

import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.ResetLink
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.model.Totals
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.net.WizarrApi
import io.github.ricolehn.wizarr.data.net.WizarrSession
import io.github.ricolehn.wizarr.data.pictures.PictureLoader
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

data class Week(val now: Totals, val before: Totals)

class WizarrRepository(
    val api: WizarrApi,

    private val webSession: WizarrSession?,

    val baseUrl: HttpUrl?,

    val scope: CoroutineScope,
    snapshot: Snapshot? = null,
    private val cache: SnapshotCache? = null,
    val clock: () -> Instant = Instant::now,

    client: OkHttpClient = OkHttpClient(),

    val networks: StateFlow<Int> = MutableStateFlow(0),
) {
    enum class Access {
        Ok,

        KeyRejected,
    }

    enum class Live {
        On,

        NeverSignedIn,

        Ended,
    }

    private val saves = MutableStateFlow(0)

    private val hidden = MutableStateFlow(emptySet<String>())

    private val undecided = MutableStateFlow(emptyMap<String, Invite>())

    private val accessState = MutableStateFlow(Access.Ok)
    val access: StateFlow<Access> = accessState.asStateFlow()

    private val liveState = MutableStateFlow(if (webSession == null) Live.NeverSignedIn else Live.On)
    val live: StateFlow<Live> = liveState.asStateFlow()

    val connected: Boolean
        get() = scope.isActive

    val session: WizarrSession?
        get() = webSession.takeIf { liveState.value == Live.On }

    val accounts = Feed(scope, clock, snapshot?.accounts, { save() }) { rest { loadAccounts() } }
    val invites = Feed(scope, clock, snapshot?.invites, { save() }) { rest { loadInvites() } }
    val servers = Feed(scope, clock, snapshot?.servers, { save() }) { rest { api.servers() } }
    val libraries = Feed(scope, clock, snapshot?.libraries, { save() }) { rest { api.libraries() } }

    val week =
        Feed(scope, clock) {
            rest {
                coroutineScope {
                    val end = clock()
                    val middle = end.minus(WEEK)
                    val now = async { api.totals(Window(middle, end)) }
                    val before = async { api.totals(Window(middle.minus(WEEK), middle)) }
                    Week(now.await(), before.await())
                }
            }
        }

    val nowPlaying: Feed<List<NowPlaying>> = Feed(scope, clock) { web { nowPlaying() } ?: emptyList() }
    val health: Feed<Map<Int, ServerHealth>> = Feed(scope, clock) { web { health() } ?: emptyMap() }

    val version: Feed<String> = Feed(scope, clock) { rest { api.version() } }

    val pictures =
        PictureLoader(
            client,
            scope,
            servers = {
                if (servers.state.value.value == null) servers.refresh()
                servers.state.value.value
            },
            history = ::history,
            page = { accountId -> web { person(accountId) } },
            clock = clock,
        )

    val people: Flow<Load<List<Person>>> =
        accounts.state.map { load -> load.map(Person::group) }.distinctUntilChanged()

    val displayName: StateFlow<String?> =
        invites.state.map { it.value.globalName() }.stateIn(scope, SharingStarted.Eagerly, invites.state.value.value.globalName())

    suspend fun refreshAll(): ApiFailure? = coroutineScope {
        val results =
            listOf(
                async { accounts.refresh() },
                async { invites.refresh() },
                async { servers.refresh() },
                async { libraries.refresh() },
                async { week.refresh() },
                async { if (session != null) health.refresh() else null },
                async { if (session != null) nowPlaying.refresh() else null },
            )
        results.map { it.await() }.take(5).firstOrNull { it != null }
    }

    suspend fun extendAccess(account: Account, days: Int): Instant {
        val expires = later(account.expires, days)
        setExpiry(account, expires)
        return expires
    }

    suspend fun extendEnding(person: Person, days: Int): Instant? {
        val first = person.expires ?: return null
        val expires = later(first, days)
        person.accounts.filter { it.expires?.isBefore(expires) == true }.forEach { setExpiry(it, expires) }
        return expires
    }

    private fun later(end: Instant?, days: Int): Instant {
        val now = clock()
        val from = end?.takeIf { it.isAfter(now) } ?: now
        return from.plus(Duration.ofDays(days.toLong())).truncatedTo(ChronoUnit.SECONDS)
    }

    suspend fun setExpiry(account: Account, expires: Instant?) {
        val result = rest { api.setExpiry(account.id, expires) }
        accounts.edit { list -> list.replace(account.id) { it.copy(expires = result) } }
    }

    suspend fun setDisabled(account: Account, disabled: Boolean) {
        rest { if (disabled) api.disable(account.id) else api.enable(account.id) }
        accounts.edit { list ->
            if (disabled && account.serverType.disableDeletes) list.filterNot { it.id == account.id }
            else list.replace(account.id) { it.copy(disabled = disabled) }
        }
    }

    suspend fun deleteAccount(account: Account) {
        rest {

            val there = api.accounts().firstOrNull { it.id == account.id }
            if (there != null) {
                if (there.username != account.username || there.serverName != account.serverName) throw ApiFailure.NotFound("Another account")
                try {
                    api.deleteAccount(account.id)
                } catch (_: ApiFailure.NotFound) {

                }
            }
        }
        accounts.edit { list -> list.filterNot { it.id == account.id } }
    }

    suspend fun resetPassword(account: Account): ResetLink = rest { api.resetPassword(account.id) }

    suspend fun createInvite(invite: NewInvite): Invite {
        val created = rest { api.createInvite(invite) }

        val global = invites.state.value.value.globalName()
        val names = servers.state.value.value?.filter { it.id in invite.serverIds }?.map { it.name }.orEmpty()
        val complete =
            created.copy(
                createdAt = created.createdAt ?: clock().truncatedTo(ChronoUnit.SECONDS),
                libraryIds = created.libraryIds.ifEmpty { invite.libraryIds },
                serverNames = names.ifEmpty { created.serverNames },
                displayName = global ?: names.joinToString(", ").ifBlank { null } ?: created.displayName,
                usesGlobalName = global != null || created.usesGlobalName,
            )
        invites.edit { list -> (list.filterNot { it.id == complete.id } + complete).sortedForList() }
        return complete
    }

    fun hideInvite(invite: Invite) {
        undecided.update { it + (invite.code to invite) }
        hide(invite)
    }

    private fun hide(invite: Invite) {
        hidden.update { it + invite.code }
        invites.edit { list -> list.filterNot { it.code == invite.code } }
    }

    fun restoreInvite(invite: Invite) {
        undecided.update { it - invite.code }
        hidden.update { it - invite.code }
        invites.edit { list -> (list.filterNot { it.code == invite.code } + invite).sortedForList() }
    }

    suspend fun settle(invite: Invite) {
        if (invite.code in undecided.getAndUpdate { it - invite.code }) deleteInvite(invite)
    }

    suspend fun settle() {
        undecided.value.values.forEach { invite ->
            try {
                settle(invite)
            } catch (_: ApiFailure) {

            }
        }
    }

    suspend fun deleteInvite(invite: Invite) {
        rest {

            if (api.invites().any { it.id == invite.id && it.code == invite.code }) {
                try {
                    api.deleteInvite(invite.id)
                } catch (_: ApiFailure.NotFound) {

                }
            }
        }
        hide(invite)
    }

    suspend fun <T> rest(call: suspend () -> T): T =
        try {
            call().also { accessState.value = Access.Ok }
        } catch (failure: ApiFailure.Unauthorized) {
            accessState.value = Access.KeyRejected
            throw failure
        }

    suspend fun <T> web(call: suspend WizarrSession.() -> T): T? {
        val session = session ?: return null
        return try {
            session.call()
        } catch (_: ApiFailure.SessionEnded) {
            liveState.value = Live.Ended
            null
        }
    }

    suspend fun history(days: Int): List<WatchEvent>? = web { history(days) }?.also { pictures.learn(days, it) }

    private suspend fun loadAccounts(): List<Account> = coroutineScope {
        val listed = async {
            try {
                web { people() }
            } catch (_: ApiFailure) {
                null
            }
        }
        val known = accounts.state.value.value.orEmpty().associateBy { it.id }
        api.accounts().map { account ->
            val before = known[account.id]

            val row = listed.await()?.get(account.id)
            if (row == null) account.copy(disabled = before?.disabled, photo = before?.photo, nickname = before?.nickname)
            else account.copy(disabled = row.disabled, photo = row.photo, nickname = row.name.takeUnless { it == account.username })
        }
    }

    init {
        scope.launch { networks.drop(1).collect { pictures.reset() } }
        if (cache != null && baseUrl != null) {
            scope.launch {
                saves.collect { count ->
                    if (count == 0) return@collect
                    delay(500)
                    cache.write(
                        Snapshot(
                            origin = baseUrl.toString(),
                            accounts = accounts.state.value.value,
                            invites = invites.state.value.value,
                            servers = servers.state.value.value,
                            libraries = libraries.state.value.value,
                        )
                    )
                }
            }
        }
    }

    private fun save() = saves.update { it + 1 }

    private suspend fun loadInvites(): List<Invite> {
        val list = api.invites()
        val known = invites.state.value.value.orEmpty().associate { it.code to it.libraryIds }
        return list
            .filterNot { it.code in hidden.value }
            .map { if (it.libraryIds.isEmpty()) it.copy(libraryIds = known[it.code].orEmpty()) else it }
            .sortedForList()
    }

    companion object {
        val NOW_PLAYING_INTERVAL: Duration = Duration.ofSeconds(10)
        val HEALTH_INTERVAL: Duration = Duration.ofSeconds(45)
        val LIST_INTERVAL: Duration = Duration.ofSeconds(60)
        val WEEK_INTERVAL: Duration = Duration.ofMinutes(5)
        private val WEEK: Duration = Duration.ofDays(7)
    }
}

private fun List<Account>.replace(id: Int, change: (Account) -> Account) = map { if (it.id == id) change(it) else it }

private fun List<Invite>?.globalName() = this?.firstNotNullOfOrNull { invite -> invite.displayName.takeIf { invite.usesGlobalName } }

private fun List<Invite>.sortedForList() =
    sortedWith(compareByDescending<Invite> { it.createdAt ?: Instant.EPOCH }.thenByDescending { it.id })
