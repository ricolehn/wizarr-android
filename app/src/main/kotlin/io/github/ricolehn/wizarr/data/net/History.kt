package io.github.ricolehn.wizarr.data.net

import io.github.ricolehn.wizarr.data.model.MediaKind
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.Place
import io.github.ricolehn.wizarr.data.model.Viewer
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.model.parseServerTime
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

@Serializable
internal class PlayDto(
    val id: Long = 0,
    val active: Boolean = false,
    @SerialName("server_id") val serverId: Int? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("user_name") val userName: String? = null,
    @SerialName("display_user_name") val displayUserName: String? = null,
    @SerialName("wizarr_user_id") val accountId: Int? = null,
    @SerialName("media_title") val mediaTitle: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("series_name") val seriesName: String? = null,
    @SerialName("season_number") val season: Int? = null,
    @SerialName("episode_number") val episode: Int? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("display_duration_seconds") val seconds: Double? = null,
    @SerialName("client_name") val client: String? = null,
    @SerialName("device_name") val device: String? = null,
    @SerialName("artwork_url") val artwork: String? = null,
) {
    fun toModel(): WatchEvent? {
        val started: Instant = parseServerTime(startedAt) ?: return null
        val series = seriesName?.ifBlank { null }

        val number = if (series != null && (season ?: 0) != 0 && (episode ?: 0) != 0) "S$season E$episode" else null
        val counted = series ?: mediaTitle.orEmpty()
        val title = listOfNotNull(counted, number).joinToString(" · ")
        val kind = MediaKind.of(mediaType)
        return WatchEvent(
            id = id,
            title = title,
            kind = kind,
            person = displayUserName ?: userName ?: "",
            startedAt = started,
            watched = seconds?.takeIf { it > 0 }?.let { Duration.ofSeconds(it.toLong()) },
            device = device ?: client,
            active = active,
            counted = counted,
            poster = poster(title, counted, kind, series ?: Picture.showOf(counted), started),
            accountId = accountId,
            viewer = if (serverId != null && !userId.isNullOrBlank()) Viewer(serverId, userId) else null,
        )
    }

    private fun poster(title: String, counted: String, kind: MediaKind, show: String?, started: Instant): Picture? {
        if (counted.isEmpty()) return null
        val address = artwork?.toHttpUrlOrNull()

        if (address == null || serverId == null) return Picture("play|$kind|$counted", Place.InHistory(counted, kind, days = 0))
        val open = openPath(address)?.let { Place.OnServer(serverId, it) }
        val page = accountId?.let { Place.OnPage(it, title, started) }

        val others =
            when {
                show != null -> listOf(Place.Kept(Picture.nameOfShow(show)), Place.Kept(Picture.nameOfScene(show)), page)
                kind == MediaKind.Movie -> listOf(page, Place.Kept(Picture.nameOfFilm(counted)))
                else -> listOf(page)
            }
        return Picture(

            name = "art|$serverId|${address.encodedPath}|${address.queryParameter("url").orEmpty()}",
            places = (listOf(open) + others).filterNotNull(),

            alias = if (show != null && open == null) Picture.nameOfScene(show) else null,
        )
    }
}

private fun openPath(address: HttpUrl): String? =
    OpenPaths.firstNotNullOfOrNull { (path, size) -> path.find(address.encodedPath)?.let { it.value + size } }

private val OpenPaths =
    listOf(
        Regex("/Items/[^/]+/Images/Primary$") to "?maxHeight=480&quality=90",
        Regex("/api/items/[^/]+/cover$") to "?width=480",
        Regex("/assets/romm/.+$") to "",
    )
