package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.demo.DemoBackend
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.RestApi
import io.github.ricolehn.wizarr.data.net.SessionCookies
import io.github.ricolehn.wizarr.data.net.WebSession
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import io.github.ricolehn.wizarr.data.repo.Attention
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wizarr = FakeWizarr().start()

    @After
    fun stop() {
        scope.cancel()
        wizarr.close()
    }

    private fun run(block: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(20.seconds, block) }

    private fun remote(session: WebSession? = null) =
        WizarrRepository(RestApi(baseHttpClient(), wizarr.base, FakeWizarr.KEY), session, wizarr.base, scope)

    private val now = Instant.parse("2026-12-28T12:00:00Z")

    private fun demo(clock: () -> Instant = { now }) =
        DemoBackend(0L..0L, clock) { 0 }.let { WizarrRepository(it, it, null, scope, clock = clock) }

    private fun answer(path: String, body: String, code: Int = 200, slow: Long = 0) {
        wizarr.answers[path] = { MockResponse.Builder().code(code).body(body).headersDelay(slow, TimeUnit.MILLISECONDS).build() }
    }

    @Test
    fun aNewInviteIsCompleteAtOnce() = run {
        val repository = remote()
        repository.invites.refresh()
        repository.servers.refresh()
        answer(
            "POST /api/invitations",
            """{"invitation": {"id": 40, "code": "NEW123", "url": "/j/NEW123", "duration": "unlimited",
                "display_name": "Northlight Cinema", "server_names": ["Northlight Cinema"], "uses_global_setting": false}}""",
            201,
        )
        val invite = repository.createInvite(NewInvite(listOf(1, 2), libraryIds = listOf(3), validDays = null))
        assertEquals("Northlight", invite.displayName)
        assertEquals(listOf("Northlight Cinema", "Cabin"), invite.serverNames)
        assertEquals(listOf(3), invite.libraryIds)
        assertEquals(invite, repository.invites.state.value.value!!.first())
    }

    @Test
    fun undoBringsAnInviteBack() = run {
        val repository = demo()
        repository.invites.refresh()
        val invite = repository.invites.state.value.value!!.first { it.id == 2 }
        repository.hideInvite(invite)
        assertTrue(repository.invites.state.value.value!!.none { it.id == 2 })

        repository.invites.refresh()
        assertTrue(repository.invites.state.value.value!!.none { it.id == 2 })
        repository.restoreInvite(invite)
        assertEquals(1, repository.invites.state.value.value!!.count { it.id == 2 })
        repository.invites.refresh()
        assertEquals(1, repository.invites.state.value.value!!.count { it.id == 2 })
    }

    @Test
    fun aNewInviteWithAnOldNumberStays() = run {
        val repository = remote()
        fun list(code: String) = """{"invitations": [{"id": 9, "code": "$code", "url": "/j/$code", "status": "pending"}]}"""
        answer("GET /api/invitations", list("OLD"))
        repository.invites.refresh()
        val old = repository.invites.state.value.value!!.single()
        answer("DELETE /api/invitations/9", """{"message": "Deleted"}""")
        repository.deleteInvite(old)
        assertTrue(repository.invites.state.value.value!!.isEmpty())
        answer("POST /api/invitations", """{"invitation": {"id": 9, "code": "NEW", "url": "/j/NEW"}}""", 201)
        repository.createInvite(NewInvite(listOf(1)))
        answer("GET /api/invitations", list("NEW"))
        repository.invites.refresh()
        assertEquals(listOf("NEW"), repository.invites.state.value.value!!.map { it.code })
    }

    @Test
    fun neverDeletesWhatTookOverANumber() = run {
        val repository = remote()
        fun invites(code: String) = """{"invitations": [{"id": 9, "code": "$code", "url": "/j/$code", "status": "pending"}]}"""
        fun users(name: String) = """{"users": [{"id": 5, "username": "$name", "server": "Cabin", "server_type": "emby"}]}"""
        answer("GET /api/invitations", invites("OLD"))
        answer("GET /api/users", users("mia"))
        repository.invites.refresh()
        repository.accounts.refresh()
        val invite = repository.invites.state.value.value!!.single()
        val account = repository.accounts.state.value.value!!.single()
        answer("GET /api/invitations", invites("NEW"))
        answer("GET /api/users", users("noah"))
        repository.deleteInvite(invite)
        assertTrue(runCatching { repository.deleteAccount(account) }.exceptionOrNull() is ApiFailure.NotFound)
        assertTrue(wizarr.paths().none { it.startsWith("DELETE") })
        answer("GET /api/users", """{"users": []}""")
        repository.deleteAccount(account)
        assertTrue(repository.accounts.state.value.value!!.isEmpty())
        assertTrue(wizarr.paths().none { it.startsWith("DELETE") })
    }

    @Test
    fun settlesADeletionOnce() = run {
        val repository = remote()
        answer("GET /api/invitations", """{"invitations": [{"id": 9, "code": "OLD", "url": "/j/OLD", "status": "pending"}]}""")
        answer("DELETE /api/invitations/9", """{"message": "Deleted"}""")
        repository.invites.refresh()
        val invite = repository.invites.state.value.value!!.single()
        repository.hideInvite(invite)
        repository.restoreInvite(invite)
        repository.settle()
        assertEquals(0, wizarr.paths().count { it.startsWith("DELETE") })
        repository.hideInvite(invite)
        repository.settle()
        repository.settle(invite)
        assertEquals(1, wizarr.paths().count { it.startsWith("DELETE") })
        repository.invites.refresh()
        assertTrue(repository.invites.state.value.value!!.isEmpty())
    }

    @Test
    fun moreDaysCountFromTheEndOrFromToday() = run {
        val repository = demo()
        repository.accounts.refresh()
        fun account(name: String) = repository.accounts.state.value.value!!.first { it.username == name }
        val end = account("noah.b").expires!!
        assertEquals(end.plus(30, ChronoUnit.DAYS), repository.extendAccess(account("noah.b"), 30))
        assertEquals(end.plus(30, ChronoUnit.DAYS), account("noah.b").expires)

        assertTrue(account("jonas").expires!! < now)
        assertEquals(now.plus(30, ChronoUnit.DAYS), repository.extendAccess(account("jonas"), 30))
    }

    @Test
    fun whatEndsBeforeTheNewDateMovesAlong() = run {
        val repository = demo()
        repository.accounts.refresh()
        fun theo() = repository.accounts.state.value.value!!.filter { it.username == "theo" }
        val soon = now.plus(3, ChronoUnit.DAYS)
        repository.setExpiry(theo()[0], soon)
        repository.setExpiry(theo()[1], soon.plus(4, ChronoUnit.DAYS))
        val until = repository.extendEnding(Person("theo@example.com", theo()), 30)
        assertEquals(soon.plus(30, ChronoUnit.DAYS), until)
        assertEquals(listOf(until, until), theo().map { it.expires })

        val later = now.plus(90, ChronoUnit.DAYS)
        repository.setExpiry(theo()[0], soon)
        repository.setExpiry(theo()[1], later)
        assertEquals(until, repository.extendEnding(Person("theo@example.com", theo()), 30))
        assertEquals(listOf(until, later), theo().map { it.expires })
    }

    @Test
    fun manyScreensShareOneRequest() = run {
        val repository = remote()
        answer("GET /api/users", upstream("api-users.json"), slow = 300)
        List(6) { async { repository.accounts.refresh() } }.awaitAll()
        assertEquals(1, wizarr.paths().count { it == "GET /api/users" })
    }

    @Test
    fun aChangeDuringARequestStays() = run {
        val repository = remote()
        repository.accounts.refresh()
        val noah = repository.accounts.state.value.value!!.first { it.username == "noah.b" }
        val later = Instant.parse("2027-03-01T00:00:00Z")
        var saved = false
        wizarr.answers["GET /api/users"] = {
            val body = upstream("api-users.json").let { if (saved) it.replace("2026-12-31T03:55:00", "2027-03-01T00:00:00") else it }
            MockResponse.Builder().body(body).headersDelay(400, TimeUnit.MILLISECONDS).build()
        }
        wizarr.answers["PUT /api/users/2/update-expiry"] = {
            saved = true
            MockResponse.Builder().body("""{"message": "ok", "new_expiry": "2027-03-01T00:00:00"}""").build()
        }
        val refresh = async { repository.accounts.refresh() }
        delay(100)
        repository.setExpiry(noah, later)
        refresh.await()
        assertEquals(later, repository.accounts.state.value.value!!.first { it.username == "noah.b" }.expires)
    }

    @Test
    fun noticesALostKeyAndALostSession() = run {
        val session = WebSession(baseHttpClient(), wizarr.base, SessionCookies()) { 0 }
        assertEquals(WebSession.SignIn.Done, session.signIn("alex", FakeWizarr.PASSWORD))
        val repository = remote(session)
        assertNull(repository.refreshAll())
        assertEquals(WizarrRepository.Live.On, repository.live.value)
        assertEquals(4, repository.nowPlaying.state.value.value!!.size)

        wizarr.answers["GET /now-playing-cards"] = { MockResponse.Builder().code(302).setHeader("Location", "/login").build() }
        repository.nowPlaying.refresh()
        assertEquals(WizarrRepository.Live.Ended, repository.live.value)
        assertEquals(WizarrRepository.Access.Ok, repository.access.value)

        wizarr.keyWorks = false
        assertTrue(repository.accounts.refresh() is ApiFailure.Unauthorized)
        assertEquals(WizarrRepository.Access.KeyRejected, repository.access.value)

        assertEquals(20, repository.accounts.state.value.value!!.size)
    }

    @Test
    fun peopleHaveTheirNamesFromWizarr() = run {
        val session = WebSession(baseHttpClient(), wizarr.base, SessionCookies()) { 0 }
        session.signIn("alex", FakeWizarr.PASSWORD)
        val repository = remote(session)
        fun person(username: String) =
            Person.group(repository.accounts.state.value.value!!).first { person -> person.accounts.any { it.username == username } }
        repository.accounts.refresh()
        assertEquals("Noah Berg", person("noah.b").name)
        assertEquals("kai", person("kai").name)

        wizarr.answers["GET /users/table"] = { MockResponse.Builder().code(302).setHeader("Location", "/login").build() }
        repository.accounts.refresh()
        assertEquals("Noah Berg", person("noah.b").name)
    }

    @Test
    fun anotherNetworkIsAnotherChanceForThePictures() = run {
        val networks = MutableStateFlow(0)
        val backend = DemoBackend(0L..0L, { now }) { 0 }
        val pictures = WizarrRepository(backend, backend, null, scope, networks = networks).pictures
        val round = pictures.round.value
        delay(50)
        networks.value++
        while (pictures.round.value == round) delay(10)
        assertEquals(round + 1, pictures.round.value)
    }

    @Test
    fun findsWhatNeedsAnAnswer() = run {
        val repository = demo()
        repository.refreshAll()
        fun find(at: Instant) =
            Attention.find(
                Person.group(repository.accounts.state.value.value!!),
                repository.invites.state.value.value!!,
                repository.servers.state.value.value!!,
                repository.health.state.value.value!!,
                at,
            )
        assertEquals(
            listOf("server:3", "person:noah@example.com", "person:kai@example.com", "invite-ending:K7Q2ZX", "invite-unused:M4PLE9"),
            find(now).map { it.key.substringBeforeLast(":").takeIf { _ -> it is Attention.AccessEnding } ?: it.key },
        )

        val later = find(now.plus(4, ChronoUnit.DAYS)).filterIsInstance<Attention.AccessEnding>().map { it.person.name }
        assertEquals(listOf("kai"), later)
    }
}
