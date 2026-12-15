package cobresun.movieclub.app.core.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * A movie or book that belongs to a club, as it appears on one of the club's
 * lists (a user list or the reviews list).
 *
 * @param addedAt ISO-8601 instant the work was added to its list; sorts lexicographically.
 * @param imageUrl best available poster/cover URL (fully qualified).
 */
data class Work(
    val id: String,
    val type: WorkType,
    val title: String,
    val addedAt: String,
    val addedDate: LocalDate?,
    val imageUrl: String?,
    val externalId: String?,
    val addedByUserId: String?,
    val details: WorkDetails?,
    /** The work this is part of: a TV episode's show (web #542). Null for everything else. */
    val parentId: String? = null,
) {
    /**
     * The UTC calendar year the work was added (reviewed), matching the web and
     * server, which bucket by the ISO instant's year rather than the device's
     * time zone (a New Year's Eve review in the Americas is still last year's).
     */
    val addedYearUtc: Int?
        get() = runCatching { Instant.parse(addedAt).toLocalDateTime(TimeZone.UTC).year }.getOrNull()

    /** Release year for movies, first publish year for books, (first) air year for TV. */
    val year: Int?
        get() = when (details) {
            is WorkDetails.Movie -> details.releaseDate?.take(4)?.toIntOrNull()
            is WorkDetails.Book -> details.firstPublishYear
            is WorkDetails.Tv -> details.airYear
            null -> null
        }

    val tv: WorkDetails.Tv? get() = details as? WorkDetails.Tv

    /**
     * The title where the work stands alone (a details sheet, Score Assist, a shared
     * page): an episode's own title ("Half Loop") means nothing away from its season,
     * so it carries its show's name (web `workTitle`).
     */
    val displayTitle: String
        get() = tv?.takeIf { it.level == TvLevel.EPISODE }?.let { "${it.showTitle}: ${it.title}" } ?: title

    /** What this one work is called: "show"/"episode" for TV, else its type's noun (web `workNoun`). */
    val noun: String
        get() = when (tv?.level) {
            TvLevel.SHOW -> "show"
            TvLevel.EPISODE -> "episode"
            else -> type.clubType.config.noun
        }

    /**
     * Whether statistics and review facts count this work (web `isScoredUnit`). Every
     * movie and book is; a TV club counts episodes, since a show it also scored on its
     * own would count the same series again.
     */
    val isScoredUnit: Boolean
        get() = type != WorkType.TV || tv?.level == TvLevel.EPISODE

    /** A landscape frame of the work itself, for episodes, whose poster is their show's. */
    val stillUrl: String?
        get() = tv?.takeIf { it.level == TvLevel.EPISODE }?.stillUrl
}

/** Provider metadata for a work. Discriminated by media kind. */
sealed interface WorkDetails {
    data class Movie(
        val overview: String?,
        val tagline: String?,
        val releaseDate: String?,
        val runtimeMinutes: Int?,
        val genres: List<String>,
        val directors: List<String>,
        val castNames: List<String>,
        val voteAverage: Double?,
        val backdropUrl: String?,
        /** Full cast with characters; only present from the per-work details endpoint. */
        val cast: List<CastMember> = emptyList(),
        /** Server-filtered major cast (top-billed or popular), used for "Familiar face" facts. */
        val majorCastNames: List<String> = emptyList(),
        /** IMDb title id ("tt0078748"), for the IMDb link. */
        val imdbId: String? = null,
        /** Director name -> TMDB profile photo, for those who have one (Wrapped, stats leaderboards). */
        val directorImageUrls: Map<String, String> = emptyMap(),
        /** Production company names (TMDB `production_companies`), for the Studio filter. */
        val productionCompanies: List<String> = emptyList(),
        /** The TMDB collection (a series of sequels and prequels) it belongs to, by id (web #669). */
        val collectionId: String? = null,
        /** ISO 639-1 original language ("en"), a gentle Score Assist similarity nudge. */
        val originalLanguage: String? = null,
    ) : WorkDetails

    data class Book(
        val description: String?,
        val authors: List<String>,
        val subjects: List<String>,
        val firstPublishYear: Int?,
        val pageCount: Int?,
        val coverUrl: String?,
    ) : WorkDetails

    /**
     * TV metadata (web `TvDataSummary`). One shape covers a show and its episodes: an
     * episode carries its show's series fields (genres, creators, cast) beside its own
     * still and runtime.
     */
    data class Tv(
        val level: TvLevel,
        /** TMDB show id, shared by every work under the same show. */
        val showId: String,
        /** The show's name, on an episode too. */
        val showTitle: String,
        val seasonNumber: Int?,
        val episodeNumber: Int?,
        /** This work's own name: the episode title or the show's. */
        val title: String,
        val overview: String?,
        /** The show's poster. */
        val posterUrl: String?,
        /** The episode's still (landscape). */
        val stillUrl: String?,
        val backdropUrl: String?,
        /** First air date for a show, the air date for an episode ("2022-02-18"). */
        val airDate: String?,
        val runtimeMinutes: Int?,
        val genres: List<String>,
        val creators: List<String>,
        val networks: List<String>,
        /** Billed-order names from the show's aggregate credits. */
        val castNames: List<String>,
        val status: String?,
        val numberOfSeasons: Int?,
        /** Show level only: every season TMDB lists, scored or not. */
        val seasons: List<TvSeasonSummary>,
        val voteAverage: Double?,
        /** The show's recurring cast; only from the per-work details endpoint. */
        val cast: List<CastMember> = emptyList(),
    ) : WorkDetails {
        val airYear: Int? get() = airDate?.take(4)?.toIntOrNull()
    }
}

/** One season of a show, as its metadata lists it. */
data class TvSeasonSummary(
    val seasonNumber: Int,
    val name: String,
    /** Episodes TMDB lists for the season: the coverage denominator. */
    val episodeCount: Int,
    val airDate: String? = null,
)

data class CastMember(
    val name: String,
    val character: String?,
    val profileImageUrl: String?,
)

/**
 * This work with the full [details] from the details endpoint, which doesn't know the
 * work's address: a TV episode keeps its season and number from the summary it had.
 */
fun Work.withFullDetails(details: WorkDetails?): Work {
    if (details == null) return this
    val full = details as? WorkDetails.Tv ?: return copy(details = details)
    val known = this.details as? WorkDetails.Tv ?: TvAddress.parse(externalId)?.let { address ->
        return copy(details = full.copy(seasonNumber = full.seasonNumber ?: address.seasonNumber, episodeNumber = full.episodeNumber ?: address.episodeNumber))
    } ?: return copy(details = full)
    return copy(
        details = full.copy(
            seasonNumber = full.seasonNumber ?: known.seasonNumber,
            episodeNumber = full.episodeNumber ?: known.episodeNumber,
            stillUrl = full.stillUrl ?: known.stillUrl,
        ),
    )
}
