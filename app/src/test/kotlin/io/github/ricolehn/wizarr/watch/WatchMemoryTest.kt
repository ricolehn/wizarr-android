package io.github.ricolehn.wizarr.watch

import io.github.ricolehn.wizarr.data.model.Account
import io.github.ricolehn.wizarr.data.model.Server
import io.github.ricolehn.wizarr.data.model.ServerType
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchMemoryTest {
    private val now = Instant.parse("2026-12-27T19:30:00Z")

    private fun account(id: Int, name: String, email: String? = null, days: Long? = null) =
        Account(id, name, email, "Northlight Cinema", ServerType.Jellyfin, days?.let { now.plus(Duration.ofDays(it)) })

    private fun server(id: Int) = Server(id, "Server $id", ServerType.Jellyfin, "http://server$id")

    @Test
    fun `the first look reports nobody`() {
        val (memory, news) = WatchMemory().joined(listOf(account(1, "lena"), account(2, "noah")))
        assertTrue(news.isEmpty())
        assertEquals(setOf(1, 2), memory.accounts?.keys)
    }

    @Test
    fun `somebody new with an old number is reported`() {
        val old = account(7, "test").copy(createdAt = now.minus(Duration.ofDays(3)))
        val new = account(7, "ida").copy(createdAt = now)
        val news = WatchMemory().seen(listOf(old)).joined(listOf(new)).second
        assertEquals(listOf("ida"), (news.single() as News.Joined).people.map { it.name })

        assertTrue(WatchMemory().seen(listOf(old.copy(createdAt = null))).joined(listOf(old)).second.isEmpty())
        assertTrue(WatchMemory().seen(listOf(old)).joined(listOf(old.copy(createdAt = null))).second.isEmpty())
    }

    @Test
    fun `somebody new is reported once`() {
        val before = listOf(account(1, "lena"))
        val after = before + account(2, "noah", "noah@example.com") + account(3, "noah", "noah@example.com")
        val (memory, news) = WatchMemory().seen(before).joined(after)
        val people = (news.single() as News.Joined).people
        assertEquals(listOf("noah"), people.map { it.name })
        assertEquals(2, people.single().accounts.size)
        assertTrue(memory.joined(after).second.isEmpty())
    }

    @Test
    fun `one more account does not make somebody new`() {
        val before = listOf(account(1, "lena", "lena@example.com"))
        val after = before + account(2, "lena", "Lena@example.com")
        assertTrue(WatchMemory().seen(before).joined(after).second.isEmpty())
    }

    @Test
    fun `the end of access is reported three days before and again when it moved`() {
        val far = account(1, "lena", days = 5)
        assertTrue(WatchMemory().ending(listOf(far), now).second.isEmpty())
        val near = account(1, "lena", days = 2)
        val (memory, news) = WatchMemory().ending(listOf(near), now)
        assertEquals("lena", (news.single() as News.Ending).person.name)
        assertTrue(memory.ending(listOf(near), now).second.isEmpty())

        val later = now.plus(Duration.ofDays(30))
        val extended = near.copy(expires = later.plus(Duration.ofDays(1)))
        val (forgotten, old) = memory.ending(listOf(extended), now)
        assertEquals(listOf(News.Settled(1)), old)
        assertEquals(1, forgotten.ending(listOf(extended), later).second.size)
    }

    @Test
    fun `an announcement is taken back when it is no longer true`() {
        val near = listOf(account(1, "lena", days = 2), account(2, "noah", days = 1))
        val memory = WatchMemory().ending(near, now).first
        assertTrue(memory.settled(near, now).second.isEmpty())
        val (left, news) = memory.settled(listOf(near[0].copy(expires = null), near[1]), now)
        assertEquals(listOf(News.Settled(1)), news)
        assertEquals(setOf(2), left.announced.keys)

        assertEquals(setOf(News.Settled(1), News.Settled(2)), memory.settled(emptyList(), now).second.toSet())
        assertEquals(listOf(News.Settled(2)), memory.settled(near, now.plus(Duration.ofHours(30))).second)

        val moved = listOf(near[0].copy(expires = now.plus(Duration.ofHours(50))), near[1])
        assertEquals(listOf(News.Settled::class, News.Ending::class), memory.ending(moved, now).second.map { it::class })
    }

    @Test
    fun `access that already ended or was turned off is not announced`() {
        val over = account(1, "lena", days = -1)
        val off = account(2, "noah", days = 1).copy(disabled = true)
        assertTrue(WatchMemory().ending(listOf(over, off), now).second.isEmpty())
    }

    @Test
    fun `a server is reported when it goes and when it returns`() {
        val servers = listOf(server(1), server(2))
        val (down, news) = WatchMemory().servers(servers, mapOf(1 to true, 2 to false))
        assertEquals(listOf(News.ServerDown(servers[1])), news)
        assertTrue(down.servers(servers, mapOf(1 to true, 2 to false)).second.isEmpty())

        val (still, nothing) = down.servers(servers, emptyMap())
        assertTrue(nothing.isEmpty())
        assertEquals(setOf(2), still.down)
        assertEquals(listOf(News.ServerBack(2)), still.servers(servers, mapOf(1 to true, 2 to true)).second)
        assertEquals(listOf(News.ServerBack(2)), still.servers(servers.take(1), mapOf(1 to true)).second)
    }
}
