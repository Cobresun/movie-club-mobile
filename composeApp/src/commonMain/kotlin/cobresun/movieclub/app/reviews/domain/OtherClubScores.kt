package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.WorkType

/** A score the member already gave the same work in another of their clubs (web #634). */
data class OtherClubScore(val clubSlug: String, val clubName: String, val score: Double)

object OtherClubScores {
    /**
     * Identifies the same movie, book or episode across clubs: each club owns its own work
     * row, so only the provider's id ties them together. No external id, no identity.
     */
    fun sameWorkKey(type: WorkType, externalId: String?): String? =
        externalId?.takeIf { it.isNotBlank() }?.let { "${type.name}:$it" }

    /**
     * The member's scores for this work in their other clubs, most recent first, from
     * `GET /api/member/scores` (web `scoresFromOtherClubs`). [currentClubSlug]'s own is left
     * out, and so is any equal to [existing], which copying would not change.
     */
    fun from(
        scores: List<ScoredWork>,
        type: WorkType,
        externalId: String?,
        currentClubSlug: String?,
        existing: Double? = null,
    ): List<OtherClubScore> {
        val key = sameWorkKey(type, externalId) ?: return emptyList()
        return scores
            .filter { it.clubSlug != currentClubSlug && it.score.isFinite() && sameWorkKey(it.type, it.externalId) == key }
            .sortedByDescending { it.scoredDate }
            .distinctBy { it.clubSlug }
            .filter { it.score != existing }
            .map { OtherClubScore(it.clubSlug, it.clubName, it.score) }
    }
}
