package cobresun.movieclub.app.dailygame.domain

/** Sample guesses the landing page shows to explain the game (web `DailyGamePreview`). */
data class DailyGamePreview(
    /** How many works the sample puzzle ranks, which sets each guess's temperature. */
    val poolSize: Int,
    /** The sample answer's year, which the guesses' year chips point to. */
    val answerYear: Int,
    /** Closest first. */
    val guesses: List<DailyGameWork>,
)

private fun clue(text: String, shared: Boolean = true, era: Boolean = false) = DailyGameClue(text, shared, era)

val DailyGameMode.preview: DailyGamePreview
    get() = when (this) {
        DailyGameMode.MOVIE -> DailyGamePreview(
            poolSize = 3000,
            answerYear = 2017,
            guesses = listOf(
                DailyGameWork(
                    "329865", "Arrival", 2016, rank = 2,
                    clues = listOf(
                        clue("Same director: Denis Villeneuve"), clue("Drama"), clue("Science Fiction"),
                        clue("Also from the 2010s", era = true), clue("Not Mystery", shared = false),
                    ),
                ),
                DailyGameWork(
                    "273481", "Sicario", 2015, rank = 8,
                    clues = listOf(
                        clue("Same director: Denis Villeneuve"), clue("Also from the 2010s", era = true),
                        clue("Not Action, Crime, Thriller", shared = false),
                    ),
                ),
                DailyGameWork(
                    "152601", "Her", 2013, rank = 76,
                    clues = listOf(
                        clue("Science Fiction"), clue("Drama"), clue("Also from the 2010s", era = true),
                        clue("Not Romance", shared = false),
                    ),
                ),
                DailyGameWork(
                    "578", "Jaws", 1975, rank = 2808,
                    clues = listOf(clue("Not Horror, Thriller, Adventure", shared = false)),
                ),
            ),
        )
        DailyGameMode.TV -> DailyGamePreview(
            poolSize = 2000,
            answerYear = 2015,
            guesses = listOf(
                DailyGameWork(
                    "1396", "Breaking Bad", 2008, rank = 2,
                    clues = listOf(
                        clue("Same creator: Vince Gilligan"), clue("Also stars Bob Odenkirk"), clue("Also on AMC"),
                        clue("Crime"), clue("Drama"),
                    ),
                ),
                DailyGameWork(
                    "60622", "Fargo", 2014, rank = 41,
                    clues = listOf(clue("Crime"), clue("Drama"), clue("Also premiered in the 2010s", era = true)),
                ),
                DailyGameWork("1398", "The Sopranos", 1999, rank = 187, clues = listOf(clue("Crime"), clue("Drama"))),
                DailyGameWork("1668", "Friends", 1994, rank = 1874, clues = listOf(clue("Not Comedy", shared = false))),
            ),
        )
    }
