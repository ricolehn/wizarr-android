package io.github.ricolehn.wizarr.data.net

import android.os.SystemClock
import io.github.ricolehn.wizarr.data.model.CreatedKey
import io.github.ricolehn.wizarr.data.model.LibraryAccess
import io.github.ricolehn.wizarr.data.model.ListedPerson
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.ServerHealth
import io.github.ricolehn.wizarr.data.model.WatchEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

class WebSession(
    client: OkHttpClient,
    private val base: HttpUrl,
    private val cookies: SessionCookies,
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) : WizarrSession {
    private val client = client.newBuilder().cookieJar(cookies).keepSecretsFor(base).build()
    private val csrfLock = Mutex()
    private var csrf: String? = null

    sealed interface SignIn {
        data object Done : SignIn

        data object WrongPassword : SignIn

        data object NeedsPasskey : SignIn

        data object NotAvailable : SignIn

        data object NotSetUp : SignIn
    }

    val hasCookies: Boolean
        get() = !cookies.isEmpty()

    suspend fun signIn(username: String, password: String): SignIn {
        cookies.clear()
        csrf = null
        val page = client.fetch(request("login").build())
        if (page.url.isPage("setup")) return SignIn.NotSetUp
        if (page.url.isPage("admin") || page.url.isPage("home")) return SignIn.Done
        if (page.code == 429) throw ApiFailure.RateLimited(page.retryAfter)
        val form = if (page.ok) WebPages.loginForm(page.body) else null
        form ?: return SignIn.NotAvailable

        var answer = submit(form, username, password, method = "local")

        if (answer == SignIn.WrongPassword && form.ldap) answer = submit(form, username, password, method = "ldap")
        if (answer != SignIn.Done) cookies.clear()
        return answer
    }

    private suspend fun submit(form: WebPages.LoginForm, username: String, password: String, method: String): SignIn {
        val body =
            FormBody.Builder()
                .add("username", username)
                .add("password", password)
                .add("auth_method", method)
                .add("remember", "on")
                .apply { form.csrf?.let { add("csrf_token", it) } }
                .build()
        val result = client.fetch(request("login").post(body).build())
        return when {
            result.code == 429 -> throw ApiFailure.RateLimited(result.retryAfter)
            !result.ok && result.code != 401 -> throw RestApi.failure(result)
            !result.url.isPage("login") -> SignIn.Done
            WebPages.asksForPasskey(result.body) -> SignIn.NeedsPasskey
            else -> SignIn.WrongPassword
        }
    }

    override suspend fun createApiKey(name: String): CreatedKey {
        for (attempt in 1..MAX_KEY_NAMES) {
            val candidate = if (attempt == 1) name else "$name $attempt"
            val result = post("settings/api-keys/create", mapOf("name" to candidate))
            WebPages.newApiKey(result.body)?.let { return CreatedKey(candidate, it) }
            if (!result.ok) throw RestApi.failure(result)
        }
        throw ApiFailure.Unexpected("No API key in the answer")
    }

    suspend fun deleteApiKey(id: Int) {
        val result = post("settings/api-keys/$id/delete", emptyMap())
        if (!result.ok && result.code != 404) throw RestApi.failure(result)
    }

    suspend fun signOut() {
        try {
            post("logout", emptyMap())
        } catch (_: ApiFailure) {

        }
        cookies.clear()
    }

    override suspend fun nowPlaying(): List<NowPlaying> {
        val result = page("now-playing-cards")
        val readAt = elapsedRealtime()
        return reading { WebPages.nowPlaying(result.body, base, readAt) }
    }

    override suspend fun health(): Map<Int, ServerHealth> {
        val result = page("settings/servers/health/all")
        return decode(MapSerializer(String.serializer(), HealthDto.serializer()), result)
            .mapNotNull { (key, dto) -> (dto.serverId ?: key.toIntOrNull())?.let { it to dto.toModel(it) } }
            .toMap()
    }

    override suspend fun people(): Map<Int, ListedPerson> = coroutineScope {
        val first = page("users/table")
        val pages = reading { WebPages.pages(first.body) }.coerceAtMost(MAX_PAGES)
        val gate = Semaphore(3)
        val more = (2..pages).map { async { gate.withPermit { page("users/table", mapOf("page" to it.toString())) } } }.awaitAll()
        reading { (listOf(first) + more).map { WebPages.people(it.body, base) }.fold(emptyMap()) { all, some -> all + some } }
    }

    override suspend fun person(accountId: Int): PersonDetails {
        val result = page("user/$accountId")
        return reading { WebPages.person(result.body, base) }
    }

    override suspend fun libraryAccess(accountId: Int): LibraryAccess =
        decode(UserLibrariesDto.serializer(), page("user/$accountId/libraries")).let { dto ->
            LibraryAccess(dto.libraries.map { it.id to it.name }, dto.accessible.toSet())
        }

    override suspend fun setLibraries(accountId: Int, libraryIds: Set<Int>) {
        val result = post("user/$accountId/libraries", libraryIds.map { "library_ids[]" to it.toString() })
        if (!result.ok) throw RestApi.failure(result)
    }

    override suspend fun setPermission(accountId: Int, permission: Permission, allowed: Boolean) {
        val fields = buildList {
            add("permission_type" to permission.id)
            if (allowed) add("enabled" to "true")
        }
        val result = post("user/$accountId/permissions", fields)
        if (!result.ok) throw RestApi.failure(result)
    }

    override suspend fun history(days: Int): List<WatchEvent> {
        val result = page("activity/export", mapOf("format" to "json", "days" to days.toString()))
        val plays = decode(ListSerializer(PlayDto.serializer()), result)
        return reading { plays.mapNotNull { it.toModel() }.sortedByDescending { it.startedAt } }
    }

    private suspend fun page(path: String, query: Map<String, String> = emptyMap()): HttpResult {
        if (cookies.isEmpty()) throw ApiFailure.SessionEnded()
        val result = client.fetch(request(path, query).header("HX-Request", "true").build())
        return checkSession(result, path)
    }

    private fun checkSession(result: HttpResult, path: String): HttpResult {
        if (result.code == 401 || result.code == 403 || (result.url.isPage("login") && path != "login")) {
            throw ApiFailure.SessionEnded()
        }
        if (!result.ok) throw RestApi.failure(result)
        return result
    }

    private suspend fun post(path: String, fields: Map<String, String>) = post(path, fields.toList())

    private suspend fun post(path: String, fields: List<Pair<String, String>>): HttpResult {
        val first = send(path, fields, token(refresh = false))

        val result =
            if (first.code == 400 && first.headers[REFUSED_HEADER] != null) send(path, fields, token(refresh = true)) else first
        if (result.code == 401 || (result.url.isPage("login") && path != "logout")) throw ApiFailure.SessionEnded()
        return result
    }

    private suspend fun send(path: String, fields: List<Pair<String, String>>, token: String?): HttpResult {
        val body = FormBody.Builder().apply { fields.forEach { (name, value) -> add(name, value) } }.build()
        val request = request(path).post(body).header("HX-Request", "true")
        token?.let { request.header("X-CSRFToken", it) }
        return client.fetch(request.build())
    }

    private suspend fun token(refresh: Boolean): String? =
        csrfLock.withLock {
            if (refresh) csrf = null
            csrf
                ?: run {
                    val result = checkSession(client.fetch(request("admin").build()), "admin")
                    WebPages.csrfToken(result.body).also { csrf = it }
                }
        }

    private fun request(path: String, query: Map<String, String> = emptyMap()): Request.Builder {
        val url = base.newBuilder().addPathSegments(path)
        query.forEach { (name, value) -> url.addQueryParameter(name, value) }

        return Request.Builder()
            .url(url.build())
            .header("Accept-Language", "en")
            .header("Referer", base.toString())
    }

    private suspend fun <T> decode(type: DeserializationStrategy<T>, result: HttpResult): T = reading {
        try {
            WizarrJson.decodeFromString(type, result.body)
        } catch (error: SerializationException) {
            throw ApiFailure.Unexpected("Unreadable answer", error)
        } catch (error: IllegalArgumentException) {
            throw ApiFailure.Unexpected("Unreadable answer", error)
        }
    }

    private fun HttpUrl.isPage(name: String): Boolean =
        pathSegments.filter { it.isNotEmpty() }.drop(base.pathSegments.count { it.isNotEmpty() }).firstOrNull() == name

    private companion object {
        const val REFUSED_HEADER = "X-Wizarr-Request-Error"
        const val MAX_KEY_NAMES = 20

        const val MAX_PAGES = 40
    }
}

@Serializable
private class HealthDto(
    @SerialName("server_id") val serverId: Int? = null,
    @SerialName("server_stats") val server: ServerStatsDto = ServerStatsDto(),
    @SerialName("user_stats") val users: UserStatsDto = UserStatsDto(),
    val error: String? = null,
) {
    fun toModel(id: Int): ServerHealth {

        val version = server.version?.takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
        return ServerHealth(
            serverId = id,
            reachable = error == null && version != null,
            version = version,
            sessions = users.activeSessions ?: 0,
            transcodes = server.transcodes ?: 0,
            people = users.totalUsers,
        )
    }
}

@Serializable
private class ServerStatsDto(val version: String? = null, @SerialName("transcoding_sessions") val transcodes: Int? = null)

@Serializable
private class UserStatsDto(
    @SerialName("active_sessions") val activeSessions: Int? = null,
    @SerialName("total_users") val totalUsers: Int? = null,
)

@Serializable
private class UserLibrariesDto(
    val libraries: List<LibraryDto> = emptyList(),
    @SerialName("accessible_libraries") val accessible: List<String> = emptyList(),
) {
    @Serializable class LibraryDto(val id: Int, val name: String = "")
}
