package cobresun.movieclub.app.club.data.dto

import cobresun.movieclub.app.core.data.dto.ClubSettingsDto
import kotlinx.serialization.Serializable

/** Partial update (web `clubSettingsUpdateSchema`): null fields are left out of the body. */
@Serializable
data class ClubFeaturesPatchDto(
    val awards: Boolean? = null,
    val funFacts: Boolean? = null,
)

@Serializable
data class ClubSettingsPatchDto(val features: ClubFeaturesPatchDto)

@Serializable
data class NameRequestDto(val name: String)

@Serializable
data class SlugRequestDto(val slug: String)

@Serializable
data class SlugResponseDto(val slug: String)

@Serializable
data class TokenRequestDto(val token: String)

/** `GET /api/club/joinInfo/:token`: the invited club's full preview plus when the invite lapses. */
@Serializable
data class InviteInfoDto(
    val clubId: String,
    val clubName: String,
    val slug: String,
    val type: String? = null,
    val reviewsListId: String? = null,
    val settings: ClubSettingsDto? = null,
    val expiresAt: String? = null,
)
