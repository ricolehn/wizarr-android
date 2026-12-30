package io.github.ricolehn.wizarr.data.demo

import android.os.SystemClock
import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.AccountState
import io.github.ricolehn.wizarr.data.model.Admin
import io.github.ricolehn.wizarr.data.model.ApiKey
import io.github.ricolehn.wizarr.data.model.CreatedKey
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.LibraryAccess
import io.github.ricolehn.wizarr.data.model.ListedPerson
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Overview
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.RecentTitle
import io.github.ricolehn.wizarr.data.model.ResetLink
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.model.TopPerson
import io.github.ricolehn.wizarr.data.model.TopTitle
import io.github.ricolehn.wizarr.data.model.Totals
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.net.WizarrApi
import io.github.ricolehn.wizarr.data.net.WizarrSession
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.random.Random
import kotlinx.coroutines.delay

class DemoBackend(
    private val latency: LongRange = 180L..520L,
    private val clock: () -> Instant = Instant::now,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : WizarrApi, WizarrSession {
    private val start = clock().truncatedTo(ChronoUnit.SECONDS)
    private val startedRealtime = elapsedRealtime()
    private val random = Random(7)

    private fun ago(days: Long, hours: Long = 0): Instant = start.minus(Duration.ofDays(days).plusHours(hours))

    private fun ahead(days: Long, hours: Long = 0): Instant = start.plus(Duration.ofDays(days).plusHours(hours))

    private val servers =
        listOf(
            Server(1, "Northlight Cinema", ServerType.Jellyfin, "http://jellyfin:8096", "https://cinema.example.net", allowDownloads = true),
            Server(2, "Cabin", ServerType.Emby, "http://emby:8096"),
            Server(3, "Story Shelf", ServerType.Audiobookshelf, "http://audiobooks:13378"),
        )

    private val libraries =
        listOf("Movies", "TV Shows", "Kids", "Documentaries", "Music").mapIndexed { i, name ->
            Library(i + 1, name, 1, servers[0].name, enabled = true)
        } +
            listOf("Cabin Movies", "Home Videos").mapIndexed { i, name -> Library(i + 6, name, 2, servers[1].name, true) } +
            listOf("Audiobooks", "Podcasts").mapIndexed { i, name -> Library(i + 8, name, 3, servers[2].name, true) }

    private var accounts: List<Account> = run {
        var id = 0
        fun account(name: String, mail: String?, server: Int, joined: Long, expires: Instant? = null, disabled: Boolean = false) =
            Account(
                ++id,
                name,
                mail,
                servers[server - 1].name,
                servers[server - 1].type,
                expires,
                ago(joined, (id * 5L) % 23),
                disabled,
            )
        listOf(
            account("olivia", "olivia@example.com", 1, 33),
            account("noah.b", "noah@example.com", 1, 63, ahead(3, 5)),
            account("mia", "mia@example.com", 1, 210),
            account("theo", "theo@example.com", 1, 180),
            account("grandma-ruth", "ruth@example.com", 1, 320),
            account("samir", "samir@example.com", 1, 0, ahead(30)),
            account("yuki", "yuki@example.com", 1, 95, ahead(41)),
            account("lena", "lena@example.com", 1, 140, ahead(22)),
            account("marco", "marco@example.com", 1, 260, disabled = true),
            account("hugo", "hugo@example.com", 1, 20, ahead(160)),
            account("theo", "theo@example.com", 2, 180),
            account("kai", "kai@example.com", 2, 77, ahead(6, 9)),
            account("sofia.m", "sofia@example.com", 2, 400),
            account("ben", null, 2, 12, ahead(78)),
            account("ada", "ada@example.com", 3, 51),
            account("mia", "mia@example.com", 3, 60),
            account("jonas", "jonas@example.com", 1, 366, ago(2)),
        )
    }

    private var invites: List<Invite> =
        listOf(
            invite(1, "CINEMA", guest = "Paul", label = "Lena’s brother", message = "Movie night is every Friday. See you there!", made = ago(0, 3), ends = ahead(6, 20)),
            invite(2, "K7Q2ZX", label = "Book club", made = ago(2), ends = ahead(1, 6), people = 5, days = 90, on = listOf(1, 2)),
            invite(3, "FAMILY", label = "Family", made = ago(40), ends = null, unlimited = true, on = listOf(1, 2)),
            invite(4, "M4PLE9", label = "Maya from work", made = ago(9), ends = ago(2), days = 30),
            invite(5, "OLIVIA", guest = "Olivia", made = ago(35), ends = ago(28), used = ago(33), by = 1),
            invite(6, "SAMIR7", guest = "Samir", made = ago(1), ends = ahead(6), used = ago(0, 2), by = 6, days = 30),
            invite(7, "WINTER", label = "Winter film club", made = ago(60), ends = ago(30), people = 12, places = 9, days = 90),
        )

    private fun invite(
        id: Int,
        code: String,
        made: Instant,
        ends: Instant?,
        guest: String? = null,
        label: String? = null,
        message: String? = null,
        people: Int? = null,
        places: Int = 0,
        unlimited: Boolean = false,
        days: Int? = null,
        used: Instant? = null,
        by: Int? = null,
        on: List<Int> = listOf(1),
    ) =
        Invite(
            id = id,
            code = code,
            label = label,
            guestName = guest,
            guestMessage = message,
            path = "/j/$code",
            status =
                when {
                    used != null -> InviteStatus.Used
                    ends != null && ends <= start -> InviteStatus.Expired
                    else -> InviteStatus.Pending
                },
            createdAt = made,
            expires = ends,
            usedAt = used,
            usedById = by,
            accessDays = days,
            unlimitedUses = unlimited,
            maxPeople = people,
            placesUsed = places,
            displayName = NAME,
            usesGlobalName = true,
            serverNames = on.map { servers[it - 1].name },
        )

    private class Film(val title: String, val asset: String, val minutes: Int, val kind: MediaKind) {
        val poster = Picture("demo|$asset", Place.Web(poster(asset)))
    }

    private val films =
        listOf(
            Film("The Last Lighthouse", "lighthouse", 118, MediaKind.Movie),
            Film("Harbor Nine", "harbor", 47, MediaKind.Series),
            Film("Midnight at the Orrery", "midnight", 131, MediaKind.Movie),
            Film("Ember & Ash", "ember", 52, MediaKind.Series),
            Film("Paper Satellites", "paper", 104, MediaKind.Movie),
            Film("Northbound", "northbound", 41, MediaKind.Series),
            Film("Copper Season", "copper", 122, MediaKind.Movie),
            Film("Tidal Machines", "tidal", 109, MediaKind.Movie),
            Film("Velvet Static", "velvet", 97, MediaKind.Movie),
            Film("Glass Orchard", "glass", 113, MediaKind.Movie),
            Film("Atlas of Quiet Places", "atlas", 88, MediaKind.Movie),
            Film("Signal Garden", "signal", 101, MediaKind.Movie),
        )

    private class View(val at: Instant, val person: String, val film: Film, val minutes: Int, val device: String)

    private val views: List<View> = run {
        val watchers = listOf("theo" to 9, "olivia" to 8, "lena" to 6, "samir" to 5, "hugo" to 4, "yuki" to 4, "mia" to 3, "kai" to 3, "grandma-ruth" to 2, "sofia.m" to 2, "noah.b" to 1)
        val hat = watchers.flatMap { (name, weight) -> List(weight) { name } }
        val devices = listOf("Living Room TV", "iPad Pro", "Pixel 9", "Chrome", "Fire TV Stick")
        (0L until 365L).flatMap { day ->
            val date = start.minus(Duration.ofDays(day))
            val weekend = date.atZone(java.time.ZoneOffset.UTC).dayOfWeek.value >= 5
            val plays = (if (weekend) 6 else 3) + random.nextInt(4) - (if (day % 11 == 0L) 2 else 0)
            List(plays) {
                val film = films[(random.nextDouble() * random.nextDouble() * films.size).toInt()]
                val watched = (film.minutes * (0.35 + 0.65 * random.nextDouble())).toInt()
                View(date.minusSeconds(random.nextLong(60, 80_000)), hat.random(random), film, watched, devices.random(random))
            }
        }
    }

    private val permissions = mutableMapOf<Int, MutableMap<Permission, Boolean>>()
    private val granted = mutableMapOf(5 to setOf("Movies", "TV Shows"), 7 to setOf("Movies", "Kids"))
    private var keys = listOf(ApiKey(1, "Home dashboard", ago(120), ago(0, 1)), ApiKey(2, KEY_NAME, start, start))
    private var nextInvite = 8

    private suspend fun answer() {
        if (latency.last > 0) delay(latency.random())
    }

    override suspend fun version(): String {
        answer()
        return "2026.12.2"
    }

    override suspend fun overview(): Overview {
        answer()
        return Overview(
            people = accounts.size,
            invites = invites.size,
            pending = invites.count { it.statusAt(clock()) == InviteStatus.Pending },
            expired = invites.count { it.statusAt(clock()) == InviteStatus.Expired },
        )
    }

    override suspend fun accounts(): List<Account> {
        answer()
        return accounts
    }

    override suspend fun setExpiry(accountId: Int, expires: Instant?): Instant? {
        answer()
        return change(accountId) { it.copy(expires = expires) }.expires
    }

    override suspend fun enable(accountId: Int) {
        answer()
        change(accountId) { it.copy(disabled = false) }
    }

    override suspend fun disable(accountId: Int) {
        answer()
        change(accountId) { it.copy(disabled = true) }
    }

    override suspend fun deleteAccount(accountId: Int) {
        answer()
        account(accountId)
        accounts = accounts.filterNot { it.id == accountId }
    }

    override suspend fun resetPassword(accountId: Int): ResetLink {
        answer()
        account(accountId)
        val code = code()
        return ResetLink(code, "/reset/$code", clock().plus(Duration.ofHours(24)))
    }

    override suspend fun invites(): List<Invite> {
        answer()
        return invites.map { it.copy(status = it.statusAt(clock())) }
    }

    override suspend fun createInvite(invite: NewInvite): Invite {
        answer()
        val chosen = servers.filter { it.id in invite.serverIds }
        if (chosen.isEmpty()) throw ApiFailure.Refused(400, "Choose at least one server")
        val now = clock().truncatedTo(ChronoUnit.SECONDS)
        val uses = invite.uses
        return Invite(
                id = nextInvite++,
                code = code(),
                label = invite.label.ifBlank { null },
                guestName = invite.guestName.ifBlank { null },
                guestMessage = invite.guestMessage.ifBlank { null },
                path = "",
                status = InviteStatus.Pending,
                createdAt = now,
                expires = invite.validDays?.let { now.plus(Duration.ofDays(it.toLong())) },
                accessDays = invite.accessDays,
                unlimitedUses = uses is NewInvite.Uses.Unlimited,
                maxPeople = (uses as? NewInvite.Uses.Several)?.people,
                libraryIds = invite.libraryIds,
                displayName = NAME,
                usesGlobalName = true,
                serverNames = chosen.map { it.name },
            )
            .let { it.copy(path = "/j/${it.code}") }
            .also { invites = listOf(it) + invites }
    }

    override suspend fun deleteInvite(id: Int) {
        answer()
        invites = invites.filterNot { it.id == id }
    }

    override suspend fun servers(): List<Server> {
        answer()
        return servers
    }

    override suspend fun libraries(): List<Library> {
        answer()
        return libraries
    }

    override suspend fun apiKeys(): List<ApiKey> {
        answer()
        return keys
    }

    override suspend fun deleteApiKey(id: Int) {
        answer()
        keys = keys.filterNot { it.id == id }
    }

    override suspend fun createApiKey(name: String): CreatedKey {
        answer()
        keys = keys + ApiKey((keys.maxOfOrNull { it.id } ?: 0) + 1, name, clock())
        val letters = ('a'..'z') + ('A'..'Z') + ('0'..'9')
        return CreatedKey(name, "demo-" + (1..38).map { letters.random() }.joinToString(""))
    }

    override suspend fun admins(): List<Admin> {
        answer()
        return listOf(Admin(1, "alex", 1, ago(420)), Admin(2, "robin", 0, ago(96)))
    }

    private fun inside(window: Window, username: String? = null) =
        views.filter { view ->
            (window.start == null || view.at >= window.start) &&
                view.at < window.end &&
                (username == null || view.person == username)
        }

    override suspend fun totals(window: Window, username: String?): Totals {
        answer()
        val seen = inside(window, username)
        val minutes = seen.sumOf { it.minutes.toLong() }
        return Totals(
            sessions = seen.size,
            people = seen.distinctBy { it.person }.size,
            watchTime = Duration.ofMinutes(minutes),
            averageSession = if (seen.isEmpty()) Duration.ZERO else Duration.ofMinutes(minutes / seen.size),
        )
    }

    override suspend fun topPeople(window: Window, limit: Int): List<TopPerson> {
        answer()
        return inside(window)
            .groupBy { it.person }
            .map { (name, seen) -> TopPerson(name, seen.size, Duration.ofMinutes(seen.sumOf { it.minutes.toLong() })) }
            .sortedByDescending { it.watchTime }
            .take(limit)
    }

    override suspend fun topTitles(window: Window, limit: Int, username: String?): List<TopTitle> {
        answer()
        return inside(window, username)
            .groupBy { it.film }
            .map { (film, seen) ->
                TopTitle(film.title, film.kind, seen.size, Duration.ofMinutes(seen.sumOf { it.minutes.toLong() }), film.poster)
            }
            .sortedByDescending { it.plays }
            .take(limit)
    }

    override suspend fun nowPlaying(): List<NowPlaying> {
        answer()
        val now = elapsedRealtime()
        val since = now - startedRealtime
        fun playing(index: Int, title: String?, person: String, details: PlayDetails, state: PlayState, method: PlayMethod, from: Double, server: Server): NowPlaying {
            val film = films[index]
            val duration = film.minutes * 60_000L
            val moved = if (state == PlayState.Playing) since else 0
            return NowPlaying(
                id = "demo-$index",
                title = title ?: film.title,
                person = person,
                device = "${details.app} · ${details.device}",
                state = state,
                method = method,
                positionMs = ((duration * from).toLong() + moved) % duration,
                durationMs = duration,
                poster = film.poster,
                square = false,
                serverType = server.type,
                readAt = now,
                session = "demo-$index",
                server = server.name,
                details = details,
            )
        }
        val (cinema, cabin) = servers
        return listOf(
            playing(0, null, "olivia", sent(PlayMethod.Direct, "Jellyfin Android TV", "Living Room TV"), PlayState.Playing, PlayMethod.Direct, 0.38, cinema),
            playing(3, "Ember & Ash · S2 E4", "kai", sent(PlayMethod.Transcode, "Emby Web", "Chrome").copy(speed = "8.2x"), PlayState.Playing, PlayMethod.Transcode, 0.61, cabin),
            playing(2, null, "mia", sent(PlayMethod.Remux, "Swiftfin", "iPad Pro"), PlayState.Paused, PlayMethod.Remux, 0.73, cinema),
        )
    }

    private fun sent(method: PlayMethod, app: String, device: String): PlayDetails =
        when (method) {
            PlayMethod.Direct -> PlayDetails(app, device = device, quality = "4K HEVC HDR10", video = "hevc", audio = "eac3", container = "mkv")
            PlayMethod.Remux -> PlayDetails(app, device = device, quality = "1080p HEVC SDR", video = "hevc", audio = "aac", container = "mp4")
            PlayMethod.Transcode -> PlayDetails(app, device = device, video = "h264", audio = "aac", container = "ts")
        }

    override suspend fun health(): Map<Int, ServerHealth> {
        answer()
        return mapOf(
            1 to ServerHealth(1, reachable = true, version = "10.11.6", sessions = 2, transcodes = 0, people = 11),
            2 to ServerHealth(2, reachable = true, version = "4.9.1.80", sessions = 1, transcodes = 1, people = 4),
            3 to ServerHealth(3, reachable = false),
        )
    }

    override suspend fun people(): Map<Int, ListedPerson> =
        accounts.associate { account ->
            val photo = if (account.username in FACES) "file:///android_asset/demo/people/${account.username}.webp" else null
            account.id to ListedPerson(NICKNAMES[account.username] ?: account.username, account.disabled == true, photo)
        }

    override suspend fun person(accountId: Int): PersonDetails {
        answer()
        val person = account(accountId)
        val members = accounts.filter { it.id == accountId || (it.email != null && it.email == person.email) }
        return PersonDetails(
            accounts =
                members.associate { member ->
                    member.id to AccountState(member.disabled == true, permissionsOf(member).toMap())
                },
            recent =
                views
                    .filter { view -> members.any { it.username == view.person } }
                    .distinctBy { it.film }
                    .take(6)
                    .map { RecentTitle(it.film.title, it.film.poster, square = false) },
        )
    }

    override suspend fun libraryAccess(accountId: Int): LibraryAccess {
        answer()
        val server = servers.first { it.name == account(accountId).serverName }
        return LibraryAccess(
            libraries.filter { it.serverId == server.id }.map { it.id to it.name },
            granted[accountId].orEmpty(),
        )
    }

    override suspend fun setLibraries(accountId: Int, libraryIds: Set<Int>) {
        answer()
        granted[accountId] = libraries.filter { it.id in libraryIds }.map { it.name }.toSet()
    }

    override suspend fun setPermission(accountId: Int, permission: Permission, allowed: Boolean) {
        answer()
        permissionsOf(account(accountId))[permission] = allowed
    }

    override suspend fun history(days: Int): List<WatchEvent> {
        answer()
        val since = clock().minus(Duration.ofDays(days.toLong()))
        return views
            .filter { days == 0 || it.at >= since }
            .sortedByDescending { it.at }
            .mapIndexed { i, view ->
                val server = accounts.firstOrNull { it.username == view.person }?.let { person -> servers.firstOrNull { it.name == person.serverName } }
                val method = METHODS[view.minutes % METHODS.size]
                WatchEvent(
                    i.toLong(),
                    view.film.title,
                    view.film.kind,
                    view.person,
                    view.at,
                    Duration.ofMinutes(view.minutes.toLong()),
                    view.device,
                    active = false,
                    poster = view.film.poster,
                    serverId = server?.id,
                    method = method,
                    details = sent(method, "${server?.type?.label ?: "Jellyfin"} ${APPS.getValue(view.device)}", view.device),
                )
            }
    }

    private fun permissionsOf(account: Account) =
        permissions.getOrPut(account.id) {
            val downloads = Permission.Downloads to (account.id % 2 == 1)
            if (account.serverType == ServerType.Audiobookshelf) mutableMapOf(downloads)
            else mutableMapOf(downloads, Permission.LiveTv to false)
        }

    private fun account(id: Int) = accounts.firstOrNull { it.id == id } ?: throw ApiFailure.NotFound("User not found")

    private fun change(id: Int, change: (Account) -> Account): Account {
        val next = change(account(id))
        accounts = accounts.map { if (it.id == id) next else it }
        return next
    }

    private fun code(): String = buildString { repeat(6) { append(ALPHABET.random(random)) } }

    companion object {
        const val NAME = "Northlight"

        const val KEY_NAME = "Wizarr for Android"

        const val URL = "https://wizarr.example.com/"
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        private val METHODS = listOf(PlayMethod.Direct, PlayMethod.Direct, PlayMethod.Transcode, PlayMethod.Remux)

        private val APPS = mapOf("Living Room TV" to "Android TV", "iPad Pro" to "iOS", "Pixel 9" to "Android", "Chrome" to "Web", "Fire TV Stick" to "Android TV")

        private val FACES = setOf("olivia", "mia", "theo", "grandma-ruth", "yuki", "lena", "hugo", "kai", "sofia.m")

        private val NICKNAMES = mapOf("grandma-ruth" to "Grandma Ruth", "sofia.m" to "Sofia", "noah.b" to "Noah")

        private fun poster(asset: String) = "file:///android_asset/demo/$asset.webp"

        val posters: List<String> =
            listOf("lighthouse", "midnight", "harbor", "paper", "ember", "glass", "northbound", "velvet", "copper", "atlas", "tidal", "signal")
                .map(::poster)
    }
}
