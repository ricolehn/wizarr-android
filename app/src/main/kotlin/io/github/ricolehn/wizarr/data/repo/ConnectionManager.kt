package io.github.ricolehn.wizarr.data.repo

import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.RestApi
import io.github.ricolehn.wizarr.data.net.SessionCookies
import io.github.ricolehn.wizarr.data.net.WebSession
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.data.store.ConnectionStore
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient

class ConnectionManager(
    private val client: OkHttpClient,
    private val store: ConnectionStore,
    private val cache: SnapshotCache,
    private val scope: CoroutineScope,

    private val keyName: String,

    private val onForget: suspend () -> Unit = {},

    private val networks: StateFlow<Int> = MutableStateFlow(0),
    private val demo: () -> DemoBackend = { DemoBackend() },
) {
    sealed interface State {
        data object Loading : State

        data object SignedOut : State

        class Ready(val connection: Connection, val repository: WizarrRepository) : State
    }

    sealed interface Result {
        data object Done : Result

        data object WrongPassword : Result

        data object WrongKey : Result

        data object NeedsPasskey : Result

        data object NoPasswordSignIn : Result

        data object NotSetUp : Result

        class Failed(val failure: ApiFailure) : Result
    }

    private val current = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = current.asStateFlow()

    private val lock = Mutex()
    private var connectionScope: CoroutineScope? = null

    suspend fun start() =
        lock.withLock {
            if (current.value != State.Loading) return@withLock

            open(try { store.load() } catch (_: IOException) { Connection.None })
        }

    suspend fun signInWithPassword(base: HttpUrl, username: String, password: String): Result = attempt {
        var stored: List<SessionCookies.Stored> = emptyList()
        val session = WebSession(client, base, SessionCookies { stored = it })
        when (session.signIn(username, password)) {
            WebSession.SignIn.WrongPassword -> Result.WrongPassword
            WebSession.SignIn.NeedsPasskey -> Result.NeedsPasskey
            WebSession.SignIn.NotAvailable -> Result.NoPasswordSignIn
            WebSession.SignIn.NotSetUp -> Result.NotSetUp
            WebSession.SignIn.Done -> {

                val previous = (current.value as? State.Ready)?.connection as? Connection.Server
                val reusable = previous?.takeIf { it.url == base.toString() && worksWith(base, it.apiKey) }

                withContext(NonCancellable) {
                    val connection =
                        reusable
                            ?: session.createApiKey(keyName).let { key ->
                                Connection.Server(base.toString(), key.value, ownsKey = true, keyName = key.name)
                            }
                    connect(connection.copy(cookies = stored, username = username))
                    Result.Done
                }
            }
        }
    }

    suspend fun signInWithKey(base: HttpUrl, apiKey: String): Result = attempt {
        val key = apiKey.trim()
        val api = RestApi(client, base, key)
        try {
            api.version()
        } catch (_: ApiFailure.Unauthorized) {
            return@attempt Result.WrongKey
        }
        val own = ((current.value as? State.Ready)?.connection as? Connection.Server)?.takeIf { it.ownsKey && it.url == base.toString() }
        val same = own?.takeIf { it.apiKey == key }

        if (own != null && same == null) deleteReplaced(own, api)
        connect(same?.copy(cookies = store.cookies()) ?: Connection.Server(url = base.toString(), apiKey = key))
        Result.Done
    }

    private suspend fun deleteReplaced(connection: Connection.Server, api: RestApi) {
        val old = api.apiKeys().firstOrNull { it.name == connection.keyName } ?: return
        try {
            api.deleteApiKey(old.id)
        } catch (_: ApiFailure.NotFound) {

        }
    }

    suspend fun openDemo(): Result = attempt {
        connect(Connection.Demo)
        Result.Done
    }

    suspend fun revokeKey(): Boolean {
        val connection = (current.value as? State.Ready)?.connection as? Connection.Server ?: return true
        settle()
        return !connection.ownsKey || removeOwnKey(connection.url.toHttpUrl(), connection)
    }

    suspend fun signOut() {
        val connection = (current.value as? State.Ready)?.connection
        settle()
        if (connection is Connection.Server) {

            withTimeoutOrNull(4_000) {
                WebSession(client, connection.url.toHttpUrl(), SessionCookies(store.cookies())).signOut()
            }
        }
        lock.withLock {
            forget()
            store.clear()
            open(Connection.None)
        }
    }

    private suspend fun settle() {
        withTimeoutOrNull(8_000) { (current.value as? State.Ready)?.repository?.settle() }
    }

    private suspend fun removeOwnKey(base: HttpUrl, connection: Connection.Server): Boolean =
        withTimeoutOrNull(12_000) {
            try {

                val own = RestApi(client, base, connection.apiKey).apiKeys().firstOrNull { it.name == connection.keyName }

                if (own != null) WebSession(client, base, SessionCookies(store.cookies())).deleteApiKey(own.id)
                own != null
            } catch (_: ApiFailure.Unauthorized) {
                true
            } catch (_: ApiFailure) {
                false
            }
        } ?: false

    private suspend fun worksWith(base: HttpUrl, key: String): Boolean =
        try {
            RestApi(client, base, key).version()
            true
        } catch (_: ApiFailure.Unauthorized) {
            false
        }

    private suspend fun connect(connection: Connection) {
        settle()
        lock.withLock {
            val sameServer =
                connection is Connection.Server &&
                    ((current.value as? State.Ready)?.connection as? Connection.Server)?.url == connection.url
            if (!sameServer) forget()
            store.save(connection)
            open(connection)
        }
    }

    private suspend fun forget() {
        connectionScope?.coroutineContext?.job?.cancelAndJoin()
        cache.clear()
        onForget()
    }

    private suspend fun open(connection: Connection) {
        connectionScope?.cancel()
        val inner = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext.job))
        connectionScope = inner
        current.value =
            when (connection) {
                Connection.None -> State.SignedOut
                Connection.Demo -> {
                    val backend = demo()
                    State.Ready(connection, WizarrRepository(backend, backend, baseUrl = null, inner, client = client, networks = networks))
                }
                is Connection.Server -> {
                    val base = connection.url.toHttpUrlOrNull()
                    if (base == null) {
                        State.SignedOut
                    } else {
                        val cookies = SessionCookies(connection.cookies) { list -> inner.launch { store.saveCookies(list) } }
                        val session = if (cookies.isEmpty()) null else WebSession(client, base, cookies)
                        val api = RestApi(client, base, connection.apiKey)
                        State.Ready(
                            connection,
                            WizarrRepository(api, session, base, inner, cache.read(connection.url), cache, client = client, networks = networks),
                        )
                    }
                }
            }
    }

    private suspend fun attempt(block: suspend () -> Result): Result =
        try {
            block()
        } catch (failure: ApiFailure) {
            Result.Failed(failure)
        } catch (error: IOException) {
            Result.Failed(ApiFailure.Unexpected("Nothing can be stored on this phone", error))
        } catch (error: GeneralSecurityException) {
            Result.Failed(ApiFailure.Unexpected("This phone cannot keep secrets", error))
        }
}
