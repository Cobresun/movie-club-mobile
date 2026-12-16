package cobresun.movieclub.app.providers.domain

import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result

/** A subscription streaming service a movie is available on. */
data class WatchProvider(
    val id: Int,
    val name: String,
    val logoUrl: String?,
)

/**
 * Where a movie streams in one region (TMDB data, powered by JustWatch).
 * @param link JustWatch page for the movie in that region.
 */
data class WatchAvailability(
    val providers: List<WatchProvider>,
    val link: String?,
)

/** Looks up streaming availability for movies and TV shows. */
@MustUseReturnValues
interface WatchProvidersRepository {
    /**
     * Subscription ("flatrate") services for TMDB resource [tmdbPath] (`movie/27205`,
     * `tv/95396`; see `watchProvidersPath`) in [region] (ISO 3166-1, e.g. "US"),
     * ordered by display priority. Null when nothing is available there; never falls back to
     * another region.
     */
    suspend fun getProviders(tmdbPath: String, region: String): Result<WatchAvailability?, DataError.Remote>

    /**
     * Logo URLs of the streaming services TMDB lists in [region], keyed by service name
     * (the names the club's streaming index uses), for the streaming filter's chips.
     */
    suspend fun getServiceLogos(region: String): Result<Map<String, String>, DataError.Remote> =
        Result.Success(emptyMap())
}
