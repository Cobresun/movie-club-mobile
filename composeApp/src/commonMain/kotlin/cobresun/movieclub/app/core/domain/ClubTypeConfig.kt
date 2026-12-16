package cobresun.movieclub.app.core.domain

/**
 * Everything that varies by a club's media type, one entry per type (web
 * `src/common/clubType/`, a folder per type since #586). Copy and capabilities
 * read from here rather than branching on the type where they're used; icons
 * live in presentation (`ClubType.icon()`).
 */
data class ClubTypeConfig(
    /** "Movie club". */
    val label: String,
    /** What a club of this type reviews, the club-type picker's option ("TV shows"). */
    val pluralLabel: String,
    /** One unit the club scores ("movie", "book", "episode"). */
    val noun: String,
    /** One work the club adds to its lists or searches for ("show" for TV, else [noun]). */
    val addNoun: String,
    /** Past tense for having finished one ("watched", "read"). */
    val finishedVerb: String,
    /** The add sheet's empty hint. */
    val searchHint: String,
    /** Fields the reviews search covers, for its no-results message. */
    val searchableFieldsHint: String,
    /** Body the invite hands the share sheet beside the link. */
    val inviteShareText: String,
    val supportsAwards: Boolean,
    /** The add sheet offers recommendations from the club's scores (TMDB movies only). */
    val supportsRecommendations: Boolean,
    val stats: StatsCopy,
) {
    /** What [count] works are called: "movie" for one, else "movies". */
    fun nounFor(count: Int): String = if (count == 1) noun else stats.pluralNoun.lowercase()

    /** Under a total of [count]: "movie watched" for one, else [StatsCopy.countLabel] ("movies watched"). */
    fun countLabelFor(count: Int): String = if (count == 1) "$noun $finishedVerb" else stats.countLabel

    /** Statistics copy (web `StatsConfig`). */
    data class StatsCopy(
        /** "Movies", "Books", "Episodes". */
        val pluralNoun: String,
        /** Under the total count: "movies watched". */
        val countLabel: String,
        /** Title when sharing the statistics page. */
        val shareTitle: String,
    )
}

val ClubType.config: ClubTypeConfig
    get() = when (this) {
        ClubType.MOVIE -> MOVIE_CONFIG
        ClubType.BOOK -> BOOK_CONFIG
        ClubType.TV -> TV_CONFIG
    }

private val MOVIE_CONFIG = ClubTypeConfig(
    label = "Movie club",
    pluralLabel = "Movies",
    noun = "movie",
    addNoun = "movie",
    finishedVerb = "watched",
    searchHint = "Search for a movie to add.",
    searchableFieldsHint = "title, genre, company, director, actor, or release year",
    inviteShareText = "Join my club and score the movies we watch together.",
    supportsAwards = true,
    supportsRecommendations = true,
    stats = ClubTypeConfig.StatsCopy("Movies", "movies watched", "Movie Club Statistics"),
)

private val BOOK_CONFIG = ClubTypeConfig(
    label = "Book club",
    pluralLabel = "Books",
    noun = "book",
    addNoun = "book",
    finishedVerb = "read",
    searchHint = "Search for a book to add.",
    searchableFieldsHint = "title, author, subject, or published year",
    inviteShareText = "Join my club and score the books we read together.",
    supportsAwards = false,
    supportsRecommendations = false,
    stats = ClubTypeConfig.StatsCopy("Books", "books read", "Book Club Statistics"),
)

// The unit a TV club scores is the episode; a club adds a show and works down into it.
private val TV_CONFIG = ClubTypeConfig(
    label = "TV club",
    pluralLabel = "TV shows",
    noun = "episode",
    addNoun = "show",
    finishedVerb = "watched",
    searchHint = "Search for a show to add.",
    searchableFieldsHint = "title, genre, creator, network, actor, or air year",
    inviteShareText = "Join my club and score the shows we watch together.",
    supportsAwards = false,
    supportsRecommendations = false,
    stats = ClubTypeConfig.StatsCopy("Episodes", "episodes watched", "TV Club Statistics"),
)
