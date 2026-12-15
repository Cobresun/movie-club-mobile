package cobresun.movieclub.app.core.data.dto

import kotlinx.serialization.Serializable

/**
 * A club as the server previews it (web `ClubPreview`): `GET /api/club/:slug`
 * (public), each entry of `GET /api/member/clubs`, and `GET /api/club/joinInfo/:token`
 * (plus `expiresAt`). Since web #657 it also carries the club's reviews list id and
 * feature settings, which used to be separate requests (`/list/reviews-id`, `GET /settings`,
 * both now gone).
 *
 * [type] stays a raw string: the server may add types this app doesn't know yet, and an
 * unknown one must not fail the whole clubs list.
 */
@Serializable
data class ClubPreviewDto(
    val clubId: String,
    val clubName: String,
    val slug: String,
    val slugUpdatedAt: String? = null,
    val type: String? = null,
    /** The club's hidden `reviews` system list, which works are added to for review. */
    val reviewsListId: String? = null,
    val settings: ClubSettingsDto? = null,
)

/** Feature flags (web `clubSettingsSchema`). A feature a club never set reads as off. */
@Serializable
data class ClubFeaturesDto(
    val awards: Boolean = false,
    /** AI trivia and reveals on each review (web #712). */
    val funFacts: Boolean = false,
)

@Serializable
data class ClubSettingsDto(val features: ClubFeaturesDto = ClubFeaturesDto())
