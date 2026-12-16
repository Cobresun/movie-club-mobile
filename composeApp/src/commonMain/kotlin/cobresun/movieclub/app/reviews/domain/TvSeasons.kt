package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result

/** One episode as TMDB lists it in its season (web `TMDBTvEpisodeData`). */
data class TvEpisode(
    val episodeNumber: Int,
    val name: String?,
    val overview: String?,
    val stillUrl: String?,
    /** ISO calendar day it airs or aired ("2022-02-18"). */
    val airDate: String?,
    val runtimeMinutes: Int?,
    val voteAverage: Double?,
)

/**
 * A season's episode listing, straight from TMDB: which episodes exist (and which
 * have aired) is TMDB's to say; which the club scored is the reviews list's.
 */
@MustUseReturnValues
interface TvSeasonRepository {
    suspend fun getEpisodes(showId: String, seasonNumber: Int): Result<List<TvEpisode>, DataError.Remote>
}
