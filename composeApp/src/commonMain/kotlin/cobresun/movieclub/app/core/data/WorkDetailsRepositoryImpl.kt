package cobresun.movieclub.app.core.data

import cobresun.movieclub.app.core.data.mappers.toWorkDetails
import cobresun.movieclub.app.core.domain.Constants.BASE_URL
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkDetailsRepository
import cobresun.movieclub.app.core.domain.map
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement

/**
 * `GET /api/club/:slug/work/:workId/details`, shared by the reviews and lists sheets, and
 * `GET /api/club/:slug/list/cast-names` and `list/streaming-services`, which the cast and
 * streaming filters of both read.
 */
class WorkDetailsRepositoryImpl(
    private val httpClient: HttpClient,
    private val caches: SessionCaches,
) : WorkDetailsRepository {
    override suspend fun getWorkDetails(clubSlug: String, workId: String): Result<WorkDetails?, DataError.Remote> =
        caches.offline.readThrough(OfflineKeys.workDetails(clubSlug, workId), JsonElement.serializer()) {
            safeCall<JsonElement> { httpClient.get("$BASE_URL/api/club/$clubSlug/work/$workId/details") }
        }.map { it.toWorkDetails() }

    override suspend fun getCastNames(clubSlug: String, refresh: Boolean): Result<Map<String, List<String>>, DataError.Remote> =
        caches.castNames.get(clubSlug, refresh) {
            caches.offline.readThrough(OfflineKeys.castNames(clubSlug), castNamesSerializer) {
                safeCall<Map<String, List<String>>> { httpClient.get("$BASE_URL/api/club/$clubSlug/list/cast-names") }
            }
        }

    override suspend fun getStreamingServices(
        clubSlug: String,
        region: String,
        refresh: Boolean,
    ): Result<Map<String, List<String>>, DataError.Remote> =
        caches.streamingServices.get(clubSlug, refresh) {
            caches.offline.readThrough(OfflineKeys.streamingServices(clubSlug, region), castNamesSerializer) {
                safeCall<Map<String, List<String>>> {
                    httpClient.get("$BASE_URL/api/club/$clubSlug/list/streaming-services") {
                        url { parameters.append("region", region) }
                    }
                }
            }
        }

    private val castNamesSerializer = MapSerializer(String.serializer(), ListSerializer(String.serializer()))
}
