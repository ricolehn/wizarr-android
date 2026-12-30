package io.github.ricolehn.wizarr.data.model

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Picture(
    val name: String,
    val places: List<Place>,

    val alias: String? = null,
) {
    constructor(name: String, vararg places: Place) : this(name, places.toList())

    operator fun plus(place: Place): Picture = copy(places = listOf(place) + places)

    companion object {

        fun showOf(title: String): String? = Episode.of(title)?.show

        fun nameOfShow(show: String) = "show|$show"

        fun nameOfScene(show: String) = "scene|$show"

        fun nameOfFilm(title: String) = "film|$title"

        fun ofTitle(title: String, kind: MediaKind, days: Int): Picture {
            val show = if (kind == MediaKind.Series) showOf(title) ?: title else null
            return Picture("$kind|$title", listOfNotNull(show?.let { Place.Kept(nameOfShow(it)) }, Place.InHistory(title, kind, days)))
        }
    }
}

@Serializable
sealed interface Place {

    @Serializable @SerialName("kept") data class Kept(val name: String) : Place

    @Serializable @SerialName("web") data class Web(val url: String, val standIn: Boolean = false) : Place

    @Serializable @SerialName("server") data class OnServer(val serverId: Int, val path: String) : Place

    @Serializable
    @SerialName("page")
    data class OnPage(val accountId: Int, val title: String, @Serializable(InstantSerializer::class) val since: Instant) : Place

    @Serializable @SerialName("history") data class InHistory(val title: String, val kind: MediaKind?, val days: Int) : Place

    @Serializable @SerialName("face") data class FaceOf(val accountId: Int) : Place
}
