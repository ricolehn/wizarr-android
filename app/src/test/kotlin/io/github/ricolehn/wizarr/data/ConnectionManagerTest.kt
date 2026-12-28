package io.github.ricolehn.wizarr.data

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import io.github.ricolehn.wizarr.data.repo.ConnectionManager
import io.github.ricolehn.wizarr.data.repo.ConnectionManager.Result
import io.github.ricolehn.wizarr.data.repo.ConnectionManager.State
import io.github.ricolehn.wizarr.data.repo.SnapshotCache
import io.github.ricolehn.wizarr.data.store.Connection
import io.github.ricolehn.wizarr.data.store.ConnectionStore
import io.github.ricolehn.wizarr.data.store.SecretBox
import java.io.File
import java.security.GeneralSecurityException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ConnectionManagerTest {

    private class Reversed : SecretBox {
        var forgotten = 0
        var broken = false

        override fun seal(plain: String) = if (broken) throw GeneralSecurityException("Keystore") else plain.reversed()

        override fun open(sealed: String) = sealed.reversed()

        override fun forget() {
            forgotten++
        }
    }

    @get:Rule val folder = TemporaryFolder()
    private val wizarr = FakeWizarr()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val secrets = Reversed()
    private var forgets = 0
    private lateinit var snapshot: File
    private lateinit var saved: File
    private lateinit var manager: ConnectionManager

    @Before
    fun start() {
        wizarr.start()
        snapshot = File(folder.root, "snapshot.json")
        saved = File(folder.root, "connection.preferences_pb")
        manager = manager()
    }

    private val store by lazy { ConnectionStore(PreferenceDataStoreFactory.create(scope = scope) { saved }, secrets) }

    private fun manager() =
        ConnectionManager(baseHttpClient(), store, SnapshotCache(snapshot), scope, "Wizarr for Android (Test)", onForget = { forgets++ })

    @After
    fun stop() {
        scope.cancel()
        wizarr.close()
    }

    private val ready
        get() = manager.state.value as State.Ready

    private fun run(block: suspend () -> Unit) = runBlocking { withTimeout(20.seconds) { block() } }

    private suspend fun until(condition: () -> Boolean) {
        while (!condition()) delay(10)
    }

    private suspend fun signIn() = assertEquals(Result.Done, manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD))

    @Test
    fun signsInWithAPassword() = run {
        manager.start()
        assertEquals(State.SignedOut, manager.state.value)
        signIn()
        val connection = ready.connection as Connection.Server
        assertEquals(FakeWizarr.KEY, connection.apiKey)
        assertEquals("alex", connection.username)
        assertTrue(connection.ownsKey)

        assertEquals(1, wizarr.requests.count { FakeWizarr.PASSWORD in it.body?.utf8().orEmpty() })
        until { saved.exists() }
        assertFalse(saved.readText().contains(FakeWizarr.PASSWORD))
        assertFalse("The key must be sealed", saved.readText().contains(FakeWizarr.KEY))

        val next = manager()
        next.start()
        assertEquals(connection.apiKey, ((next.state.value as State.Ready).connection as Connection.Server).apiKey)
        assertTrue((next.state.value as State.Ready).repository.session != null)
    }

    @Test
    fun saysWhatIsWrong() = run {
        assertEquals(Result.WrongPassword, manager.signInWithPassword(wizarr.base, "alex", "wrong"))
        assertEquals(Result.WrongKey, manager.signInWithKey(wizarr.base, "nonsense"))
        wizarr.answers["GET /login"] = { MockResponse.Builder().body("<html>Cloudflare Access</html>").build() }
        assertEquals(Result.NoPasswordSignIn, manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD))
        wizarr.answers["GET /login"] = { MockResponse.Builder().code(302).setHeader("Location", "/setup/").build() }
        wizarr.answers["GET /setup/"] = { MockResponse.Builder().body("<html>Welcome</html>").build() }
        assertEquals(Result.NotSetUp, manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD))
        wizarr.close()
        assertTrue(manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD) is Result.Failed)
    }

    @Test
    fun keepsThePasswordFromOtherHosts() = run {
        MockWebServer().use { other ->
            other.enqueue(MockResponse())
            other.start()
            val elsewhere = other.url("/login").newBuilder().host("127.0.0.1").build()
            wizarr.answers["POST /login"] = { MockResponse.Builder().code(307).setHeader("Location", elsewhere.toString()).build() }
            val base = wizarr.base.newBuilder().host("localhost").build()
            assertTrue(manager.signInWithPassword(base, "alex", FakeWizarr.PASSWORD) is Result.Failed)
            assertEquals(1, wizarr.paths().count { it == "POST /login" })
            assertEquals(0, other.requestCount)
        }
    }

    @Test
    fun survivesAPhoneThatCannotKeepSecrets() = run {
        manager.start()
        secrets.broken = true
        assertTrue(manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD) is Result.Failed)
        assertEquals(State.SignedOut, manager.state.value)
        secrets.broken = false
        signIn()
    }

    @Test
    fun leavesNothingBehind() = run {
        signIn()
        ready.repository.accounts.refresh()
        until { snapshot.exists() }
        assertTrue("noah@example.com" in snapshot.readText())
        val before = forgets

        wizarr.answers["GET /api/api-keys"] = {
            MockResponse.Builder().body("""{"api_keys": [{"id": 3, "name": "Other"}, {"id": 7, "name": "Wizarr for Android (Test)"}]}""").build()
        }
        assertTrue(manager.revokeKey())
        manager.signOut()

        assertEquals(State.SignedOut, manager.state.value)
        assertEquals(listOf("POST /settings/api-keys/7/delete"), wizarr.paths().filter { it.endsWith("/delete") })
        assertTrue("POST /logout" in wizarr.paths())
        assertFalse(snapshot.exists())
        assertEquals(1, secrets.forgotten)
        assertEquals(before + 1, forgets)
        val rest = saved.readText()
        listOf(FakeWizarr.KEY.reversed(), "alex", wizarr.base.host, "signed-in".reversed()).forEach { assertFalse(it, it in rest) }
        val next = manager()
        next.start()
        assertEquals(State.SignedOut, next.state.value)
    }

    @Test
    fun signingOutCarriesOutWhatCouldBeUndone() = run {
        signIn()
        val repository = ready.repository
        repository.invites.refresh()
        val invite = repository.invites.state.value.value!!.first()
        wizarr.answers["DELETE /api/invitations/${invite.id}"] = { MockResponse.Builder().body("""{"message": "Deleted"}""").build() }
        repository.hideInvite(invite)
        manager.signOut()
        val paths = wizarr.paths()
        assertEquals(1, paths.count { it == "DELETE /api/invitations/${invite.id}" })
        assertTrue(paths.indexOf("DELETE /api/invitations/${invite.id}") < paths.indexOf("POST /logout"))
    }

    @Test
    fun lateAnswersAreNotKept() = run {
        signIn()
        val repository = ready.repository
        repeat(20) { scope.launch { repository.accounts.refresh() } }
        delay(15)
        manager.signOut()
        assertFalse(repository.connected)
        delay(1_500)
        assertFalse(snapshot.exists())
    }

    @Test
    fun saysWhenTheKeyStays() = run {
        signIn()
        wizarr.close()
        assertFalse(manager.revokeKey())

        manager.signOut()
        assertEquals(State.SignedOut, manager.state.value)
    }

    @Test
    fun aKeyOfOnesOwnStays() = run {
        assertEquals(Result.Done, manager.signInWithKey(wizarr.base, " ${FakeWizarr.KEY} "))
        assertFalse((ready.connection as Connection.Server).ownsKey)
        assertTrue(manager.revokeKey())
        manager.signOut()
        assertTrue(wizarr.paths().none { it.endsWith("/delete") })
    }

    @Test
    fun aPastedKeyReplacesTheOneOfTheApp() = run {
        signIn()
        wizarr.answers["GET /api/api-keys"] = {
            MockResponse.Builder().body("""{"api_keys": [{"id": 4, "name": "Other"}, {"id": 9, "name": "Wizarr for Android (Test)"}]}""").build()
        }

        wizarr.answers["DELETE /api/api-keys/9"] = { MockResponse.Builder().code(500).build() }
        assertTrue(manager.signInWithKey(wizarr.base, FakeWizarr.OTHER_KEY) is Result.Failed)
        assertTrue((ready.connection as Connection.Server).ownsKey)
        wizarr.answers["DELETE /api/api-keys/9"] = { MockResponse.Builder().body("""{"message": "Deleted"}""").build() }
        assertEquals(Result.Done, manager.signInWithKey(wizarr.base, FakeWizarr.OTHER_KEY))
        val connection = ready.connection as Connection.Server
        assertEquals(FakeWizarr.OTHER_KEY, connection.apiKey)
        assertFalse(connection.ownsKey)
        assertEquals(listOf("DELETE /api/api-keys/9"), wizarr.paths().filter { it.startsWith("DELETE") }.distinct())
        assertEquals(FakeWizarr.OTHER_KEY, wizarr.requests.last { it.method == "DELETE" }.headers["X-API-Key"])
    }

    @Test
    fun theSameKeyStaysTheOneOfTheApp() = run {
        signIn()
        val before = ready.repository
        assertEquals(Result.Done, manager.signInWithKey(wizarr.base, FakeWizarr.KEY))
        assertTrue((ready.connection as Connection.Server).ownsKey)
        assertTrue(ready.repository !== before)
        assertTrue(ready.repository.session != null)
        assertTrue(wizarr.paths().none { it.startsWith("DELETE") })
    }

    @Test
    fun aSilentServerIsNoReasonForANewKey() = run {
        signIn()
        wizarr.answers["GET /api/version"] = { MockResponse.Builder().code(503).build() }
        assertTrue(manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD) is Result.Failed)
        assertEquals(1, wizarr.paths().count { it == "POST /settings/api-keys/create" })
        assertTrue((ready.connection as Connection.Server).ownsKey)
    }

    @Test
    fun signingInAgainKeepsTheKey() = run {
        signIn()
        signIn()
        assertEquals(1, wizarr.paths().count { it == "POST /settings/api-keys/create" })
    }

    @Test
    fun goingBackEndsTheSignIn() = run {
        manager.start()
        val asked = CompletableDeferred<Unit>()
        val answer = CountDownLatch(1)
        wizarr.answers["POST /login"] = {
            asked.complete(Unit)
            answer.await(10, TimeUnit.SECONDS)
            MockResponse.Builder().code(302).setHeader("Location", "/admin").setHeader("Set-Cookie", "session=signed-in; Path=/; HttpOnly").build()
        }
        val signingIn = scope.launch { manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD) }
        asked.await()
        withTimeout(2.seconds) { signingIn.cancelAndJoin() }
        answer.countDown()
        delay(300)
        assertEquals(State.SignedOut, manager.state.value)
        assertTrue(wizarr.paths().none { it == "POST /settings/api-keys/create" })
    }

    @Test
    fun noKeyIsForgotten() = run {
        val asked = CompletableDeferred<Unit>()
        val answer = CountDownLatch(1)
        wizarr.answers["POST /settings/api-keys/create"] = {
            asked.complete(Unit)
            answer.await(10, TimeUnit.SECONDS)
            MockResponse.Builder().setHeader("Content-Type", "text/html").body(upstream("key-created.html")).build()
        }
        val signingIn = scope.launch { manager.signInWithPassword(wizarr.base, "alex", FakeWizarr.PASSWORD) }
        asked.await()
        signingIn.cancel()
        answer.countDown()
        signingIn.join()
        assertEquals(FakeWizarr.KEY, (ready.connection as Connection.Server).apiKey)
        assertTrue((ready.connection as Connection.Server).ownsKey)
    }
}
