package io.github.ricolehn.wizarr.data.net

import io.github.ricolehn.wizarr.data.model.AccountState
import io.github.ricolehn.wizarr.data.model.ListedPerson
import io.github.ricolehn.wizarr.data.model.NowPlaying
import io.github.ricolehn.wizarr.data.model.Permission
import io.github.ricolehn.wizarr.data.model.PersonDetails
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.PlayDetails
import io.github.ricolehn.wizarr.data.model.PlayMethod
import io.github.ricolehn.wizarr.data.model.PlayState
import io.github.ricolehn.wizarr.data.model.RecentTitle
import io.github.ricolehn.wizarr.data.model.ServerType
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object WebPages {
    fun csrfToken(html: String): String? {
        val page = Jsoup.parse(html)
        return page.selectFirst("meta[name=csrf-token]")?.attr("content")?.ifBlank { null }
            ?: page.selectFirst("input[name=csrf_token]")?.attr("value")?.ifBlank { null }
    }

    class LoginForm(val csrf: String?, val ldap: Boolean)

    fun loginForm(html: String): LoginForm? {
        val page = Jsoup.parse(html)
        page.selectFirst("input[name=password]") ?: return null
        return LoginForm(csrfToken(html), page.selectFirst("select[name=auth_method] option[value=ldap]") != null)
    }

    fun asksForPasskey(html: String): Boolean =
        Jsoup.parse(html).let { it.selectFirst("[data-passkey-login]") != null && it.selectFirst("input[name=password]") == null }

    fun newApiKey(html: String): String? = Jsoup.parse(html).selectFirst("#api-key-value")?.text()?.trim()?.ifEmpty { null }

    fun nowPlaying(html: String, base: HttpUrl, readAt: Long): List<NowPlaying> {

        val seen = mutableMapOf<String, Int>()
        return Jsoup.parse(html).select("[data-session-id]").mapNotNull { card -> session(card, base, readAt) }.map { session ->
            val id = "${session.serverType}:${session.id}:${session.person.orEmpty()}"
            val copy = seen.merge(id, 1, Int::plus)!!
            session.copy(id = if (copy == 1) id else "$id:$copy")
        }
    }

    private fun session(card: Element, base: HttpUrl, readAt: Long): NowPlaying? {
        val heading = card.selectFirst("h3") ?: return null
        val title = heading.attr("title").ifBlank { heading.text() }.trim()
        val lines = card.select("p span.truncate").map { it.text().trim() }
        val image = card.selectFirst("img[src*=image-proxy]")
        val badge = card.selectFirst(".badge")?.className().orEmpty()
        val type =
            card.selectFirst("img[src*=svg-logos]")?.attr("src")?.let {
                Regex("""svg-logos/([a-z-]+)\.svg""").find(it)?.groupValues?.get(1)
            }
        val duration = card.attr("data-session-duration").toDoubleOrNull()?.toLong() ?: 0
        val square = image?.parent()?.hasClass("aspect-square") == true
        val number = card.attr("data-session-id")
        val details = card.select("dl dt").associate { it.text().trim() to it.nextElementSibling()?.text().known() }
        return NowPlaying(
            id = number,
            title = title,
            person = lines.getOrNull(0)?.ifEmpty { null },
            device = lines.getOrNull(1)?.ifEmpty { null },
            state =
                when (card.attr("data-session-state").lowercase()) {
                    "paused" -> PlayState.Paused
                    "buffering" -> PlayState.Buffering
                    "stopped" -> PlayState.Stopped
                    else -> PlayState.Playing
                },
            method =
                when {
                    "bg-success-soft" in badge -> PlayMethod.Direct
                    "bg-warning-soft" in badge -> PlayMethod.Transcode
                    badge.isNotEmpty() -> PlayMethod.Remux
                    else -> null
                },
            positionMs = card.attr("data-session-position").toDoubleOrNull()?.toLong() ?: 0,
            durationMs = duration,
            poster = image?.let { poster(it, title, duration, square, base) },
            square = square,
            serverType = ServerType.of(type),
            readAt = readAt,
            session = number.ifEmpty { null },
            server = details["Server"],
            details =
                PlayDetails(
                    app = details["Client"],
                    device = details["Device"],
                    quality = details["Resolution"],
                    video = details["Video Codec"],
                    audio = details["Audio Codec"],
                    container = details["Container"],
                    speed = details["Transcoding Speed"],
                ),
        )
    }

    private fun poster(image: Element, title: String, duration: Long, square: Boolean, base: HttpUrl): Picture? {
        val places = listOf("src", "data-fallback-src").mapNotNull { name -> image.attr(name).ifBlank { null }?.let(base::resolve)?.let { Place.Web(it.toString()) } }
        val show = Picture.showOf(title)
        return when {
            places.isEmpty() -> null
            show != null -> Picture(Picture.nameOfShow(show), places)

            else -> Picture("playing|$title|${duration / 60_000}", places, alias = Picture.nameOfFilm(title).takeUnless { square })
        }
    }

    fun people(html: String, base: HttpUrl): Map<Int, ListedPerson> =
        Jsoup.parse(html)
            .select("[data-user-id]")
            .mapNotNull { row ->
                val id = row.attr("data-user-id").toIntOrNull() ?: return@mapNotNull null
                val dot = row.selectFirst(".badge .dot") ?: return@mapNotNull null
                val photo = row.select("img[src]").firstOrNull { "svg-logos" !in it.attr("src") }?.attr("src")?.let(base::resolve)
                id to ListedPerson(row.selectFirst("[data-person-name]")?.text()?.ifBlank { null }, dot.hasClass("bg-fg-subtle"), photo?.toString())
            }
            .toMap()

    fun pages(html: String): Int =
        Jsoup.parse(html).selectFirst("nav [aria-current=page]")?.text()?.let { Regex("""\d+\s*/\s*(\d+)""").find(it) }?.groupValues?.get(1)?.toIntOrNull() ?: 1

    fun person(html: String, base: HttpUrl): PersonDetails {
        val page = Jsoup.parse(html)
        val accounts =
            page.select("[data-account-id]").mapNotNull { card ->
                val id = card.attr("data-account-id").toIntOrNull() ?: return@mapNotNull null
                val permissions =
                    card.select("form:has(input[name=permission_type])").mapNotNull { form ->
                        val name = form.selectFirst("input[name=permission_type]")?.attr("value")
                        val permission = Permission.entries.firstOrNull { it.id == name } ?: return@mapNotNull null
                        permission to (form.selectFirst("input[name=enabled]")?.hasAttr("checked") == true)
                    }
                id to AccountState(card.selectFirst("[hx-get*=enable-modal]") != null, permissions.toMap())
            }
        val recent =
            page.select("section[aria-labelledby=recent-activity-title] li").mapNotNull { item ->

                val lines = item.select("p").map { it.text() }
                val title = lines.firstOrNull()?.ifBlank { null } ?: return@mapNotNull null
                val image = item.selectFirst("img[src*=image-proxy]")
                val address = image?.attr("src")?.let(base::resolve)
                RecentTitle(
                    title = title,
                    poster =
                        address?.let {
                            val poster = Picture.showOf(title)?.let { show -> Place.Kept(Picture.nameOfShow(show)) }
                            Picture("recent|${lines.joinToString("|")}", listOfNotNull(poster, Place.Web(it.toString(), standIn = true)))
                        },
                    square = image?.parent()?.hasClass("aspect-square") == true,
                )
            }
        return PersonDetails(accounts.toMap(), recent)
    }
}

object PosterWall {
    suspend fun load(client: OkHttpClient, base: HttpUrl): List<String> {
        val result = client.fetch(Request.Builder().url(base.newBuilder().addPathSegment("cinema-posters").build()).build())
        if (!result.ok) return emptyList()
        return runCatching { WizarrJson.decodeFromString(ListSerializer(String.serializer()), result.body) }
            .getOrDefault(emptyList())
            .distinct()
            .mapNotNull { base.resolve(it)?.toString() }
    }
}

private val Unknown = setOf("", "-", "none", "null", "unknown", "n/a")

internal fun String?.known(): String? = this?.trim()?.takeUnless { it.lowercase() in Unknown }
