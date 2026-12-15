package cobresun.movieclub.app.dailygame.domain

import kotlinx.datetime.LocalDate

/** The daily guessing game, whichever mode it is played in (web `DAILY_GAME_NAME`). */
const val DAILY_GAME_NAME = "Reelated"

/**
 * One mode of the daily game: the same game played with one club type's media,
 * with its own puzzle each day (web `DailyGameConfig`). The first is the default.
 */
enum class DailyGameMode(
    /** The club type the server keys the game by: `/api/daily-game/<clubType>/...`. */
    val clubType: String,
    /** The mode's full name, shown as its title and in shared results ("Reelated TV"). */
    val gameName: String,
    /** The mode on its own, as the switch between modes labels it ("TV"). */
    val label: String,
    /** One work the game is played with ("movie", "show"). */
    val noun: String,
    /** Where the web plays it, e.g. `/reelated`. */
    val path: String,
    /** One line inviting someone to play, for the landing page. */
    val tagline: String,
    /** What makes two works alike, for "How to play". */
    val similarityRule: String,
    /** The card that asks a signed-out player who finished the puzzle to start a club. */
    val clubPitchHeading: String,
    val clubPitchBody: String,
) {
    MOVIE(
        clubType = "movie",
        gameName = DAILY_GAME_NAME,
        label = "Movies",
        noun = "movie",
        path = "/reelated",
        tagline = "One mystery movie a day. Every guess tells you how related it is. No account needed.",
        similarityRule = "A guess ranks by its clues: a shared series (sequels and prequels) counts most, then a shared " +
            "director, then shared stars, then a shared studio (the big ones don't count), genre, language or decade, " +
            "the rarer the more. Between guesses that share as much, each genre the guess has that the answer doesn't " +
            "counts against it. When two guesses still tie, the one released nearer the answer ranks higher.",
        clubPitchHeading = "Your friends have opinions about movies too",
        clubPitchBody = "Reelated is made by Movie Club, where friends score the movies they watch together and see " +
            "whose taste lines up. Start a club and invite them with one link.",
    ),
    TV(
        clubType = "tv",
        gameName = "$DAILY_GAME_NAME TV",
        label = "TV",
        noun = "show",
        path = "/reelated/tv",
        tagline = "One mystery show a day. Every guess tells you how related it is. No account needed.",
        similarityRule = "A guess ranks by its clues: a shared creator counts most, then shared stars from the main " +
            "cast, then a shared network, genre, language or the decade it premiered in, the rarer the more. Between " +
            "guesses that share as much, each genre the guess has that the answer doesn't counts against it. When two " +
            "guesses still tie, the one that premiered nearer the answer ranks higher.",
        clubPitchHeading = "Your friends have opinions about shows too",
        clubPitchBody = "Reelated is made by Movie Club, where friends score the shows they watch together and see " +
            "whose taste lines up. Start a club and invite them with one link.",
    );

    companion object {
        /** The mode for a club type (`movie`, `tv`); anything else is the default game, as web's `/play/<type>`. */
        fun fromClubType(value: String?): DailyGameMode = entries.firstOrNull { it.clubType == value } ?: MOVIE
    }
}

/** One thing a guess has in common with the answer, or one way it differs from it. */
data class DailyGameClue(
    val text: String,
    /** True for something the guess shares with the answer, false where it differs. */
    val shared: Boolean,
    /** Marks the clue about when the work came out, which the board folds into its year chip. */
    val era: Boolean = false,
)

/** One work in a day's pool, ranked against that day's answer. */
data class DailyGameWork(
    /** The work's external id (a TMDB id). */
    val id: String,
    val title: String,
    val year: Int? = null,
    /** A small poster, sized for a thumbnail. */
    val imageUrl: String? = null,
    /** 1 for the answer, up to the pool size for the least alike work. */
    val rank: Int,
    /** What this work shares with the answer and where it differs, strongest first. */
    val clues: List<DailyGameClue> = emptyList(),
)

/** A day's puzzle, every guessable work already ranked. */
data class DailyGamePuzzle(
    val mode: DailyGameMode,
    val date: LocalDate,
    /** Counts the days this game has been played, starting at 1. */
    val puzzle: Int,
    val works: List<DailyGameWork>,
    /** The answer's poster, revealed once the game is over. */
    val answerImageUrl: String? = null,
)

/** One day's puzzle as the archive lists it, never with its answer. */
data class DailyGameArchiveEntry(val date: LocalDate, val puzzle: Int)

/** A day a signed-in player finished that day's puzzle, on any device. */
data class DailyGameFinish(val date: LocalDate, val solved: Boolean)

/** One entry the player made: a guess of their own, or a work a hint revealed. */
data class DailyGameEntry(val id: String, val hint: Boolean)

/** How far the player got with one day's puzzle on this device. */
data class DailyGameDayRecord(
    val entries: List<DailyGameEntry> = emptyList(),
    val solved: Boolean = false,
    val gaveUp: Boolean = false,
    /** Played after its day was over, so it counts for nothing in a streak. */
    val fromArchive: Boolean = false,
)

enum class DayProgress { SOLVED, GAVE_UP, STARTED }

/** How far the player got with a day's puzzle on this device; null when it was never started. */
fun DailyGameDayRecord.progress(): DayProgress? = when {
    solved -> DayProgress.SOLVED
    gaveUp -> DayProgress.GAVE_UP
    entries.isNotEmpty() -> DayProgress.STARTED
    else -> null
}
