package cobresun.movieclub.app.dailygame

import cobresun.movieclub.app.dailygame.domain.DailyGameBoard
import cobresun.movieclub.app.dailygame.domain.DailyGameClue
import cobresun.movieclub.app.dailygame.domain.DailyGameDayRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameFinish
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGamePuzzle
import cobresun.movieclub.app.dailygame.domain.DailyGameRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameWork
import cobresun.movieclub.app.dailygame.domain.GuessClue
import cobresun.movieclub.app.dailygame.domain.Temperature
import cobresun.movieclub.app.dailygame.domain.TrailMark
import cobresun.movieclub.app.dailygame.domain.YearDirection
import cobresun.movieclub.app.dailygame.domain.calendarMonths
import cobresun.movieclub.app.dailygame.domain.formatPuzzleDate
import cobresun.movieclub.app.dailygame.domain.guessClues
import cobresun.movieclub.app.dailygame.domain.hintRank
import cobresun.movieclub.app.dailygame.domain.searchPool
import cobresun.movieclub.app.dailygame.domain.shareText
import cobresun.movieclub.app.dailygame.domain.sharedGameUrl
import cobresun.movieclub.app.dailygame.domain.temperature
import cobresun.movieclub.app.dailygame.domain.untilMidnight
import cobresun.movieclub.app.dailygame.domain.yearClue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyGameRulesTest {
    private fun work(id: String, rank: Int, title: String = "Work $id", year: Int? = null, clues: List<DailyGameClue> = emptyList()) =
        DailyGameWork(id = id, title = title, year = year, rank = rank, clues = clues)

    private val day = LocalDate(2026, 12, 15)

    @Test
    fun hintStartsGentleThenHalvesTowardTheAnswer() {
        assertEquals(12, hintRank(emptySet(), 100))
        assertNull(hintRank(emptySet(), 2))
        assertEquals(20, hintRank(setOf(40, 90), 100))
        assertEquals(2, hintRank(setOf(3), 100))
        assertNull(hintRank(setOf(2), 100))
    }

    @Test
    fun temperatureScalesWithThePool() {
        assertEquals(Temperature.HOT, temperature(4, 100))
        assertEquals(Temperature.WARM, temperature(5, 100))
        assertEquals(Temperature.WARM, temperature(18, 100))
        assertEquals(Temperature.COLD, temperature(19, 100))
        // A tiny pool still has a hot and a warm rank.
        assertEquals(Temperature.HOT, temperature(2, 5))
        assertEquals(Temperature.WARM, temperature(3, 5))
    }

    @Test
    fun yearClueFoldsTheEraIntoDirection() {
        assertEquals(GuessClue("Same year", true, YearDirection.SAME), yearClue(2017, 2017, true))
        assertEquals(GuessClue("Later in the 2010s", true, YearDirection.LATER), yearClue(2012, 2017, true))
        assertEquals(GuessClue("An earlier decade", false, YearDirection.EARLIER), yearClue(2001, 1995, false))
        assertEquals(GuessClue("A later decade", false, YearDirection.LATER), yearClue(1999, 2001, false))
    }

    @Test
    fun guessCluesPutTheYearChipFirstInPlaceOfTheEra() {
        val guess = work(
            "1", 5, year = 2015,
            clues = listOf(
                DailyGameClue("Drama", true),
                DailyGameClue("Also from the 2010s", true, era = true),
                DailyGameClue("Not Horror", false),
            ),
        )
        assertEquals(
            listOf(
                GuessClue("Later in the 2010s", true, YearDirection.LATER),
                GuessClue("Drama", true),
                GuessClue("Not Horror", false),
            ),
            guessClues(guess, 2017),
        )
        // The answer keeps its own (empty) clues.
        assertEquals(emptyList(), guessClues(work("a", 1, year = 2017), 2017))
    }

    @Test
    fun shareTextIsTheTrailInOrderTenToARow() {
        val trail = List(11) { TrailMark(rank = 90, hint = false) } + TrailMark(50, hint = true) + TrailMark(1, hint = false)
        assertEquals(
            "Reelated #44: I got it in 12 guesses and 1 hint. 🔥 3\n" +
                "🟥🟥🟥🟥🟥🟥🟥🟥🟥🟥\n" +
                "🟥💡🟩\n" +
                "https://movie-club.app/reelated?utm_source=share&utm_campaign=reelated",
            shareText("Reelated", 44, trail, 100, solved = true, streak = 3, url = sharedGameUrl(DailyGameMode.MOVIE)),
        )
        assertEquals(
            "Reelated TV #2: I gave up after 1 guess.\n🟨\nurl",
            shareText("Reelated TV", 2, listOf(TrailMark(10, false)), 100, solved = false, streak = 5, url = "url"),
        )
        // A one-day streak isn't worth bragging about.
        assertFalse(shareText("R", 1, listOf(TrailMark(1, false)), 100, true, 1, "u").contains("🔥"))
    }

    @Test
    fun sharedUrlOfAPastDayNamesTheDay() {
        assertEquals(
            "https://movie-club.app/reelated/tv/2026-12-01?utm_source=share&utm_campaign=reelated-tv",
            sharedGameUrl(DailyGameMode.TV, LocalDate(2026, 12, 1)),
        )
    }

    @Test
    fun searchRanksPrefixesFirstAndIgnoresArticlesAndAccents() {
        val pool = listOf(
            work("1", 1, "The Matrix"),
            work("2", 2, "Amélie"),
            work("3", 3, "Enter the Matrix Story"),
            work("4", 4, "Animatrix"),
            work("5", 5, "Matrix Reloaded"),
        )
        assertEquals(listOf("5", "1", "3", "4"), searchPool("matrix", pool).map { it.id })
        assertEquals(listOf("2"), searchPool("amelie", pool).map { it.id })
        assertEquals(emptyList(), searchPool("  ", pool))
    }

    @Test
    fun streakRunsBackFromTodayThroughDaysSolvedOnTheDay() {
        val solved = DailyGameDayRecord(listOf(DailyGameEntry("a", false), DailyGameEntry("b", false)), solved = true)
        val days = mapOf(
            LocalDate(2026, 12, 14) to solved,
            LocalDate(2026, 12, 13) to solved,
            // Solved from the archive: counts as played and won, not for a streak.
            LocalDate(2026, 12, 12) to solved.copy(fromArchive = true),
            LocalDate(2026, 12, 11) to solved,
            LocalDate(2026, 12, 10) to solved,
            LocalDate(2026, 12, 9) to solved,
            LocalDate(2026, 12, 8) to DailyGameDayRecord(gaveUp = true),
        )
        val stats = DailyGameRecord(days, emptyList()).stats(day)
        assertEquals(7, stats.played)
        assertEquals(6, stats.won)
        // Today isn't finished yet, so the run through yesterday stands.
        assertEquals(2, stats.streak)
        assertEquals(3, stats.best)
        assertEquals(2.0, stats.averageGuesses)
        assertFalse(stats.finishedToday)
    }

    @Test
    fun historyFromOtherDevicesExtendsTheStreak() {
        val history = listOf(DailyGameFinish(day, true), DailyGameFinish(LocalDate(2026, 12, 14), true))
        val days = mapOf(LocalDate(2026, 12, 13) to DailyGameDayRecord(listOf(DailyGameEntry("a", false)), solved = true))
        val record = DailyGameRecord(days, history)
        val stats = record.stats(day)
        assertEquals(3, stats.streak)
        assertTrue(stats.finishedToday)
        assertTrue(record.finishedOn(LocalDate(2026, 12, 14)))
        // Only this device's solves carry their guesses.
        assertEquals(1.0, stats.averageGuesses)
    }

    @Test
    fun boardPlaysGuessesHintsAndGivingUp() {
        val works = (1..100).map { work("w$it", it, year = 2000) }
        val puzzle = DailyGamePuzzle(DailyGameMode.MOVIE, day, 44, works)
        var board = DailyGameBoard(puzzle, DailyGameDayRecord(), day)
        assertFalse(board.fromArchive)
        assertEquals("w12", board.nextHint?.id)

        board = DailyGameBoard(puzzle, assertNotNull(board.guess("w80")), day)
        assertNull(board.guess("w80"), "a repeat guess isn't added")
        board = DailyGameBoard(puzzle, assertNotNull(board.takeHint()), day)
        assertEquals(listOf("w80", "w40"), board.guesses.map { it.work.id })
        assertEquals(1, board.guessCount)
        assertEquals(1, board.hintCount)
        assertEquals(listOf("w40", "w80"), board.guessesByRank.map { it.work.id })

        val solved = DailyGameBoard(puzzle, assertNotNull(board.guess("w1")), day)
        assertTrue(solved.solved)
        assertTrue(solved.finished)

        val gaveUp = DailyGameBoard(puzzle, board.giveUp(), day)
        assertTrue(gaveUp.gaveUp)
        assertFalse(gaveUp.solved)
    }

    @Test
    fun aPastDayIsPlayedFromTheArchive() {
        val puzzle = DailyGamePuzzle(DailyGameMode.MOVIE, LocalDate(2026, 12, 1), 30, (1..10).map { work("w$it", it) })
        val board = DailyGameBoard(puzzle, DailyGameDayRecord(), day)
        assertTrue(board.fromArchive)
        assertTrue(assertNotNull(board.guess("w3")).fromArchive)
        // No streak is shared for an archive play.
        val finished = DailyGameBoard(puzzle, DailyGameDayRecord(listOf(DailyGameEntry("w1", false)), solved = true), day)
        assertTrue(finished.share(streak = 9).startsWith("Reelated #30: I got it in 1 guess.\n"))
    }

    @Test
    fun offersAHintAfterThreeColdGuesses() {
        val works = (1..100).map { work("w$it", it) }
        val puzzle = DailyGamePuzzle(DailyGameMode.MOVIE, day, 1, works)
        val cold = DailyGameDayRecord(listOf("w90", "w80", "w70").map { DailyGameEntry(it, false) })
        assertTrue(DailyGameBoard(puzzle, cold, day).offerHint)
        val warm = cold.copy(entries = cold.entries + DailyGameEntry("w10", false))
        assertFalse(DailyGameBoard(puzzle, warm, day).offerHint)
    }

    @Test
    fun calendarLaysMonthsOutNewestFirstUnderTheirWeekdays() {
        val entries = listOf(LocalDate(2026, 12, 2), LocalDate(2026, 11, 30), LocalDate(2026, 11, 1))
        val months = calendarMonths(entries) { it }
        assertEquals(listOf(Month.DECEMBER, Month.NOVEMBER), months.map { it.month })
        // December 1, 2026 is a Tuesday; November 1 a Sunday.
        assertEquals(2, months[0].leadingBlanks)
        assertEquals(0, months[1].leadingBlanks)
        assertEquals(31, months[0].days.size)
        assertEquals(30, months[1].days.size)
        assertEquals(LocalDate(2026, 12, 2), months[0].days[1].entry)
        assertNull(months[0].days[0].entry)
        assertEquals("December 2026", months[0].label)
    }

    @Test
    fun formatsDatesAndCountdowns() {
        assertEquals("October 22, 2026", formatPuzzleDate(LocalDate(2026, 10, 22)))
        assertEquals("1:00:00", untilMidnight(LocalDateTime(2026, 12, 15, 23, 0, 0), TimeZone.UTC))
        assertEquals("23:59:59", untilMidnight(LocalDateTime(2026, 12, 15, 0, 0, 1), TimeZone.UTC))
    }
}
