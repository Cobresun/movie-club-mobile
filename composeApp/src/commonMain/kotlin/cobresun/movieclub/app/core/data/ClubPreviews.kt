package cobresun.movieclub.app.core.data

import cobresun.movieclub.app.club.domain.ClubFeatures
import cobresun.movieclub.app.core.data.dto.ClubPreviewDto
import cobresun.movieclub.app.core.data.dto.ClubSettingsDto
import cobresun.movieclub.app.core.data.dto.ClubFeaturesDto
import cobresun.movieclub.app.core.domain.Constants.BASE_URL
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.flatMap
import cobresun.movieclub.app.core.domain.onSuccess
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.encodeURLPathPart

fun ClubFeaturesDto.toClubFeatures() = ClubFeatures(awards = awards, funFacts = funFacts)

/**
 * `GET /api/club/:slug`, and what every club preview carries beyond the club itself.
 *
 * Web #657 moved the reviews list id and the feature settings onto the preview
 * (`/api/member/clubs`, `/api/club/:slug`, `/api/club/joinInfo/:token`) and removed
 * `GET /list/reviews-id` and `GET /settings`. Whoever holds a preview passes it to
 * [remember], so the clubs list a member already has answers both without a request
 * (web #645/#646: open a club from the list the member already has).
 */
class ClubPreviews(
    private val httpClient: HttpClient,
    private val caches: SessionCaches,
) {
    suspend fun fetch(clubSlug: String): Result<ClubPreviewDto, DataError.Remote> =
        safeCall<ClubPreviewDto> { httpClient.get("$BASE_URL/api/club/${clubSlug.encodeURLPathPart()}") }
            .onSuccess { remember(it) }

    /** The club's hidden reviews list, which reviews are added to and removed from. */
    suspend fun reviewsListId(clubSlug: String): Result<String, DataError.Remote> =
        caches.reviewsListId.get(clubSlug) {
            fetch(clubSlug).flatMap { preview ->
                preview.reviewsListId?.let { Result.Success(it) } ?: Result.Error(DataError.Remote.UNKNOWN)
            }
        }

    /** The club's feature settings as the preview states them (all off if it has none). */
    suspend fun settings(clubSlug: String): Result<ClubSettingsDto, DataError.Remote> =
        caches.offline.readThrough(OfflineKeys.features(clubSlug), ClubSettingsDto.serializer()) {
            fetch(clubSlug).flatMap { Result.Success(it.settings ?: ClubSettingsDto()) }
        }

    suspend fun remember(previews: List<ClubPreviewDto>) = previews.forEach { remember(it) }

    suspend fun remember(preview: ClubPreviewDto) {
        preview.reviewsListId?.let { caches.reviewsListId.put(preview.slug, it) }
        preview.settings?.let { rememberSettings(preview.slug, it) }
    }

    /** Settings a write returned, or a preview carried: the club's screens follow them at once. */
    suspend fun rememberSettings(clubSlug: String, settings: ClubSettingsDto) {
        caches.offline.save(OfflineKeys.features(clubSlug), ClubSettingsDto.serializer(), settings)
        caches.features.put(clubSlug, settings.features.toClubFeatures())
    }
}
