package io.github.ricolehn.wizarr.data.net

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object ServerAddress {
    private const val WIZARR_PORT = 5690

    fun candidates(input: String): List<HttpUrl> {
        val text = input.trim().trimEnd('/')
        if (text.isEmpty() || text.any { it.isWhitespace() }) return emptyList()
        val explicit = Regex("^(https?)://", RegexOption.IGNORE_CASE).containsMatchIn(text)
        if (!explicit && "://" in text) return emptyList()
        val raw = if (explicit) listOf(text) else listOf("https://$text", "http://$text")
        val urls = raw.mapNotNull { it.toHttpUrlOrNull()?.let(::base) }
        val plain = urls.lastOrNull()
        val withoutPort = plain != null && plain.scheme == "http" && plain.port == 80 && !Regex(""":\d+(/|$)""").containsMatchIn(text)
        val guess = if (withoutPort && LocalNetwork.looksLocal(plain.host)) plain.newBuilder().port(WIZARR_PORT).build() else null
        return (urls + listOfNotNull(guess)).distinct()
    }

    private val KNOWN_PAGES = setOf("login", "admin", "setup", "j", "i", "home", "settings", "api", "wizard", "reset")

    private fun base(url: HttpUrl): HttpUrl {
        val kept = url.pathSegments.filter { it.isNotEmpty() }.takeWhile { it.lowercase() !in KNOWN_PAGES }
        val builder = url.newBuilder().query(null).fragment(null).username("").password("").encodedPath("/")
        kept.forEach(builder::addPathSegment)
        return builder.addPathSegment("").build()
    }

    fun display(url: HttpUrl): String {
        val port = if (url.port == HttpUrl.defaultPort(url.scheme)) "" else ":${url.port}"
        return url.host + port + url.encodedPath.trimEnd('/')
    }
}
