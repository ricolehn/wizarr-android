package io.github.ricolehn.wizarr.data.model

import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
enum class ServerType(
    val id: String,
    val label: String,
    val disableDeletes: Boolean = false,
    val passwordReset: Boolean = false,
    val permissions: Boolean = false,

    val invitePermissions: Set<Permission> = emptySet(),
    val openPictures: Boolean = false,
) {
    Plex("plex", "Plex", disableDeletes = true, permissions = true, invitePermissions = Permission.entries.toSet()),
    Jellyfin(
        "jellyfin",
        "Jellyfin",
        passwordReset = true,
        permissions = true,
        invitePermissions = setOf(Permission.Downloads, Permission.LiveTv),
        openPictures = true,
    ),
    Emby("emby", "Emby", permissions = true, invitePermissions = Permission.entries.toSet(), openPictures = true),
    Audiobookshelf("audiobookshelf", "Audiobookshelf", permissions = true, invitePermissions = setOf(Permission.Downloads), openPictures = true),
    Komga("komga", "Komga", invitePermissions = setOf(Permission.Downloads)),
    Kavita("kavita", "Kavita"),
    Romm("romm", "RomM", openPictures = true),
    Navidrome("navidrome", "Navidrome", disableDeletes = true),
    Drop("drop", "Drop", disableDeletes = true),
    CalibreWeb(
        "cwng",
        "Calibre-Web NextGen",
        disableDeletes = true,
        passwordReset = true,
        permissions = true,
        invitePermissions = setOf(Permission.Downloads),
    ),
    Other("", "Media server");

    companion object {
        fun of(id: String?): ServerType = entries.firstOrNull { it.id == id?.lowercase() } ?: Other
    }
}

@Serializable
data class Server(
    val id: Int,
    val name: String,
    val type: ServerType,
    val url: String,
    val externalUrl: String? = null,
    val verified: Boolean = true,
    val allowDownloads: Boolean = false,
    val allowLiveTv: Boolean = false,
    val allowMobileUploads: Boolean = false,
)

@Serializable
data class Library(val id: Int, val name: String, val serverId: Int?, val serverName: String?, val enabled: Boolean)

@Serializable
data class Account(
    val id: Int,
    val username: String,
    val email: String? = null,
    val serverName: String? = null,
    val serverType: ServerType = ServerType.Other,
    @Serializable(InstantSerializer::class) val expires: Instant? = null,
    @Serializable(InstantSerializer::class) val createdAt: Instant? = null,

    val disabled: Boolean? = null,

    val photo: String? = null,

    val nickname: String? = null,
)

data class Person(val key: String, val accounts: List<Account>) {
    val primary: Account = accounts.minBy { it.id }
    val name: String = accounts.firstNotNullOfOrNull { it.nickname } ?: primary.username
    val email: String? = accounts.firstNotNullOfOrNull { it.email }
    val servers: List<Pair<String?, ServerType>> = accounts.map { it.serverName to it.serverType }.distinct()
    val joined: Instant? = accounts.mapNotNull { it.createdAt }.minOrNull()

    val expires: Instant? = accounts.mapNotNull { it.expires }.minOrNull()

    val photo: Picture? =
        accounts
            .mapNotNull { account ->
                when {
                    account.photo != null -> Picture("photo|${account.photo}", Place.Web(account.photo))
                    account.serverType == ServerType.Jellyfin || account.serverType == ServerType.Emby ->

                        Picture("photo|${account.id}|${account.username}|${account.serverName}", Place.FaceOf(account.id))
                    else -> null
                }
            }
            .sortedBy { it.places.first() is Place.FaceOf }
            .let { all -> all.firstOrNull()?.copy(places = all.flatMap { it.places }) }

    fun status(now: Instant): PersonStatus =
        when {
            accounts.all { it.disabled == true } -> PersonStatus.Disabled
            expires == null -> PersonStatus.Active
            !expires.isAfter(now) -> PersonStatus.Expired
            Duration.between(now, expires) <= EXPIRING_SOON -> PersonStatus.Expiring
            else -> PersonStatus.Active
        }

    companion object {
        val EXPIRING_SOON: Duration = Duration.ofDays(7)

        fun group(accounts: List<Account>): List<Person> =
            accounts
                .groupBy { account ->
                    account.email?.trim()?.lowercase()?.takeIf { '@' in it } ?: "account:${account.id}"
                }
                .map { (key, members) -> Person(key, members.sortedBy { it.id }) }
                .sortedBy { it.name.lowercase() }
    }
}

enum class PersonStatus { Active, Expiring, Expired, Disabled }

@Serializable enum class InviteStatus { Pending, Used, Expired }

@Serializable
data class Invite(
    val id: Int,
    val code: String,
    val label: String? = null,
    val guestName: String? = null,
    val guestMessage: String? = null,

    val path: String,
    val status: InviteStatus,
    @Serializable(InstantSerializer::class) val createdAt: Instant? = null,
    @Serializable(InstantSerializer::class) val expires: Instant? = null,
    @Serializable(InstantSerializer::class) val usedAt: Instant? = null,
    val usedById: Int? = null,

    val accessDays: Int? = null,
    val unlimitedUses: Boolean = false,
    val maxPeople: Int? = null,
    val placesUsed: Int = 0,

    val libraryIds: List<Int> = emptyList(),
    val displayName: String? = null,

    val usesGlobalName: Boolean = false,
    val serverNames: List<String> = emptyList(),
) {
    val title: String
        get() = guestName?.ifBlank { null } ?: label?.ifBlank { null } ?: code

    val admits: Int?
        get() = if (unlimitedUses) null else maxPeople ?: 1

    fun statusAt(now: Instant): InviteStatus =
        if (status == InviteStatus.Pending && expires != null && !expires.isAfter(now)) InviteStatus.Expired else status
}

data class NewInvite(
    val serverIds: List<Int>,
    val libraryIds: List<Int> = emptyList(),
    val validDays: Int? = 7,
    val accessDays: Int? = null,
    val uses: Uses = Uses.Once,
    val guestName: String = "",
    val guestMessage: String = "",
    val label: String = "",
    val allowDownloads: Boolean = false,
    val allowLiveTv: Boolean = false,
    val allowMobileUploads: Boolean = false,
) {
    sealed interface Uses {
        data object Once : Uses

        data class Several(val people: Int) : Uses

        data object Unlimited : Uses
    }
}

@Serializable data class Overview(val people: Int, val invites: Int, val pending: Int, val expired: Int)

data class ResetLink(val code: String, val path: String, val expires: Instant?)

@Serializable
data class ApiKey(
    val id: Int,
    val name: String,
    @Serializable(InstantSerializer::class) val createdAt: Instant? = null,
    @Serializable(InstantSerializer::class) val lastUsedAt: Instant? = null,
)

class CreatedKey(val name: String, val value: String)

@Serializable
data class Admin(
    val id: Int,
    val username: String,
    val passkeys: Int = 0,
    @Serializable(InstantSerializer::class) val createdAt: Instant? = null,
)

enum class PlayState { Playing, Paused, Buffering, Stopped }

enum class PlayMethod { Direct, Remux, Transcode }

@Serializable
data class PlayDetails(
    val app: String? = null,
    val version: String? = null,
    val device: String? = null,
    val platform: String? = null,
    val address: String? = null,
    val quality: String? = null,
    val video: String? = null,
    val audio: String? = null,
    val container: String? = null,
    val speed: String? = null,
)

data class NowPlaying(
    val id: String,
    val title: String,
    val person: String?,
    val device: String?,
    val state: PlayState,
    val method: PlayMethod?,
    val positionMs: Long,
    val durationMs: Long,
    val poster: Picture?,
    val square: Boolean,
    val serverType: ServerType,

    val readAt: Long,

    val session: String? = null,
    val server: String? = null,
    val details: PlayDetails = PlayDetails(),
) {
    fun positionAt(elapsedRealtime: Long): Long {
        val moved = if (state == PlayState.Playing) (elapsedRealtime - readAt).coerceAtLeast(0) else 0
        return (positionMs + moved).coerceIn(0, durationMs.coerceAtLeast(0))
    }
}

@Serializable
data class ServerHealth(
    val serverId: Int,
    val reachable: Boolean,
    val version: String? = null,
    val sessions: Int = 0,
    val transcodes: Int = 0,
    val people: Int? = null,
)

data class Totals(val sessions: Int, val people: Int, val watchTime: Duration, val averageSession: Duration)

data class TopPerson(val username: String, val sessions: Int, val watchTime: Duration)

data class TopTitle(val title: String, val kind: MediaKind, val plays: Int, val watchTime: Duration, val poster: Picture? = null)

enum class MediaKind {
    Movie,
    Series,
    Music,
    Book,
    Other;

    companion object {
        fun of(raw: String?): MediaKind =
            when (raw?.lowercase()) {
                "movie", "film" -> Movie
                "series", "episode", "show", "tv" -> Series
                "track", "music", "album", "song", "audio" -> Music
                "book", "audiobook", "podcast", "chapter", "comic" -> Book
                else -> Other
            }
    }
}

data class ListedPerson(val name: String?, val disabled: Boolean, val photo: String?)

data class PersonDetails(val accounts: Map<Int, AccountState>, val recent: List<RecentTitle>)

data class AccountState(val disabled: Boolean, val permissions: Map<Permission, Boolean>)

data class RecentTitle(val title: String, val poster: Picture?, val square: Boolean)

data class LibraryAccess(val libraries: List<Pair<Int, String>>, val granted: Set<String>) {
    val grantedIds: Set<Int>
        get() = if (granted.isEmpty()) libraries.map { it.first }.toSet() else libraries.filter { it.second in granted }.map { it.first }.toSet()
}

enum class Permission(val id: String) {
    Downloads("allow_downloads"),
    LiveTv("allow_live_tv"),
    CameraUpload("allow_camera_upload"),
}

@Serializable
data class WatchEvent(
    val id: Long,
    val title: String,
    val kind: MediaKind,
    val person: String,
    @Serializable(InstantSerializer::class) val startedAt: Instant,
    @Serializable(DurationSerializer::class) val watched: Duration?,
    val device: String?,
    val active: Boolean,

    val counted: String = title,
    val poster: Picture? = null,

    val accountId: Int? = null,
    val viewer: Viewer? = null,

    val session: String? = null,
    val serverId: Int? = null,
    val method: PlayMethod? = null,
    val details: PlayDetails = PlayDetails(),
) {
    fun among(streams: List<NowPlaying>): NowPlaying? =
        if (!active || session == null) null else streams.firstOrNull { it.session == session && isAbout(it.title) }

    private fun isAbout(playing: String): Boolean {
        val there = Episode.of(playing) ?: return playing == counted
        val here = Episode.of(title) ?: return there.show == counted
        return there.show == here.show && there.season == here.season && there.number == here.number
    }
}

@Serializable data class Viewer(val serverId: Int, val userId: String)
