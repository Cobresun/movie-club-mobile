package cobresun.movieclub.app.reviews.data.network

import cobresun.movieclub.app.BuildKonfig
import cobresun.movieclub.app.core.data.safeCall
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.reviews.data.dto.GiphyResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.request.get

@MustUseReturnValues
interface GiphyDataSource {
    val hasKey: Boolean
    suspend fun search(query: String): Result<GiphyResponseDto, DataError.Remote>
}

private const val GIPHY_BASE_URL = "https://api.giphy.com/v1/gifs"
private const val PAGE_SIZE = 24

class KtorGiphyDataSource(private val httpClient: HttpClient) : GiphyDataSource {
    override val hasKey: Boolean get() = BuildKonfig.GIPHY_API_KEY.isNotBlank()

    override suspend fun search(query: String): Result<GiphyResponseDto, DataError.Remote> = safeCall {
        httpClient.get("$GIPHY_BASE_URL/${if (query.isBlank()) "trending" else "search"}") {
            url {
                parameters.append("api_key", BuildKonfig.GIPHY_API_KEY)
                parameters.append("limit", PAGE_SIZE.toString())
                parameters.append("rating", "pg-13")
                if (query.isNotBlank()) parameters.append("q", query)
            }
        }
    }
}
