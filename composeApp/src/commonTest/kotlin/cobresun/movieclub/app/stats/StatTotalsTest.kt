package cobresun.movieclub.app.stats

import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.MemberScore
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.stats.domain.comparisonText
import cobresun.movieclub.app.stats.domain.computePickerLeaderboard
import cobresun.movieclub.app.stats.domain.computeStatTotals
import cobresun.movieclub.app.stats.domain.computeTasteSimilarity
import cobresun.movieclub.app.stats.domain.isWrappedSeason
import cobresun.movieclub.app.stats.domain.newWrappedYear
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Year totals, "Who Picks Best?" and Wrapped season: the statistics added after the October sync. */
class StatTotalsTest {
    private val ann = Member("a", "a@x", "Ann Lee")
    private val bob = Member("b", "b@x", "Bob")
    private val cat = Member("c", "c@x", "Cat")

    private fun movie(id: String, scores: Map<String, Double>, addedAt: String = "2025-03-01T00:00:00Z", runtime: Int? = null, addedBy: String? = null): Review {
        val ms = scores.mapValues { (u, v) -> MemberScore("s$id$u", u, v, addedAt) }
        return Review(
            Work(
                id, WorkType.MOVIE, "T$id", addedAt, null, null, "ext$id", addedBy,
                WorkDetails.Movie(null, null, null, runtime, emptyList(), emptyList(), emptyList(), null, null),
            ),
            ms,
            ms.values.takeIf { it.isNotEmpty() }?.map { it.value }?.average(),
        )
    }

    // --- Totals ---

    @Test fun totalsKeepEachYearBesideAllTime() {
        val reviews = listOf(
            movie("1", mapOf("a" to 5.0), "2024-05-01T00:00:00Z", runtime = 100),
            movie("2", mapOf("b" to 5.0), "2025-05-01T00:00:00Z", runtime = 90),
            movie("3", mapOf("a" to 5.0), "2025-06-01T00:00:00Z", runtime = 80),
        )
        val totals = computeStatTotals(reviews, currentUserId = "a")
        assertEquals(listOf(2025, 2024), totals.years)
        assertEquals(3, totals.allTime.summary.workCount)
        assertEquals(270, totals.allTime.summary.runtimeMinutes)
        assertEquals(2, totals.allTime.yourCount)
        assertNull(totals.allTime.previous)

        val year = totals.byYear.getValue(2025)
        assertEquals(2, year.summary.workCount)
        assertEquals(170, year.summary.runtimeMinutes)
        assertEquals(1, year.yourCount)
        assertEquals("1 more than 2024 (1)", year.comparisonText())
        assertNull(totals.byYear.getValue(2024).comparisonText())
    }

    @Test fun comparisonSaysSameOrFewer() {
        val same = listOf(movie("1", mapOf("a" to 5.0), "2024-05-01T00:00:00Z"), movie("2", mapOf("a" to 5.0), "2025-05-01T00:00:00Z"))
        assertEquals("Same as 2024 (1)", computeStatTotals(same, null).byYear.getValue(2025).comparisonText())
        val fewer = same + movie("3", mapOf("a" to 5.0), "2024-07-01T00:00:00Z")
        assertEquals("1 fewer than 2024 (2)", computeStatTotals(fewer, null).byYear.getValue(2025).comparisonText())
    }

    @Test fun yourCountOnlyForAViewerWhoScoredHere() {
        val reviews = listOf(movie("1", mapOf("a" to 5.0)))
        assertNull(computeStatTotals(reviews, "z").allTime.yourCount)
        assertNull(computeStatTotals(reviews, null).allTime.yourCount)
    }

    // --- Who picks best ---

    @Test fun pickersRankByTheClubAverageOfWhatTheyAdded() {
        val reviews = listOf(
            movie("1", mapOf("a" to 9.0, "b" to 7.0), addedBy = "a"),
            movie("2", mapOf("a" to 4.0, "b" to 6.0), addedBy = "a"),
            movie("3", mapOf("a" to 9.0, "b" to 9.0), addedBy = "b"),
            movie("4", mapOf("a" to 1.0), addedBy = null),
            movie("5", mapOf("a" to 1.0), addedBy = "gone"),
        )
        val board = computePickerLeaderboard(reviews, listOf(ann, bob, cat))
        assertEquals(listOf("b", "a"), board.map { it.member.id })
        assertEquals(9.0, board[0].averageScore)
        assertEquals(1, board[0].pickCount)
        val ann = board[1]
        assertEquals(6.5, ann.averageScore)
        assertEquals(2, ann.pickCount)
        assertEquals("1" to 8.0, ann.best.work.id to ann.best.value)
        assertEquals("2" to 5.0, ann.worst.work.id to ann.worst.value)
    }

    // --- Taste similarity orientation ---

    @Test fun scopedTasteSimilarityPutsTheMemberFirstWithTheirScores() {
        val reviews = (1..3).map { movie("$it", mapOf("a" to 8.0, "b" to 6.0)) }
        val pair = computeTasteSimilarity(reviews, listOf(ann, bob), "b").mostSimilar!!
        assertEquals("b" to "a", pair.memberA.id to pair.memberB.id)
        assertEquals(6.0 to 8.0, pair.bestAgreements.first().let { it.scoreA to it.scoreB })
    }

    // --- Wrapped season ---

    @Test fun wrappedSeasonRunsJanuaryFirstThroughFourteenth() {
        assertFalse(isWrappedSeason(Instant.parse("2026-12-31T23:59:59Z")))
        assertTrue(isWrappedSeason(Instant.parse("2027-01-01T00:00:00Z")))
        assertTrue(isWrappedSeason(Instant.parse("2027-01-14T23:59:59Z")))
        assertFalse(isWrappedSeason(Instant.parse("2027-01-15T00:00:00Z")))
    }

    @Test fun newWrappedYearIsLastYearsInSeasonOnly() {
        val works = listOf(movie("1", mapOf("a" to 5.0), "2024-06-01T00:00:00Z"), movie("2", mapOf("a" to 5.0), "2025-06-01T00:00:00Z"))
        assertEquals(2025, newWrappedYear(works, Instant.parse("2026-01-05T00:00:00Z")))
        assertNull(newWrappedYear(works, Instant.parse("2026-01-15T00:00:00Z")))
        // The club's newest Wrapped is older than last year: nothing new.
        assertNull(newWrappedYear(works, Instant.parse("2027-01-05T00:00:00Z")))
    }
}
