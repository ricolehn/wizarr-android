package io.github.ricolehn.wizarr.data

import coil3.disk.DiskCache
import io.github.ricolehn.wizarr.data.model.InviteStatus
import io.github.ricolehn.wizarr.data.model.NewInvite
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.PosterWall
import io.github.ricolehn.wizarr.data.net.RestApi
import io.github.ricolehn.wizarr.data.net.SessionCookies
import io.github.ricolehn.wizarr.data.net.WebSession
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.net.baseHttpClient
import io.github.ricolehn.wizarr.data.pictures.ImageCache
import io.github.ricolehn.wizarr.data.pictures.ImageResult
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpstreamContractTest {
    private val url = System.getenv("WIZARR_TEST_URL")
    private val user = System.getenv("WIZARR_TEST_USER")
    private val password = System.getenv("WIZARR_TEST_PASSWORD")
    private val client = baseHttpClient()

    @get:Rule val folder = TemporaryFolder()

    @Before fun needsServer() = assumeNotNull(url, user, password)

    private fun session() = WebSession(client, url.toHttpUrl(), SessionCookies(), elapsedRealtime = { 0 })

    @Test
    fun wrongPasswordIsRecognised() = runBlocking {
        assertEquals(WebSession.SignIn.WrongPassword, session().signIn(user, "not the password"))
    }

    @Test
    fun wholeRound() = runBlocking {
        val base = url.toHttpUrl()
        val session = session()
        assertEquals(WebSession.SignIn.Done, session.signIn(user, password))
        val key = session.createApiKey("Contract test")
        val second = session.createApiKey("Contract test")
        assertTrue(second.name != key.name)
        val api = RestApi(client, base, key.value)

        assertTrue(api.version().isNotEmpty())
        val accounts = api.accounts()
        val servers = api.servers()
        val libraries = api.libraries()
        assertTrue(accounts.isNotEmpty() && servers.isNotEmpty() && libraries.isNotEmpty())
        assertTrue(accounts.any { it.createdAt != null })
        assertTrue(api.admins().any { it.username == user })

        val account = accounts.first()
        val date = Instant.now().plus(Duration.ofDays(10)).truncatedTo(ChronoUnit.SECONDS)
        assertEquals(date, api.setExpiry(account.id, date))
        assertEquals(date, api.accounts().first { it.id == account.id }.expires)
        assertNull(api.setExpiry(account.id, null))
        api.setExpiry(account.id, account.expires)
        api.disable(account.id)
        assertEquals(true, session.people()[account.id]?.disabled)
        assertEquals(true, session.person(account.id).accounts.getValue(account.id).disabled)
        api.enable(account.id)
        assertEquals(false, session.person(account.id).accounts.getValue(account.id).disabled)
        assertTrue(api.resetPassword(account.id).path.startsWith("/reset/"))

        val library = libraries.first { it.serverId == servers.first().id }
        val invite =
            api.createInvite(
                NewInvite(
                    serverIds = listOf(servers.first().id),
                    libraryIds = listOf(library.id),
                    validDays = 7,
                    accessDays = 30,
                    uses = NewInvite.Uses.Several(4),
                    guestName = "Zoë",
                    guestMessage = "Hello & welcome",
                    label = "Contract",
                )
            )
        val listed = api.invites().first { it.id == invite.id }
        assertEquals("Zoë", listed.guestName)
        assertEquals("Hello & welcome", listed.guestMessage)
        assertEquals(4, listed.maxPeople)
        assertEquals(30, listed.accessDays)

        assertTrue(listed.libraryIds.isEmpty() || listed.libraryIds == listOf(library.id))
        assertEquals(InviteStatus.Pending, listed.status)
        assertNotNull(listed.expires)
        api.deleteInvite(invite.id)
        assertTrue(api.invites().none { it.id == invite.id })
        val open = api.createInvite(NewInvite(listOf(servers.first().id), validDays = null, uses = NewInvite.Uses.Once))
        assertNull(open.expires)
        assertEquals(1, open.admits)
        api.deleteInvite(open.id)

        val month = Window(Instant.now().minus(Duration.ofDays(30)), Instant.now())
        val totals = api.totals(month)
        assertTrue(totals.sessions >= 0)
        api.topPeople(month, 5)
        api.topTitles(month, 5)
        api.totals(Window(null, Instant.now()))
        assertTrue(session.history(30).isNotEmpty() || totals.sessions == 0)

        assertTrue(session.health().isNotEmpty())
        session.nowPlaying()
        val access = session.libraryAccess(account.id)
        assertTrue(access.libraries.isNotEmpty())
        val before = session.person(account.id).accounts.getValue(account.id).permissions
        session.setPermission(account.id, Permission.Downloads, true)
        assertEquals(true, session.person(account.id).accounts.getValue(account.id).permissions[Permission.Downloads])
        session.setPermission(account.id, Permission.Downloads, before[Permission.Downloads] == true)
        session.setLibraries(account.id, setOf(access.libraries.first().first))
        assertEquals(setOf(access.libraries.first().second), session.libraryAccess(account.id).granted)
        session.setLibraries(account.id, if (access.granted.isEmpty()) emptySet() else access.grantedIds)
        assertTrue(PosterWall.load(client, base).isNotEmpty())

        api.apiKeys().filter { it.name == key.name || it.name == second.name }.forEach { session.deleteApiKey(it.id) }
        try {
            api.setExpiry(account.id, account.expires)
            throw AssertionError("The key should be gone")
        } catch (_: ApiFailure.Unauthorized) {}
        try {
            api.version()
            throw AssertionError("The key should be gone")
        } catch (_: ApiFailure.Unauthorized) {}
        session.signOut()
        try {
            session.health()
            throw AssertionError("The session should be over")
        } catch (_: ApiFailure.SessionEnded) {}
    }

    @Test
    fun pictures() = runBlocking {
        val session = session()
        session.signIn(user, password)
        val key = session.createApiKey("Contract test")
        val api = RestApi(client, url.toHttpUrl(), key.value)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val repository = WizarrRepository(api, session, url.toHttpUrl(), scope, client = client)
            val disk = DiskCache.Builder().directory(folder.root.toOkioPath()).maxSizeBytes(64_000_000).build()
            val cache = ImageCache(disk, memory = null)
            suspend fun find(picture: Picture?) = picture?.let { repository.pictures.get(it, cache) }

            repository.accounts.refresh()
            val accounts = repository.accounts.state.value.value!!
            assertTrue("Accounts should include disabled state", accounts.any { it.disabled != null })
            val open = api.servers().filter { it.type.openPictures }.map { it.id }.toSet()
            val plays = repository.history(30)!!
            val (found, missing) = plays.filter { it.viewer?.serverId in open }.partition { find(it.poster) is ImageResult.Found }
            assertEquals("Missing posters: ${missing.map { it.title }.distinct()}", 0, missing.size)
            val month = Window(Instant.now().minus(Duration.ofDays(30)), Instant.now())
            val top = api.topTitles(month, 10)
            val bare = top.filter { find(Picture.ofTitle(it.title, it.kind, 30)) !is ImageResult.Found }
            assertEquals("Missing top title posters: ${bare.map { it.title }}", 0, bare.size)
            val faces = accounts.associate { it.username to find(Picture("face|${it.id}", Place.FaceOf(it.id))) }
            println("${found.size} play posters, ${top.size} top titles, avatars for ${faces.filterValues { it is ImageResult.Found }.keys}")
            assertTrue(plays.isEmpty() || faces.values.any { it is ImageResult.Found || it is ImageResult.Missing })
            val playing = repository.session!!.nowPlaying()
            assertEquals(emptyList<String>(), playing.filter { find(it.poster) !is ImageResult.Found }.map { it.title })
            val recent = accounts.flatMap { repository.session!!.person(it.id).recent }
            assertEquals(emptyList<String>(), recent.filter { it.poster != null && find(it.poster) !is ImageResult.Found }.map { it.title })
            println("${playing.size} posters of what is playing, ${recent.size} from the pages of people")
        } finally {
            scope.cancel()
            api.apiKeys().filter { it.name == key.name }.forEach { session.deleteApiKey(it.id) }
            session.signOut()
        }
    }
}
