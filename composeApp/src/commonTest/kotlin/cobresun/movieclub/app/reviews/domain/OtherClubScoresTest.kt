package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.WorkType
import kotlin.test.Test
import kotlin.test.assertEquals

class OtherClubScoresTest {
    private fun scored(club: String, score: Double, ext: String? = "603", type: WorkType = WorkType.MOVIE, date: String = "2025-01-01") =
        ScoredWork("w-$club-$date", type, "The Matrix", null, ext, emptyList(), score, "id-$club", "Club $club", club, date)

    @Test
    fun offersTheSameWorkFromOtherClubsMostRecentFirst() {
        val offers = OtherClubScores.from(
            listOf(
                scored("here", 9.0),
                scored("a", 7.5, date = "2024-03-01"),
                scored("b", 8.0, date = "2025-06-01"),
                scored("c", 6.0, ext = "604"),
                scored("d", 5.0, type = WorkType.BOOK),
            ),
            WorkType.MOVIE, "603", currentClubSlug = "here",
        )
        assertEquals(listOf("b" to 8.0, "a" to 7.5), offers.map { it.clubSlug to it.score })
    }

    @Test
    fun leavesOutAScoreEqualToTheOneAlreadyGivenAndWorksWithoutAnId() {
        val scores = listOf(scored("a", 7.0), scored("b", 8.0))
        assertEquals(listOf("b"), OtherClubScores.from(scores, WorkType.MOVIE, "603", "here", existing = 7.0).map { it.clubSlug })
        assertEquals(emptyList(), OtherClubScores.from(listOf(scored("a", 7.0, ext = null)), WorkType.MOVIE, null, "here"))
    }
}
