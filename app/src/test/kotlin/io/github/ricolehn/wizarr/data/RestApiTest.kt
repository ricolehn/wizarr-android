package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.RestApi
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import java.time.Duration
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestApiTest {
    private val wizarr = FakeWizarr().start()
    private val client = baseHttpClient()
    private val api = RestApi(client, wizarr.base, FakeWizarr.KEY)

    @After fun close() = wizarr.close()

    private fun answer(path: String, code: Int, body: String = "", header: Pair<String, String>? = null) {
        wizarr.answers[path] = {
            MockResponse.Builder().code(code).body(body).apply { header?.let { setHeader(it.first, it.second) } }.build()
        }
    }

    private inline fun <reified T : ApiFailure> fails(crossinline call: suspend () -> Unit): T = runBlocking {
        try {
            call()
        } catch (failure: ApiFailure) {
            assertTrue("$failure", failure is T)
            return@runBlocking failure as T
        }
        throw AssertionError("No failure")
    }

    @Test
    fun readsPeople() = runBlocking {
        val accounts = api.accounts()
        assertEquals(20, accounts.size)
        val noah = accounts.first { it.username == "noah.b" }
        assertEquals("noah@example.com", noah.email)
        assertEquals("Northlight Cinema", noah.serverName)
        assertEquals(ServerType.Jellyfin, noah.serverType)

        assertEquals(Instant.parse("2026-12-31T03:55:00Z"), noah.expires)

        assertNull(accounts.first { it.username == "admin" }.email)
        assertNull(accounts.first { it.username == "lena" }.email)
    }

    @Test
    fun readsInvites() = runBlocking {
        val invites = api.invites()
        val paul = invites.first { it.id == 1 }
        assertEquals("Paul", paul.title)
        assertEquals("/j/CINEMA", paul.path)
        assertEquals(InviteStatus.Pending, paul.status)
        assertNull(paul.accessDays)
        assertEquals(1, paul.admits)
        val club = invites.first { it.id == 2 }
        assertEquals("Book club", club.title)
        assertEquals(90, club.accessDays)
        assertEquals(5, club.admits)
        assertEquals(listOf("Northlight Cinema", "Cabin"), club.serverNames)
        val family = invites.first { it.id == 3 }
        assertTrue(family.unlimitedUses)
        assertNull(family.admits)
        assertNull(family.expires)
    }

    @Test
    fun readsTheRest() = runBlocking {
        assertEquals("2026.12.2", api.version())
        assertEquals(listOf("Northlight Cinema", "Cabin", "Story Shelf"), api.servers().map { it.name })
        assertTrue(api.libraries().any { it.name == "Kids" && it.serverId == 1 })
        assertEquals(5, api.apiKeys().size)
        assertEquals(listOf("alex"), api.admins().map { it.username })
        val month = Window(Instant.parse("2026-11-28T00:00:00Z"), Instant.parse("2026-12-28T00:00:00Z"))
        assertEquals(134, api.totals(month).sessions)
        assertEquals(Duration.ofSeconds(420_146), api.totals(month).watchTime)
        assertEquals(5, api.topPeople(month, 5).size)
        assertEquals(5, api.topTitles(month, 5).size)
        val query = wizarr.requests.last { it.url.encodedPath == "/api/activity/content" }.url
        assertEquals("2026-11-28T00:00:00Z", query.queryParameter("start"))
        assertEquals("5", query.queryParameter("limit"))
    }

    @Test
    fun sendsAnInviteTheWayUpstreamWantsIt() = runBlocking {
        answer("POST /api/invitations", 201, """{"message": "ok", "invitation": {"id": 9, "code": "NEW123", "url": "/j/NEW123", "max_people": 4}}""")
        val invite =
            api.createInvite(
                NewInvite(listOf(1, 2), validDays = 7, accessDays = 30, uses = NewInvite.Uses.Several(4), guestName = " Zoë ", allowDownloads = true)
            )
        assertEquals("NEW123", invite.code)
        val body = wizarr.requests.last().body!!.utf8()
        assertTrue(body, """"server_ids":[1,2]""" in body)
        assertTrue(body, """"guest_name":"Zoë"""" in body)
        assertTrue(body, """"expires_in_days":7""" in body)
        assertTrue(body, """"duration":"30"""" in body)
        assertTrue(body, """"max_people":4""" in body)
        assertTrue(body, """"unlimited":false""" in body)

        assertTrue(body, "null" !in body && "library_ids" !in body && "guest_message" !in body)
    }

    @Test
    fun clearsAnEndWithAnEmptyObject() = runBlocking {
        answer("PUT /api/users/2/update-expiry", 200, """{"message": "ok", "new_expiry": null}""")
        assertNull(api.setExpiry(2, null))
        assertEquals("{}", wizarr.requests.last().body!!.utf8())
    }

    @Test
    fun namesFailures() {
        answer("GET /api/servers", 404, """{"error": "Gone"}""")
        fails<ApiFailure.NotFound> { api.servers() }
        answer("GET /api/servers", 429, header = "Retry-After" to "20")
        assertEquals(20.seconds, fails<ApiFailure.RateLimited> { api.servers() }.retryAfter)
        answer("GET /api/servers", 500, """{"error": "Media server said no"}""")
        assertEquals("Media server said no", fails<ApiFailure.Refused> { api.servers() }.reason)
        answer("GET /api/servers", 200, "<html>Sign in to the hotel network</html>")
        fails<ApiFailure.Unexpected> { api.servers() }

        answer("POST /api/users/1/enable", 200, """{"message": "User enable failed"}""")
        fails<ApiFailure.Refused> { api.enable(1) }
    }

    @Test
    fun recognisesARejectedKey() {
        wizarr.keyWorks = false
        fails<ApiFailure.Unauthorized> { api.accounts() }

        fails<ApiFailure.Unauthorized> { api.disable(1) }
    }

    @Test
    fun worksBelowAPath() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse.Builder().body(upstream("api-version.json")).build())
            server.start()
            assertEquals("2026.12.2", RestApi(client, server.url("/tools/wizarr/"), "x").version())
            assertEquals("/tools/wizarr/api/version", server.takeRequest().url.encodedPath)
        }
    }

    @Test
    fun keepsTheKeyFromOtherHosts() = runBlocking {
        MockWebServer().use { other ->
            other.enqueue(MockResponse.Builder().body(upstream("api-version.json")).build())
            other.start()
            val elsewhere = other.url("/api/version").newBuilder().host("127.0.0.1").build()
            answer("GET /api/version", 302, header = "Location" to elsewhere.toString())
            val base = "http://localhost:${wizarr.base.port}/".toHttpUrl()
            RestApi(client, base, FakeWizarr.KEY).version()
            assertEquals(FakeWizarr.KEY, wizarr.requests.last().headers["X-API-Key"])
            assertNull(other.takeRequest().headers["X-API-Key"])
        }
    }

    @Test
    fun keepsTheKeyFromOpenConnections() = runBlocking {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val ours = HandshakeCertificates.Builder().heldCertificate(certificate).build()
        val trusting = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        MockWebServer().use { secure ->
            secure.useHttps(ours.sslSocketFactory())
            secure.enqueue(MockResponse.Builder().code(302).setHeader("Location", "http://localhost:${wizarr.base.port}/api/version").build())
            secure.start()
            val phone = client.newBuilder().sslSocketFactory(trusting.sslSocketFactory(), trusting.trustManager).build()
            val base = secure.url("/").newBuilder().host("localhost").build()
            val failure = runCatching { RestApi(phone, base, FakeWizarr.KEY).version() }.exceptionOrNull()
            assertTrue("$failure", failure is ApiFailure.Unauthorized)
            assertEquals(FakeWizarr.KEY, secure.takeRequest().headers["X-API-Key"])
            assertNull(wizarr.requests.last().headers["X-API-Key"])
        }
    }
}
