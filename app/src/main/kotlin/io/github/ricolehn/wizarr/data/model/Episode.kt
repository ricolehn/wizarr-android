package io.github.ricolehn.wizarr.data.model

data class Episode(val show: String, val season: Int, val number: Int, val name: String? = null) {
    companion object {

        // Wizarr writes "Harbor Nine S02E05 - Low Tide", the history here "Harbor Nine · S2 E5".
        private val TITLE = Regex("""(.+?)(?: S(\d{2,})E(\d{2,})(?: - (.*))?| · S(\d+) E(\d+))""")

        fun of(title: String): Episode? {
            val (show, season, number, name, shortSeason, shortNumber) = TITLE.matchEntire(title)?.destructured ?: return null
            return Episode(
                show,
                (season + shortSeason).toIntOrNull() ?: return null,
                (number + shortNumber).toIntOrNull() ?: return null,
                name.ifBlank { null },
            )
        }
    }
}
