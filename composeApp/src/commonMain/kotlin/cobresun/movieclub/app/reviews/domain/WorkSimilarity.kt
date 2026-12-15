package cobresun.movieclub.app.reviews.domain

import cobresun.movieclub.app.core.domain.WorkDetails
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/** How alike two works feel, in [0, 1]. */
typealias WorkScorer = (target: WorkDetails?, candidate: WorkDetails?) -> Double

/**
 * Score Assist's similarity (web `makeWorkSimilarity`, `lib/similarity.ts` and the
 * per-type `similarity.ts`): a weighted average of per-field overlaps, so the user
 * compares the work with something familiar. Set overlaps are IDF-weighted Jaccard
 * against the candidate pool, so a rare shared genre counts for more than "Drama";
 * era and length decay smoothly with distance.
 */
object WorkSimilarity {
    /** Years of separation at which the release/publish-era signal halves. */
    private const val ERA_HALF_LIFE_YEARS = 15.0

    /** Page-count difference at which the book-length signal halves. */
    private const val PAGE_HALF_LIFE = 300.0

    // A shared TMDB collection (sequels and prequels) dominates (web #669), a shared
    // director close behind, cast/studio/genre are secondary, era/language gentle nudges.
    private const val MOVIE_COLLECTION = 6.0
    private const val MOVIE_DIRECTOR = 5.0
    private const val MOVIE_CAST = 2.0
    private const val MOVIE_COMPANY = 1.5
    private const val MOVIE_GENRE = 2.0
    private const val MOVIE_ERA = 1.0
    private const val MOVIE_LANGUAGE = 0.5
    private const val MOVIE_TOTAL =
        MOVIE_COLLECTION + MOVIE_DIRECTOR + MOVIE_CAST + MOVIE_COMPANY + MOVIE_GENRE + MOVIE_ERA + MOVIE_LANGUAGE

    // A shared author dominates, subject is secondary, era/length are gentle nudges.
    private const val BOOK_AUTHOR = 5.0
    private const val BOOK_SUBJECT = 2.5
    private const val BOOK_ERA = 1.0
    private const val BOOK_LENGTH = 0.5
    private const val BOOK_TOTAL = BOOK_AUTHOR + BOOK_SUBJECT + BOOK_ERA + BOOK_LENGTH

    // The show the member is watching is the yardstick, so a shared series outweighs all.
    private const val TV_SERIES = 6.0
    private const val TV_CREATOR = 3.0
    private const val TV_CAST = 2.0
    private const val TV_GENRE = 2.0
    private const val TV_NETWORK = 1.0
    private const val TV_ERA = 1.0
    private const val TV_TOTAL = TV_SERIES + TV_CREATOR + TV_CAST + TV_GENRE + TV_NETWORK + TV_ERA

    /**
     * A scorer calibrated to [corpus] (the candidate pool's metadata, missing entries
     * included so they still count towards its size). Works of different kinds, or
     * without metadata, share nothing.
     */
    fun scorer(corpus: List<WorkDetails?>): WorkScorer {
        val movies = corpus.map { it as? WorkDetails.Movie }
        val books = corpus.map { it as? WorkDetails.Book }
        val shows = corpus.map { it as? WorkDetails.Tv }
        val directorIdf = idf(movies) { it?.directors.orEmpty() }
        val castIdf = idf(movies) { it?.majorCastNames.orEmpty() }
        val companyIdf = idf(movies) { it?.productionCompanies.orEmpty() }
        val genreIdf = idf(movies) { it?.genres.orEmpty() }
        val authorIdf = idf(books) { it?.authors.orEmpty() }
        val subjectIdf = idf(books) { it?.subjects.orEmpty() }
        val creatorIdf = idf(shows) { it?.creators.orEmpty() }
        val tvCastIdf = idf(shows) { it?.castNames.orEmpty() }
        val tvGenreIdf = idf(shows) { it?.genres.orEmpty() }
        val networkIdf = idf(shows) { it?.networks.orEmpty() }

        return { a, b ->
            when {
                a is WorkDetails.Movie && b is WorkDetails.Movie -> {
                    val sameCollection = a.collectionId != null && a.collectionId == b.collectionId
                    val sameLanguage = a.originalLanguage != null && a.originalLanguage == b.originalLanguage
                    (
                        MOVIE_COLLECTION * sameCollection.toUnit() +
                            MOVIE_DIRECTOR * weightedJaccard(a.directors, b.directors, directorIdf) +
                            MOVIE_CAST * weightedJaccard(a.majorCastNames, b.majorCastNames, castIdf) +
                            MOVIE_COMPANY * weightedJaccard(a.productionCompanies, b.productionCompanies, companyIdf) +
                            MOVIE_GENRE * weightedJaccard(a.genres, b.genres, genreIdf) +
                            MOVIE_ERA * proximityDecay(a.releaseYear, b.releaseYear, ERA_HALF_LIFE_YEARS) +
                            MOVIE_LANGUAGE * sameLanguage.toUnit()
                        ) / MOVIE_TOTAL
                }

                a is WorkDetails.Book && b is WorkDetails.Book -> (
                    BOOK_AUTHOR * weightedJaccard(a.authors, b.authors, authorIdf) +
                        BOOK_SUBJECT * weightedJaccard(a.subjects, b.subjects, subjectIdf) +
                        BOOK_ERA * proximityDecay(a.firstPublishYear, b.firstPublishYear, ERA_HALF_LIFE_YEARS) +
                        BOOK_LENGTH * proximityDecay(a.pageCount, b.pageCount, PAGE_HALF_LIFE)
                    ) / BOOK_TOTAL

                a is WorkDetails.Tv && b is WorkDetails.Tv -> (
                    TV_SERIES * (a.showId == b.showId).toUnit() +
                        TV_CREATOR * weightedJaccard(a.creators, b.creators, creatorIdf) +
                        TV_CAST * weightedJaccard(a.castNames, b.castNames, tvCastIdf) +
                        TV_GENRE * weightedJaccard(a.genres, b.genres, tvGenreIdf) +
                        TV_NETWORK * weightedJaccard(a.networks, b.networks, networkIdf) +
                        TV_ERA * proximityDecay(a.airYear, b.airYear, ERA_HALF_LIFE_YEARS)
                    ) / TV_TOTAL

                else -> 0.0
            }
        }
    }

    /**
     * Inverse document frequency of one tag field over [corpus], smoothed so an empty
     * corpus (or a tag no work has) weighs 1, a plain Jaccard, while rarer tags weigh more.
     */
    internal fun <T> idf(corpus: List<T>, extract: (T) -> List<String>): (String) -> Double {
        val frequency = HashMap<String, Int>()
        for (item in corpus) {
            for (tag in extract(item).mapTo(HashSet()) { it.lowercase() }) {
                frequency[tag] = (frequency[tag] ?: 0) + 1
            }
        }
        val total = corpus.size
        return { tag -> ln((total + 1.0) / ((frequency[tag.lowercase()] ?: 0) + 1.0)) + 1 }
    }

    /**
     * IDF-weighted Jaccard overlap in [0, 1]. Zero when either side is empty: two works
     * that both list no genres share no signal.
     */
    internal fun weightedJaccard(a: List<String>, b: List<String>, idf: (String) -> Double): Double {
        val setA = a.mapTo(HashSet()) { it.lowercase() }
        val setB = b.mapTo(HashSet()) { it.lowercase() }
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        var intersection = 0.0
        var union = 0.0
        for (tag in setA + setB) {
            val weight = idf(tag)
            union += weight
            if (tag in setA && tag in setB) intersection += weight
        }
        return if (union == 0.0) 0.0 else intersection / union
    }

    /** Exponential closeness in [0, 1]: 1 when equal, 0.5 at one half-life apart. */
    internal fun proximityDecay(a: Int?, b: Int?, halfLife: Double): Double {
        if (a == null || b == null) return 0.0
        return exp(-abs(a - b) * ln(2.0) / halfLife)
    }

    private val WorkDetails.Movie.releaseYear: Int? get() = releaseDate?.take(4)?.toIntOrNull()

    private fun Boolean.toUnit() = if (this) 1.0 else 0.0
}
