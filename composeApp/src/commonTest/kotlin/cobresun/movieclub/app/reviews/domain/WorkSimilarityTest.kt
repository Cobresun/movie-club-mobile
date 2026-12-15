package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.WorkDetails
import cobresun.movieclub.app.core.domain.WorkType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkSimilarityTest {
    private fun movie(
        directors: List<String> = emptyList(),
        actors: List<String> = emptyList(),
        genres: List<String> = emptyList(),
        companies: List<String> = emptyList(),
        releaseDate: String? = null,
        language: String? = null,
        collection: String? = null,
    ) = WorkDetails.Movie(
        overview = null, tagline = null, releaseDate = releaseDate, runtimeMinutes = null,
        genres = genres, directors = directors, castNames = actors, voteAverage = null, backdropUrl = null,
        majorCastNames = actors, productionCompanies = companies, collectionId = collection, originalLanguage = language,
    )

    private val oneOff = WorkSimilarity.scorer(emptyList())

    @Test
    fun aSequelInTheSameCollectionBeatsSharingOnlyTheLead() {
        val target = movie(directors = listOf("Lucas"), actors = listOf("Hamill"), collection = "10")
        val sequel = oneOff(target, movie(directors = listOf("Kershner"), collection = "10"))
        val sharedLead = oneOff(target, movie(actors = listOf("Hamill")))
        val otherSeries = oneOff(target, movie(collection = "11"))
        assertTrue(sequel > sharedLead)
        assertEquals(0.0, otherSeries)
    }

    @Test
    fun theNextFilmInASeriesBeatsAnotherFilmByTheSameDirector() {
        val target = movie(directors = listOf("Abrams"), collection = "10")
        val sequel = oneOff(target, movie(directors = listOf("Johnson"), collection = "10"))
        val sameDirector = oneOff(target, movie(directors = listOf("Abrams")))
        assertTrue(sequel > sameDirector)
    }

    @Test
    fun aSharedDirectorOutweighsASharedActor() {
        val target = movie(directors = listOf("Nolan"), actors = listOf("Caine"))
        assertTrue(oneOff(target, movie(actors = listOf("Caine"))) < oneOff(target, movie(directors = listOf("Nolan"))))
    }

    @Test
    fun theEraSignalDecaysWithReleaseYearDistance() {
        val target = movie(releaseDate = "2000-01-01")
        val sameYear = oneOff(target, movie(releaseDate = "2000-06-01"))
        val fifteenOff = oneOff(target, movie(releaseDate = "2015-01-01"))
        val farOff = oneOff(target, movie(releaseDate = "1950-01-01"))
        assertTrue(sameYear > fifteenOff && fifteenOff > farOff)
        assertEquals(sameYear / 2, fifteenOff, 1e-9)
    }

    @Test
    fun aRareSharedGenreCountsForMoreThanACommonOne() {
        val pool = listOf(
            movie(genres = listOf("Drama")), movie(genres = listOf("Drama")), movie(genres = listOf("Drama")),
            movie(genres = listOf("Western")),
        )
        val scorer = WorkSimilarity.scorer(pool)
        val target = movie(genres = listOf("Drama", "Western"))
        assertTrue(scorer(target, movie(genres = listOf("Western"))) > scorer(target, movie(genres = listOf("Drama"))))
    }

    @Test
    fun emptyTagsShareNothingAndMixedKindsScoreZero() {
        assertEquals(0.0, oneOff(movie(), movie()))
        val book = WorkDetails.Book(null, listOf("Herbert"), emptyList(), 1965, 412, null)
        assertEquals(0.0, oneOff(movie(directors = listOf("Herbert")), book))
        assertEquals(0.0, oneOff(null, book))
    }

    @Test
    fun aBookByTheSameAuthorIsMostAlike() {
        val target = WorkDetails.Book(null, listOf("Le Guin"), listOf("Fantasy"), 1968, 200, null)
        val sameAuthor = oneOff(target, WorkDetails.Book(null, listOf("Le Guin"), emptyList(), null, null, null))
        val sameSubject = oneOff(target, WorkDetails.Book(null, listOf("Tolkien"), listOf("Fantasy"), null, null, null))
        assertTrue(sameAuthor > sameSubject && sameSubject > 0.0)
    }

    @Test
    fun scoreAssistPrefersTheSequelAsItsPivot() {
        val collection = "10"
        fun scored(id: String, score: Double, details: WorkDetails.Movie) =
            ScoredWork(id, WorkType.MOVIE, "T$id", null, id, details.genres, score, "c1", "Club", "club", "2025-01-01", details = details)
        // Middle third of five candidates is index 1..3; the sequel sits at index 1, off-centre.
        val pool = listOf(
            scored("a", 2.0, movie()),
            scored("sequel", 4.0, movie(collection = collection)),
            scored("c", 5.0, movie()),
            scored("d", 6.0, movie()),
            scored("e", 8.0, movie()),
        )
        val target = ScoreAssist.Target("t", WorkType.MOVIE, "t", emptyList(), details = movie(collection = collection))
        assertEquals("sequel", ScoreAssist.start(target, pool).pivot?.workId)
        // Without metadata the positional term picks the work nearest the midpoint.
        val bare = ScoreAssist.Target("t", WorkType.MOVIE, "t", emptyList())
        assertEquals("c", ScoreAssist.start(bare, pool).pivot?.workId)
    }
}
