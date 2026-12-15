package cobresun.movieclub.app.providers.data

import cobresun.movieclub.app.BuildKonfig
import cobresun.movieclub.app.core.data.safeCall
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.map
import cobresun.movieclub.app.providers.domain.WatchAvailability
import cobresun.movieclub.app.providers.domain.WatchProvider
import cobresun.movieclub.app.providers.domain.WatchProvidersRepository
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WatchProvidersResponseDto(
    val results: Map<String, WatchProvidersRegionDto> = emptyMap(),
)

@Serializable
data class WatchProvidersRegionDto(
    val link: String? = null,
    val flatrate: List<WatchProviderDto> = emptyList(),
)

@Serializable
data class WatchProviderDto(
    @SerialName("provider_id") val providerId: Int,
    @SerialName("provider_name") val providerName: String = "",
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("display_priority") val displayPriority: Int = Int.MAX_VALUE,
)

/** `GET /3/watch/providers/{movie|tv}?watch_region=`: every service TMDB knows in a region. */
@Serializable
data class WatchProviderListDto(
    val results: List<WatchProviderDto> = emptyList(),
)

/** Name -> logo URL, the first logo winning when the movie and TV lists both name a service. */
fun List<WatchProviderListDto>.toLogos(): Map<String, String> {
    val logos = LinkedHashMap<String, String>()
    for (list in this) {
        for (provider in list.results) {
            val path = provider.logoPath ?: continue
            if (provider.providerName.isNotBlank() && provider.providerName !in logos) {
                logos[provider.providerName] = "$LOGO_BASE$path"
            }
        }
    }
    return logos
}

private const val LOGO_BASE = "https://image.tmdb.org/t/p/w92"

/** Subscription services only (matches web WatchProviders.vue); null when the region has none. */
fun WatchProvidersResponseDto.toAvailability(region: String): WatchAvailability? {
    val regionData = results[region.uppercase()] ?: return null
    val providers = regionData.flatrate
        .sortedBy { it.displayPriority }
        .map { WatchProvider(it.providerId, it.providerName, it.logoPath?.let { p -> "$LOGO_BASE$p" }) }
    if (providers.isEmpty()) return null
    return WatchAvailability(providers, regionData.link)
}

class TmdbWatchProvidersRepository(
    private val httpClient: HttpClient,
) : WatchProvidersRepository {
    private val cache = mutableMapOf<String, WatchProvidersResponseDto>()
    private val logos = mutableMapOf<String, Map<String, String>>()

    override suspend fun getProviders(tmdbPath: String, region: String): Result<WatchAvailability?, DataError.Remote> {
        cache[tmdbPath]?.let { return Result.Success(it.toAvailability(region)) }
        return safeCall<WatchProvidersResponseDto> {
            httpClient.get("https://api.themoviedb.org/3/$tmdbPath/watch/providers") {
                url { parameters.append("api_key", BuildKonfig.TMDB_API_KEY) }
            }
        }.map { dto ->
            cache[tmdbPath] = dto
            dto.toAvailability(region)
        }
    }

    override suspend fun getServiceLogos(region: String): Result<Map<String, String>, DataError.Remote> {
        logos[region]?.let { return Result.Success(it) }
        // Movie and TV lists overlap but each has services the other lacks.
        val lists = mutableListOf<WatchProviderListDto>()
        for (kind in listOf("movie", "tv")) {
            when (val result = providerList(kind, region)) {
                is Result.Success -> lists += result.data
                is Result.Error -> if (lists.isEmpty()) return result
            }
        }
        return Result.Success(lists.toLogos().also { logos[region] = it })
    }

    private suspend fun providerList(kind: String, region: String): Result<WatchProviderListDto, DataError.Remote> =
        safeCall {
            httpClient.get("https://api.themoviedb.org/3/watch/providers/$kind") {
                url {
                    parameters.append("api_key", BuildKonfig.TMDB_API_KEY)
                    parameters.append("watch_region", region)
                }
            }
        }
}
