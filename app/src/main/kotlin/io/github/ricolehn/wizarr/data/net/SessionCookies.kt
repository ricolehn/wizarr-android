package io.github.ricolehn.wizarr.data.net

import kotlinx.serialization.Serializable
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class SessionCookies(
    initial: List<Stored> = emptyList(),
    private val onChange: (List<Stored>) -> Unit = {},
) : CookieJar {
    @Serializable
    data class Stored(
        val name: String,
        val value: String,
        val domain: String,
        val path: String,
        val expiresAt: Long,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean,
        val persistent: Boolean,
    )

    private val cookies = LinkedHashMap<String, Cookie>()

    init {
        initial.mapNotNull(::restore).forEach { cookies[key(it)] = it }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return cookies.values.filter { it.expiresAt > now && it.matches(url) }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val snapshot =
            synchronized(this) {
                val before = this.cookies.toMap()
                val now = System.currentTimeMillis()
                cookies.forEach { if (it.expiresAt <= now) this.cookies.remove(key(it)) else this.cookies[key(it)] = it }

                if (before.mapValues { it.value.value } == this.cookies.mapValues { it.value.value }) null else export()
            }
        snapshot?.let(onChange)
    }

    @Synchronized fun export(): List<Stored> = cookies.values.map(::store)

    @Synchronized fun isEmpty(): Boolean = cookies.isEmpty()

    @Synchronized fun clear() = cookies.clear()

    private fun key(cookie: Cookie) = "${cookie.domain}|${cookie.path}|${cookie.name}"

    private fun store(cookie: Cookie) =
        Stored(
            cookie.name,
            cookie.value,
            cookie.domain,
            cookie.path,
            cookie.expiresAt,
            cookie.secure,
            cookie.httpOnly,
            cookie.hostOnly,
            cookie.persistent,
        )

    private fun restore(stored: Stored): Cookie? =
        runCatching {
                Cookie.Builder()
                    .name(stored.name)
                    .value(stored.value)
                    .path(stored.path)
                    .apply {
                        if (stored.hostOnly) hostOnlyDomain(stored.domain) else domain(stored.domain)
                        if (stored.persistent) expiresAt(stored.expiresAt)
                        if (stored.secure) secure()
                        if (stored.httpOnly) httpOnly()
                    }
                    .build()
            }
            .getOrNull()
}
