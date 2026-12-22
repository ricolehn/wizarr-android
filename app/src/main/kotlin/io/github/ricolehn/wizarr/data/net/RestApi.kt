package io.github.ricolehn.wizarr.data.net

import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Admin
import io.github.ricolehn.wizarr.data.model.ApiKey
import io.github.ricolehn.wizarr.data.model.Invite
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.Library
import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.Overview
import io.github.ricolehn.wizarr.data.model.ResetLink
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.model.TopPerson
import io.github.ricolehn.wizarr.data.model.TopTitle
import io.github.ricolehn.wizarr.data.model.Totals
import io.github.ricolehn.wizarr.data.model.parseServerTime
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody

class RestApi(client: OkHttpClient, private val base: HttpUrl, private val apiKey: String) : WizarrApi {
    private val client = client.newBuilder().keepSecretsFor(base).build()

    override suspend fun version(): String = get("version", VersionDto.serializer()).version.orEmpty()

    override suspend fun overview(): Overview =
        get("status", StatusDto.serializer()).let { Overview(it.users, it.invites, it.pending, it.expired) }

    override suspend fun accounts(): List<Account> = get("users", UsersDto.serializer()).users.map { it.toModel() }

    override suspend fun setExpiry(accountId: Int, expires: Instant?): Instant? {
        // Wizarr rejects explicit null; omitting the field clears the expiry.
        val body = buildJsonObject { expires?.let { put("expires", it.toString()) } }
        return parseServerTime(send("PUT", "users/$accountId/update-expiry", body, ExpiryDto.serializer()).newExpiry)
    }

    override suspend fun enable(accountId: Int) {
        val message = send("POST", "users/$accountId/enable", null, MessageDto.serializer()).message
        // Upstream returns HTTP 200 even when the media server rejects the call.
        if (message != null && message.contains("failed", ignoreCase = true)) throw ApiFailure.Refused(200, message)
    }

    override suspend fun disable(accountId: Int) {
        send("POST", "users/$accountId/disable", null, MessageDto.serializer())
    }

    override suspend fun deleteAccount(accountId: Int) {
        send("DELETE", "users/$accountId", null, MessageDto.serializer())
    }

    override suspend fun resetPassword(accountId: Int): ResetLink =
        send("POST", "users/$accountId/reset-password", null, ResetDto.serializer()).let {
            ResetLink(it.code, it.url, parseServerTime(it.expiresAt))
        }

    override suspend fun invites(): List<Invite> =
        get("invitations", InvitesDto.serializer()).invitations.map { it.toModel() }

    override suspend fun createInvite(invite: NewInvite): Invite {
        val body = buildJsonObject {
            putJsonArray("server_ids") { invite.serverIds.forEach { add(JsonPrimitive(it)) } }
            if (invite.libraryIds.isNotEmpty()) {
                putJsonArray("library_ids") { invite.libraryIds.forEach { add(JsonPrimitive(it)) } }
            }
            invite.validDays?.let { put("expires_in_days", it) }
            put("duration", invite.accessDays?.toString() ?: "unlimited")
            put("unlimited", invite.uses is NewInvite.Uses.Unlimited)
            (invite.uses as? NewInvite.Uses.Several)?.let { put("max_people", it.people) }
            invite.guestName.trim().ifEmpty { null }?.let { put("guest_name", it) }
            invite.guestMessage.trim().ifEmpty { null }?.let { put("guest_message", it) }
            invite.label.trim().ifEmpty { null }?.let { put("label", it) }
            put("allow_downloads", invite.allowDownloads)
            put("allow_live_tv", invite.allowLiveTv)
            put("allow_mobile_uploads", invite.allowMobileUploads)
        }
        val created = send("POST", "invitations", body, CreatedInviteDto.serializer()).invitation
        return created.toModel()
    }

    override suspend fun deleteInvite(id: Int) {
        send("DELETE", "invitations/$id", null, MessageDto.serializer())
    }

    override suspend fun servers(): List<Server> = get("servers", ServersDto.serializer()).servers.map { it.toModel() }

    override suspend fun libraries(): List<Library> =
        get("libraries", LibrariesDto.serializer()).libraries.map {
            Library(it.id, it.name, it.serverId, it.serverName, it.enabled)
        }

    override suspend fun apiKeys(): List<ApiKey> =
        get("api-keys", ApiKeysDto.serializer()).apiKeys.map {
            ApiKey(it.id, it.name, parseServerTime(it.createdAt), parseServerTime(it.lastUsedAt))
        }

    override suspend fun deleteApiKey(id: Int) {
        send("DELETE", "api-keys/$id", null, MessageDto.serializer())
    }

    override suspend fun admins(): List<Admin> =
        get("admins", AdminsDto.serializer()).admins.map {
            Admin(it.id, it.username, it.passkeys, parseServerTime(it.created))
        }

    override suspend fun totals(window: Window, username: String?): Totals =
        get("activity/stats", TotalsDto.serializer(), window.query(username = username)).let {
            Totals(
                sessions = it.totalSessions,
                people = it.uniqueUsers,
                watchTime = Duration.ofSeconds(it.totalWatchTimeSeconds),
                averageSession = Duration.ofSeconds(it.avgSessionLengthSeconds),
            )
        }

    override suspend fun topPeople(window: Window, limit: Int): List<TopPerson> =
        get("activity/users", TopPeopleDto.serializer(), window.query(limit)).users.map {
            TopPerson(it.username, it.sessionCount, Duration.ofSeconds(it.totalWatchTimeSeconds))
        }

    override suspend fun topTitles(window: Window, limit: Int, username: String?): List<TopTitle> =
        get("activity/content", TopTitlesDto.serializer(), window.query(limit, username)).content.map {
            TopTitle(it.title, MediaKind.of(it.mediaType), it.playCount, Duration.ofSeconds(it.totalWatchTimeSeconds))
        }

    private fun Window.query(limit: Int? = null, username: String? = null): Map<String, String> = buildMap {
        if (start != null) {
            put("start", start.toString())
            put("end", end.toString())
        } else {
            put("days", "0")
        }
        limit?.let { put("limit", it.toString()) }
        username?.let { put("username", it) }
    }

    private suspend fun <T> get(
        path: String,
        type: DeserializationStrategy<T>,
        query: Map<String, String> = emptyMap(),
    ): T {
        val url = base.newBuilder().addPathSegment("api").addPathSegments(path)
        query.forEach { (name, value) -> url.addQueryParameter(name, value) }
        return decode(client.fetch(request(url.build()).get().build()), type)
    }

    private suspend fun <T> send(
        method: String,
        path: String,
        body: JsonObject?,
        type: DeserializationStrategy<T>,
    ): T {
        val url = base.newBuilder().addPathSegment("api").addPathSegments(path).build()
        val payload: RequestBody? =
            when {
                body != null -> body.toString().toRequestBody(JSON)
                method == "DELETE" -> null
                else -> ByteArray(0).toRequestBody()
            }
        return decode(client.fetch(request(url).method(method, payload).build()), type)
    }

    private fun request(url: HttpUrl) =
        Request.Builder().url(url).header(API_KEY_HEADER, apiKey).header("Accept", "application/json")

    private suspend fun <T> decode(result: HttpResult, type: DeserializationStrategy<T>): T = reading {
        if (!result.ok) throw failure(result)
        try {
            WizarrJson.decodeFromString(type, result.body)
        } catch (error: SerializationException) {
            throw ApiFailure.Unexpected("Unreadable answer", error)
        } catch (error: IllegalArgumentException) {
            throw ApiFailure.Unexpected("Unreadable answer", error)
        }
    }

    companion object {
        private val JSON = "application/json".toMediaType()

        fun failure(result: HttpResult): ApiFailure {
            val reason = errorText(result.body)

            if (result.code == 400 && reason?.contains("CSRF") == true) return ApiFailure.Unauthorized()
            return when (result.code) {
                401 -> ApiFailure.Unauthorized(reason ?: "Unauthorized")
                404 -> ApiFailure.NotFound(reason ?: "Not found")
                429 -> ApiFailure.RateLimited(result.retryAfter)
                in 300..399 -> ApiFailure.Unexpected("Redirected to another page")
                else -> ApiFailure.Refused(result.code, reason)
            }
        }

        private fun errorText(body: String): String? =
            runCatching {
                    val json = WizarrJson.parseToJsonElement(body) as? JsonObject
                    fun field(name: String) = (json?.get(name) as? JsonPrimitive)?.contentOrNull?.ifBlank { null }
                    field("error") ?: field("message")
                }
                .getOrNull()
    }
}

@Serializable private class VersionDto(val version: String? = null)

@Serializable
private class StatusDto(val users: Int = 0, val invites: Int = 0, val pending: Int = 0, val expired: Int = 0)

@Serializable private class MessageDto(val message: String? = null)

@Serializable private class ExpiryDto(@SerialName("new_expiry") val newExpiry: String? = null)

@Serializable
private class ResetDto(val code: String, val url: String, @SerialName("expires_at") val expiresAt: String? = null)

@Serializable private class UsersDto(val users: List<UserDto> = emptyList())

@Serializable
private class UserDto(
    val id: Int,
    val username: String? = null,
    val email: String? = null,
    val server: String? = null,
    @SerialName("server_type") val serverType: String? = null,
    val expires: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
) {
    fun toModel() =
        Account(
            id = id,
            username = username?.ifBlank { null } ?: email?.substringBefore('@') ?: "#$id",

            email = email?.takeIf { '@' in it },
            serverName = server,
            serverType = ServerType.of(serverType),
            expires = parseServerTime(expires),
            createdAt = parseServerTime(createdAt),
        )
}

@Serializable private class InvitesDto(val invitations: List<InviteDto> = emptyList())

@Serializable private class CreatedInviteDto(val invitation: InviteDto)

@Serializable
private class InviteDto(
    val id: Int,
    val code: String,
    val label: String? = null,
    @SerialName("guest_name") val guestName: String? = null,
    @SerialName("guest_message") val guestMessage: String? = null,
    val url: String? = null,
    val status: String? = null,
    val created: String? = null,
    val expires: String? = null,
    @SerialName("used_at") val usedAt: String? = null,
    @SerialName("used_by") val usedBy: String? = null,
    val duration: String? = null,
    val unlimited: Boolean? = null,
    @SerialName("max_people") val maxPeople: Int? = null,
    @SerialName("places_used") val placesUsed: Int? = null,
    @SerialName("specific_libraries") val libraries: List<Int>? = null,
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("server_names") val serverNames: List<String>? = null,
    @SerialName("uses_global_setting") val usesGlobalName: Boolean = false,
) {
    fun toModel() =
        Invite(
            id = id,
            code = code,
            label = label?.ifBlank { null },
            guestName = guestName?.ifBlank { null },
            guestMessage = guestMessage?.ifBlank { null },
            path = url ?: "/j/$code",
            status =
                when (status) {
                    "used" -> InviteStatus.Used
                    "expired" -> InviteStatus.Expired
                    else -> InviteStatus.Pending
                },
            createdAt = parseServerTime(created),
            expires = parseServerTime(expires),
            usedAt = parseServerTime(usedAt),

            usedById = usedBy?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() },
            accessDays = duration?.toIntOrNull(),
            unlimitedUses = unlimited == true,
            maxPeople = maxPeople,
            placesUsed = placesUsed ?: 0,
            libraryIds = libraries.orEmpty(),
            displayName = displayName?.ifBlank { null },
            usesGlobalName = usesGlobalName,
            serverNames = serverNames.orEmpty(),
        )
}

@Serializable private class ServersDto(val servers: List<ServerDto> = emptyList())

@Serializable
private class ServerDto(
    val id: Int,
    val name: String? = null,
    @SerialName("server_type") val serverType: String? = null,
    @SerialName("server_url") val serverUrl: String? = null,
    @SerialName("external_url") val externalUrl: String? = null,
    val verified: Boolean = false,
    @SerialName("allow_downloads") val allowDownloads: Boolean = false,
    @SerialName("allow_live_tv") val allowLiveTv: Boolean = false,
    @SerialName("allow_mobile_uploads") val allowMobileUploads: Boolean = false,
) {
    fun toModel(): Server {
        val type = ServerType.of(serverType)
        return Server(
            id = id,
            name = name?.ifBlank { null } ?: type.label,
            type = type,
            url = serverUrl.orEmpty(),
            externalUrl = externalUrl?.ifBlank { null },
            verified = verified,
            allowDownloads = allowDownloads,
            allowLiveTv = allowLiveTv,
            allowMobileUploads = allowMobileUploads,
        )
    }
}

@Serializable private class LibrariesDto(val libraries: List<LibraryDto> = emptyList())

@Serializable
private class LibraryDto(
    val id: Int,
    val name: String = "",
    @SerialName("server_id") val serverId: Int? = null,
    @SerialName("server_name") val serverName: String? = null,
    val enabled: Boolean = true,
)

@Serializable private class ApiKeysDto(@SerialName("api_keys") val apiKeys: List<ApiKeyDto> = emptyList())

@Serializable
private class ApiKeyDto(
    val id: Int,
    val name: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("last_used_at") val lastUsedAt: String? = null,
)

@Serializable private class AdminsDto(val admins: List<AdminDto> = emptyList())

@Serializable
private class AdminDto(val id: Int, val username: String = "", val passkeys: Int = 0, val created: String? = null)

@Serializable
private class TotalsDto(
    @SerialName("total_sessions") val totalSessions: Int = 0,
    @SerialName("unique_users") val uniqueUsers: Int = 0,
    @SerialName("total_watch_time_seconds") val totalWatchTimeSeconds: Long = 0,
    @SerialName("avg_session_length_seconds") val avgSessionLengthSeconds: Long = 0,
)

@Serializable private class TopPeopleDto(val users: List<TopPersonDto> = emptyList())

@Serializable
private class TopPersonDto(
    val username: String = "",
    @SerialName("session_count") val sessionCount: Int = 0,
    @SerialName("total_watch_time_seconds") val totalWatchTimeSeconds: Long = 0,
)

@Serializable private class TopTitlesDto(val content: List<TopTitleDto> = emptyList())

@Serializable
private class TopTitleDto(
    val title: String = "",
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("play_count") val playCount: Int = 0,
    @SerialName("total_watch_time_seconds") val totalWatchTimeSeconds: Long = 0,
)
