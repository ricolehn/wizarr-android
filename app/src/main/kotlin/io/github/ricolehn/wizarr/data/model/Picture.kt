package io.github.ricolehn.wizarr.data.model

import java.time.Instant

data class Picture(
    val name: String,
    val places: List<Place>,

    val alias: String? = null,
) {
    constructor(name: String, vararg places: Place) : this(name, places.toList())

    operator fun plus(place: Place): Picture = copy(places = listOf(place) + places)

    companion object {

        private val EPISODE = Regex("""(.+?)(?: S\d{2,}E\d{2,}(?: - .*)?| · S\d+ E\d+)""")

        fun showOf(title: String): String? = EPISODE.matchEntire(title)?.groupValues?.get(1)

        fun nameOfShow(show: String) = "show|$show"

        fun nameOfScene(show: String) = "scene|$show"

        fun nameOfFilm(title: String) = "film|$title"

        fun ofTitle(title: String, kind: MediaKind, days: Int): Picture {
            val show = if (kind == MediaKind.Series) showOf(title) ?: title else null
            return Picture("$kind|$title", listOfNotNull(show?.let { Place.Kept(nameOfShow(it)) }, Place.InHistory(title, kind, days)))
        }
    }
}

sealed interface Place {

    data class Kept(val name: String) : Place

    data class Web(val url: String, val standIn: Boolean = false) : Place

    data class OnServer(val serverId: Int, val path: String) : Place

    data class OnPage(val accountId: Int, val title: String, val since: Instant) : Place

    data class InHistory(val title: String, val kind: MediaKind?, val days: Int) : Place

    data class FaceOf(val accountId: Int) : Place
}
