package cobresun.movieclub.app.core.domain

/**
 * Where something sits in a TV show, as TMDB numbers it (web `lib/types/tv.ts`).
 * A TV work's external id carries it as a string: `"95396"` is the show,
 * `"95396:1:4"` the fourth episode of its first season. A season (`"95396:1"`)
 * is never a work: its scores are each member's average over their episodes.
 */
data class TvAddress(
    val showId: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
) {
    val level: TvLevel
        get() = when {
            episodeNumber != null -> TvLevel.EPISODE
            seasonNumber != null -> TvLevel.SEASON
            else -> TvLevel.SHOW
        }

    /** The string stored as the work's external id. */
    fun format(): String = listOfNotNull(showId, seasonNumber?.toString(), episodeNumber?.toString()).joinToString(SEPARATOR)

    companion object {
        private const val SEPARATOR = ":"
        private val DIGITS = Regex("^\\d+$")

        /** Null for anything that isn't an address, so a foreign external id reads as "not TV". */
        fun parse(externalId: String?): TvAddress? {
            if (externalId.isNullOrEmpty()) return null
            val parts = externalId.split(SEPARATOR)
            if (parts.size > 3 || !DIGITS.matches(parts[0])) return null
            val season = parts.getOrNull(1)?.let { if (DIGITS.matches(it)) it.toInt() else return null }
            val episode = parts.getOrNull(2)?.let { if (DIGITS.matches(it)) it.toInt() else return null }
            return TvAddress(parts[0], season, episode)
        }
    }
}

enum class TvLevel { SHOW, SEASON, EPISODE }

/** "S01E04", the code an episode is known by. */
fun episodeCode(seasonNumber: Int, episodeNumber: Int): String =
    "S${seasonNumber.toString().padStart(2, '0')}E${episodeNumber.toString().padStart(2, '0')}"

/**
 * The TMDB resource listing where to stream a work (`movie/27205`, `tv/95396`), or null
 * when it has none (books). An episode streams wherever its show does (web #664).
 */
fun watchProvidersPath(type: WorkType, externalId: String?): String? {
    if (externalId.isNullOrBlank()) return null
    return when (type) {
        WorkType.MOVIE -> "movie/$externalId"
        WorkType.TV -> TvAddress.parse(externalId)?.let { "tv/${it.showId}" }
        WorkType.BOOK -> null
    }
}
