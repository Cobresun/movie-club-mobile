package cobresun.movieclub.app.stats

import cobresun.movieclub.app.core.domain.ClubType
import cobresun.movieclub.app.core.domain.Work
import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import cobresun.movieclub.app.member.domain.Member
import cobresun.movieclub.app.reviews.domain.MemberScore
import cobresun.movieclub.app.reviews.domain.Review
import cobresun.movieclub.app.stats.domain.WrappedCardContent
import cobresun.movieclub.app.stats.domain.WrappedContext
import cobresun.movieclub.app.stats.domain.buildWrappedDeck
import cobresun.movieclub.app.stats.domain.hotTakeTrivia
import cobresun.movieclub.app.stats.domain.numberTrivia
import cobresun.movieclub.app.stats.domain.seededRandom
import cobresun.movieclub.app.stats.domain.seededShuffle
import cobresun.movieclub.app.stats.domain.tasteTwinsTrivia
import cobresun.movieclub.app.stats.domain.topPickTrivia
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TriviaTest {
    private val alice = Member("a", "a@x", "Alice Smith")
    private val bob = Member("b", "b@x", "Bob Jones")
    private val cara = Member("c", "c@x", "Cara Lee")
    private val trio = listOf(alice, bob, cara)

    private fun movie(id: String, scores: Map<String, Double>, runtime: Int? = null): Review {
        val ms = scores.mapValues { (u, v) -> MemberScore("s$id$u", u, v, "2025-06-01T00:00:00Z") }
        return Review(
            Work(
                id, WorkType.MOVIE, "T$id", "2025-06-01T00:00:00Z", null, "img$id", "ext$id", null,
                WorkDetails.Movie(null, null, null, runtime, emptyList(), emptyList(), emptyList(), null, null),
            ),
            ms,
            ms.values.map { it.value }.average(),
        )
    }

    // --- Seeded order: bit for bit the web's (values from trivia.ts under Node) ---

    @Test fun seededRandomMatchesTheWeb() {
        val random = seededRandom("2025-hours-trivia")
        assertEquals(listOf(0.25416865828447044, 0.07468569348566234, 0.9759068982675672), List(3) { random() })
    }

    @Test fun seededShuffleMatchesTheWeb() {
        assertEquals(
            listOf("e", "a", "b", "f", "d", "c"),
            listOf("a", "b", "c", "d", "e", "f").seededShuffle(seededRandom("2025-top-pick-trivia")),
        )
    }

    // --- numberTrivia (web trivia.test.ts) ---

    private fun ask(seed: String, value: Int) = numberTrivia(seed, value, "hour", "Q", "R")
    private val seeds = listOf("2023", "2024", "2025", "2026", "2027")

    @Test fun offersTheAnswerAmongFourDistinctCountsSmallestFirst() {
        for (seed in seeds) {
            val trivia = assertNotNull(ask(seed, 37))
            val counts = trivia.options.map { it.id.toInt() }
            assertEquals(4, counts.size)
            assertTrue(37 in counts)
            assertEquals(counts.sorted(), counts)
            assertEquals("37", trivia.answerId)
        }
        // The same options the web offers.
        assertEquals(listOf(37, 52, 67, 89), ask("2023", 37)!!.options.map { it.id.toInt() })
        assertEquals(listOf(13, 20, 28, 37), ask("2024", 37)!!.options.map { it.id.toInt() })
        assertEquals(listOf(19, 28, 37, 56), ask("2026", 37)!!.options.map { it.id.toInt() })
    }

    @Test fun offersFourDistinctPositiveCountsForTinyTotals() {
        for (value in 1..3) for (seed in seeds) {
            val counts = ask(seed, value)!!.options.map { it.id.toInt() }
            assertEquals(4, counts.toSet().size)
            assertTrue(value in counts)
            assertTrue(counts.all { it > 0 })
        }
    }

    @Test fun labelsACountOfOneInTheSingular() {
        val labels = ask("2025", 1)!!.options.map { it.label }
        assertTrue("1 hour" in labels)
        assertTrue("2 hours" in labels)
    }

    @Test fun hasNothingToAskWhenThereIsNothingToCount() {
        assertNull(ask("2025", 0))
    }

    @Test fun groupsThousandsInLabels() {
        val labels = numberTrivia("2025", 1240, "page", "Q", "R")!!.options.map { it.label }
        assertTrue("1,240 pages" in labels)
    }

    // --- Multiple choice ---

    @Test fun topPickNeverOffersAWorkTiedWithTheBest() {
        val works = listOf(
            movie("1", mapOf("a" to 9.0)),
            movie("2", mapOf("a" to 9.0)),
            movie("3", mapOf("a" to 4.0)),
            movie("4", mapOf("a" to 2.0)),
        )
        val trivia = assertNotNull(topPickTrivia("2025-top-pick-trivia", works, "movie"))
        assertEquals("Which movie did the club rate highest?", trivia.question)
        assertEquals("1", trivia.answerId)
        assertEquals(setOf("1", "3", "4"), trivia.options.map { it.id }.toSet())
        assertEquals("T1, averaging 9.0.", trivia.reveal)
    }

    @Test fun topPickNeedsADistractor() {
        assertNull(topPickTrivia("s", listOf(movie("1", mapOf("a" to 5.0)), movie("2", mapOf("a" to 5.0))), "movie"))
    }

    @Test fun hotTakeAsksWhoAndRevealsTheTake() {
        val works = listOf(
            movie("1", mapOf("a" to 10.0, "b" to 4.0, "c" to 3.0)),
            movie("2", mapOf("a" to 6.0, "b" to 6.0, "c" to 7.0)),
        )
        val trivia = assertNotNull(hotTakeTrivia("2025-hot-take-trivia", works, trio))
        assertEquals("Who had the club's hottest take?", trivia.question)
        assertEquals("a", trivia.answerId)
        assertEquals(setOf("Alice", "Bob", "Cara"), trivia.options.map { it.label }.toSet())
        assertEquals("Alice loved T1, giving it 10 against everyone else's 3.5.", trivia.reveal)
    }

    @Test fun tasteTwinsOffersPairsThatScoredLessAlike() {
        val works = (1..3).map { movie("$it", mapOf("a" to 8.0, "b" to 7.0, "c" to 2.0)) }
        val trivia = assertNotNull(tasteTwinsTrivia("2025-taste-twins-trivia", works, trio))
        assertEquals("a:b", trivia.answerId)
        assertEquals(3, trivia.options.size)
        assertEquals("Alice & Bob, 90% in sync.", trivia.reveal)
    }

    @Test fun deckAsksBeforeEachRevealAndScoresAtTheEnd() {
        val works = listOf(
            movie("1", mapOf("a" to 10.0, "b" to 4.0, "c" to 3.0), runtime = 120),
            movie("2", mapOf("a" to 6.0, "b" to 5.0, "c" to 7.0), runtime = 100),
            movie("3", mapOf("a" to 2.0, "b" to 3.0, "c" to 1.0), runtime = 90),
        )
        val cards = buildWrappedDeck(WrappedContext(2025, ClubType.MOVIE, works, trio))
        val ids = cards.map { it.id }
        assertTrue(ids.indexOf("hours-trivia") == ids.indexOf("hours-watched") - 1)
        assertTrue(ids.indexOf("top-pick-trivia") == ids.indexOf("top-picks") - 1)
        assertEquals("trivia-score", ids.last())
        val questions = cards.count { it.content is WrappedCardContent.Trivia }
        assertEquals(questions, (cards.last().content as WrappedCardContent.TriviaScore).questionCount)
        val hours = cards.first { it.id == "hours-trivia" }.content as WrappedCardContent.Trivia
        assertEquals("How many hours of movies did the club watch in 2025?", hours.trivia.question)
        assertEquals("5 hours across 3 movies.", hours.trivia.reveal)
    }

    @Test fun oneMovieIsNotEnoughForTheHoursQuestion() {
        val cards = buildWrappedDeck(WrappedContext(2025, ClubType.MOVIE, listOf(movie("1", mapOf("a" to 5.0), runtime = 120)), trio))
        assertTrue(cards.none { it.id == "hours-trivia" || it.id == "trivia-score" })
    }
}
