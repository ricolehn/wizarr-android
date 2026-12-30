package io.github.ricolehn.wizarr.data

import io.github.ricolehn.wizarr.data.model.ListedPerson
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.ServerType
import io.github.ricolehn.wizarr.data.net.WebPages
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebPagesTest {
    private val base = "https://example.com/wizarr/".toHttpUrl()

    @Test
    fun signIn() {
        val form = checkNotNull(WebPages.loginForm(upstream("login.html")))
        assertEquals("token-for-tests", form.csrf)
        assertFalse(form.ldap)
        assertFalse(WebPages.asksForPasskey(upstream("login.html")))
        assertFalse(WebPages.asksForPasskey(upstream("login-wrong.html")))
        assertNotNull(WebPages.loginForm(upstream("login-wrong.html")))
        assertEquals("token-for-tests", WebPages.csrfToken(upstream("admin.html")))
        assertNull(WebPages.loginForm("<html><body>Cloudflare Access</body></html>"))
    }

    @Test
    fun newKey() {
        assertEquals("key-for-tests", WebPages.newApiKey(upstream("key-created.html")))
        assertNull(WebPages.newApiKey(upstream("key-taken.html")))
    }

    @Test
    fun nowPlaying() {
        val streams = WebPages.nowPlaying(upstream("now-playing.html"), base, readAt = 7)
        assertEquals(4, streams.size)
        with(streams[0]) {
            assertTrue("jellyfin-session-0" in id)
            assertEquals("The Last Lighthouse", title)
            assertEquals("olivia", person)
            assertEquals("Jellyfin Android TV · Living Room TV", device)
            assertEquals(PlayState.Playing, state)
            assertEquals(PlayMethod.Direct, method)
            assertEquals(7_080_000L, durationMs)
            assertEquals(2_650_682L, positionMs)
            assertEquals(ServerType.Jellyfin, serverType)
            assertEquals(7L, readAt)
            assertEquals("playing|The Last Lighthouse|118", poster!!.name)
            assertTrue(poster.places.all { it is Place.Web && it.url.startsWith("https://example.com/image-proxy?token=") })
        }
        assertEquals(listOf(PlayMethod.Direct, PlayMethod.Transcode, PlayMethod.Remux), streams.take(3).map { it.method })
        assertEquals(PlayState.Paused, streams[2].state)
        assertEquals(ServerType.Emby, streams[3].serverType)
        assertEquals(emptyList<Any>(), WebPages.nowPlaying("<p>Nothing</p>", base, 0))
    }

    @Test
    fun detailsOfTheStreams() {
        val streams = WebPages.nowPlaying(upstream("now-playing.html"), base, readAt = 7)
        with(streams[0]) {
            assertEquals("jellyfin-session-0", session)
            assertEquals("Northlight Cinema", server)
            assertEquals(
                PlayDetails("Jellyfin Android TV", device = "Living Room TV", quality = "4K HEVC SDR", video = "hevc", audio = "eac3", container = "mkv"),
                details,
            )
        }
        assertNull(streams[1].details.quality)
        assertEquals("ts", streams[1].details.container)
        assertEquals("92.4x", streams[1].details.speed)
        val bare = WebPages.nowPlaying(upstream("now-playing.html").replace(Regex("(?s)<dl.*?</dl>"), ""), base, readAt = 7)
        assertEquals(4, bare.size)
        assertEquals(setOf(PlayDetails()), bare.map { it.details }.toSet())
        assertNull(bare[0].server)
    }

    @Test
    fun sessionsWithTheSameNumber() {
        val page = upstream("now-playing.html").replace(Regex("data-session-id=\"[^\"]*\""), "data-session-id=\"1\"")
        val streams = WebPages.nowPlaying(page + page, base, 0)
        assertEquals(8, streams.size)
        assertEquals(8, streams.map { it.id }.distinct().size)

        assertEquals(streams.map { it.id }, WebPages.nowPlaying(page + page, base, 5).map { it.id })
    }

    @Test
    fun people() {
        val people = WebPages.people(upstream("users-table.html"), base)
        assertTrue(people.size >= 15)

        assertEquals(ListedPerson("Olivia Hart", disabled = false, photo = null), people[1])

        assertEquals(true, people[10]?.disabled)
        assertEquals(1, WebPages.pages(upstream("users-table.html")))

        val person = WebPages.person(upstream("user.html"), base)
        val account = checkNotNull(person.accounts[1])
        assertFalse(account.disabled)
        assertEquals(setOf(Permission.Downloads, Permission.LiveTv), account.permissions.keys)
        assertTrue(person.recent.isNotEmpty())
        assertTrue(person.recent.all { it.title.isNotBlank() })
    }

    @Test
    fun photosOfPeople() {
        fun photo(address: String) =
            upstream("users-table.html")
                .replaceFirst(Regex("""<span class="size-10 [^>]*>O</span>"""), """<img src="$address" alt="" class="size-10 shrink-0 rounded-full object-cover">""")
        val plex = "https://plex.tv/users/1a2b3c/avatar?c=1766833200"
        assertEquals(plex, WebPages.people(photo(plex), base)[1]?.photo)
        assertEquals("https://example.com/static/me.png", WebPages.people(photo("/static/me.png"), base)[1]?.photo)
        assertNull(WebPages.people(photo(plex), base)[2]?.photo)
    }

    @Test
    fun pagesOfPeople() {
        fun pager(page: Int, of: Int) = """<nav aria-label="Seiten"><button>Zurück</button><span class="px-2 tabular-nums" aria-current="page">$page / $of</span></nav>"""
        assertEquals(12, WebPages.pages(upstream("users-table.html") + pager(1, 12)))

        assertEquals(1, WebPages.pages("""<nav><a aria-current="page">People</a></nav>"""))
    }
}
