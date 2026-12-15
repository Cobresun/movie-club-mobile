package cobresun.movieclub.app.reviews.data

import cobresun.movieclub.app.BuildKonfig
import cobresun.movieclub.app.core.data.mappers.tmdbImageUrl
import cobresun.movieclub.app.core.data.safeCall
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.map
import cobresun.movieclub.app.reviews.domain.TvEpisode
import cobresun.movieclub.app.reviews.domain.TvSeasonRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `GET /3/tv/{id}/season/{n}` (web `TMDBTvSeasonData`). */
@Serializable
data class TmdbTvSeasonDto(
    val episodes: List<TmdbTvEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbTvEpisodeDto(
    @SerialName("episode_number") val episodeNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("still_path") val stillPath: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
)

fun TmdbTvEpisodeDto.toEpisode() = TvEpisode(
    episodeNumber = episodeNumber,
    name = name?.takeIf { it.isNotBlank() },
    overview = overview?.takeIf { it.isNotBlank() },
    stillUrl = tmdbImageUrl(stillPath, "w300"),
    airDate = airDate?.takeIf { it.isNotBlank() },
    runtimeMinutes = runtime?.takeIf { it > 0 },
    voteAverage = voteAverage,
)

/** Season listings, kept for the session: a long show's are fetched only as they're opened. */
class TmdbTvSeasonRepository(private val httpClient: HttpClient) : TvSeasonRepository {
    private val mutex = Mutex()
    private val cache = mutableMapOf<String, List<TvEpisode>>()

    override suspend fun getEpisodes(showId: String, seasonNumber: Int): Result<List<TvEpisode>, DataError.Remote> {
        val key = "$showId:$seasonNumber"
        mutex.withLock { cache[key] }?.let { return Result.Success(it) }
        return safeCall<TmdbTvSeasonDto> {
            httpClient.get("https://api.themoviedb.org/3/tv/$showId/season/$seasonNumber") {
                url {
                    parameters.append("api_key", BuildKonfig.TMDB_API_KEY)
                    parameters.append("language", "en-US")
                }
            }
        }.map { dto ->
            dto.episodes.map { it.toEpisode() }.also { episodes -> mutex.withLock { cache[key] = episodes } }
        }
    }
}
