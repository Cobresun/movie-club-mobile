package cobresun.movieclub.app.club.domain

import cobresun.movieclub.app.core.domain.ClubType

/**
 * A club's optional features (web `ClubSettings.features`). AI discussion questions
 * used to be one; since web #625 they are on for every club.
 */
data class ClubFeatures(
    val awards: Boolean = false,
    /** AI fun facts and trivia on each reviewed work (web #712, experimental). */
    val funFacts: Boolean = false,
)

data class InviteInfo(
    val clubId: String,
    val clubName: String,
    val slug: String,
    val type: ClubType = ClubType.MOVIE,
)

enum class MemberRole { ADMIN, MEMBER }
