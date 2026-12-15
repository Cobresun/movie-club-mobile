package cobresun.movieclub.app.core.domain

/** API routes address a club by [slug]; [id] is only for identity comparisons. */
data class Club(
    val id: String,
    val slug: String,
    val name: String,
    val type: ClubType = ClubType.MOVIE,
)

enum class ClubType(val value: String) {
    MOVIE("movie"),
    BOOK("book"),

    /** Scores episodes of the shows it adds; seasons and shows roll up (web #542). */
    TV("tv");

    companion object {
        /**
         * The type the server names. One this app doesn't know yet reads as a movie club
         * rather than failing the whole clubs list.
         */
        fun from(value: String?): ClubType = entries.firstOrNull { it.value == value } ?: MOVIE
    }
}
