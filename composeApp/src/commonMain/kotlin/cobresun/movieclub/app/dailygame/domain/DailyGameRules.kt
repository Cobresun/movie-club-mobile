package cobresun.movieclub.app.dailygame.domain

import cobresun.movieclub.app.core.domain.Constants.BASE_URL
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.math.ceil
import kotlin.math.max

/*
 * The client half of the daily game, ported from web `features/daily-game/game.ts`,
 * `useDailyGame.ts`, `archive.ts` and `useClock.ts`. The server ranks every work;
 * these read the ranks: temperatures, hints, the year chip, sharing, streaks.
 */

// Cutoffs scale with the pool, so "hot" means the same share of the field
// whether the pool holds fifty works or five thousand.
private const val HOT_SHARE = 0.04
private const val WARM_SHARE = 0.18
private const val FIRST_HINT_SHARE = 0.12

fun LocalDate.previousDay(): LocalDate = minus(DatePeriod(days = 1))
fun LocalDate.nextDay(): LocalDate = plus(DatePeriod(days = 1))

private val MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

private fun Month.displayName(): String = MONTH_NAMES[number - 1]

/** A puzzle's date as the player reads it: "October 22, 2026". */
fun formatPuzzleDate(date: LocalDate): String = "${date.month.displayName()} ${date.day}, ${date.year}"

/**
 * The rank a hint reveals: halfway from the player's best guess to the answer,
 * or a gentle starting point before they have guessed at all. Nothing below the
 * best guess is on the board yet, so halving never lands on a repeat; it stops
 * once only the answer is left to give.
 */
fun hintRank(guessedRanks: Set<Int>, poolSize: Int): Int? {
    if (guessedRanks.isEmpty()) {
        return if (poolSize < 3) null else max(2, ceil(poolSize * FIRST_HINT_SHARE).toInt())
    }
    val best = guessedRanks.min()
    return if (best <= 2) null else max(2, best / 2)
}

enum class Temperature { HOT, WARM, COLD }

fun temperature(rank: Int, poolSize: Int): Temperature {
    val hot = max(2, ceil(poolSize * HOT_SHARE).toInt())
    if (rank <= hot) return Temperature.HOT
    if (rank <= max(hot + 1, ceil(poolSize * WARM_SHARE).toInt())) return Temperature.WARM
    return Temperature.COLD
}

enum class YearDirection { LATER, EARLIER, SAME }

/** A clue chip as the board shows it; the year chip also points to the answer's year. */
data class GuessClue(
    val text: String,
    val shared: Boolean,
    val direction: YearDirection? = null,
)

private fun decadeOf(year: Int) = year.floorDiv(10) * 10

/**
 * Which way the answer's year lies from the guess's, with the era clue folded
 * in so the year reads as one chip. [sharesEra] is whether the guess was given
 * the era clue, the part that counts towards its rank.
 */
fun yearClue(guessYear: Int, answerYear: Int, sharesEra: Boolean): GuessClue {
    if (guessYear == answerYear) return GuessClue("Same year", sharesEra, YearDirection.SAME)
    val later = answerYear > guessYear
    val decade = decadeOf(answerYear)
    val text = if (decadeOf(guessYear) == decade) {
        "${if (later) "Later" else "Earlier"} in the ${decade}s"
    } else {
        "${if (later) "A later" else "An earlier"} decade"
    }
    return GuessClue(text, sharesEra, if (later) YearDirection.LATER else YearDirection.EARLIER)
}

/** A guess's clues with the year chip first, in place of the era clue. */
fun guessClues(work: DailyGameWork, answerYear: Int?): List<GuessClue> {
    val plain = work.clues.map { GuessClue(it.text, it.shared) }
    if (work.rank == 1 || work.year == null || answerYear == null) return plain
    val others = work.clues.filter { !it.era }
    return listOf(yearClue(work.year, answerYear, others.size < work.clues.size)) +
        others.map { GuessClue(it.text, it.shared) }
}

/** A guess as the board shows it. */
data class RankedGuess(
    val work: DailyGameWork,
    val temperature: Temperature,
    /** 1 for the answer, falling to 0 for the least alike work in the pool. */
    val closeness: Float,
    val hint: Boolean,
    val clues: List<GuessClue>,
)

fun rankGuess(work: DailyGameWork, poolSize: Int, hint: Boolean, answerYear: Int?): RankedGuess = RankedGuess(
    work = work,
    temperature = temperature(work.rank, poolSize),
    closeness = if (poolSize < 2) 1f else 1f - (work.rank - 1).toFloat() / (poolSize - 1),
    hint = hint,
    clues = guessClues(work, answerYear),
)

private const val HINT_MARK = "💡"
private const val TRAIL_ROW = 10

/** A streak is only worth bragging about once it spans more than today. */
private const val SHARED_STREAK_FROM = 2

private fun Temperature.square() = when (this) {
    Temperature.HOT -> "🟩"
    Temperature.WARM -> "🟨"
    Temperature.COLD -> "🟥"
}

/** One entry of a shared trail: a rank, and whether a hint revealed it. */
data class TrailMark(val rank: Int, val hint: Boolean)

/**
 * The player's game, spoiler-free: a square per entry in the order they were
 * made, hints marked apart, ten to a row so a long game still reads as a grid.
 * [streak] is counted only for a puzzle solved on its day.
 */
fun shareText(
    name: String,
    puzzle: Int,
    trail: List<TrailMark>,
    poolSize: Int,
    solved: Boolean,
    streak: Int,
    url: String,
): String {
    val guesses = trail.count { !it.hint }
    val hints = trail.size - guesses
    val guessWord = if (guesses == 1) "guess" else "guesses"
    val hintNote = if (hints == 0) "" else " and $hints ${if (hints == 1) "hint" else "hints"}"
    val outcome = if (solved) "I got it in $guesses $guessWord$hintNote" else "I gave up after $guesses $guessWord$hintNote"
    val streakNote = if (solved && streak >= SHARED_STREAK_FROM) " 🔥 $streak" else ""
    val marks = trail.map { if (it.hint) HINT_MARK else temperature(it.rank, poolSize).square() }
    val rows = marks.chunked(TRAIL_ROW).map { it.joinToString("") }
    return (listOf("$name #$puzzle: $outcome.$streakNote") + rows + url).joinToString("\n")
}

/** `/reelated/tv` → `reelated-tv`: the tag that names a game mode in signup tracking. */
fun gameTag(path: String): String = path.trimStart('/').replace("/", "-")

/**
 * The address of a puzzle as a player shares it, tagged as a share so a friend who
 * plays from it and later signs up is credited to the game's shares (web `sharedGameUrl`).
 * [date] is set for a puzzle played from the archive.
 */
fun sharedGameUrl(mode: DailyGameMode, date: LocalDate? = null): String {
    val path = if (date != null) "${mode.path}/$date" else mode.path
    return "$BASE_URL$path?utm_source=share&utm_campaign=${gameTag(mode.path)}"
}

// Folds the accented Latin letters titles use onto plain ones (web `normalize("NFD")`
// then dropping diacritics); Kotlin common has no Unicode normalizer.
private val FOLDS: Map<Char, Char> = buildMap {
    fun fold(plain: Char, accented: String) = accented.forEach { put(it, plain) }
    fold('a', "àáâãäåāăąǎ")
    fold('c', "çćĉċč")
    fold('d', "ďđ")
    fold('e', "èéêëēĕėęě")
    fold('g', "ĝğġģ")
    fold('h', "ĥħ")
    fold('i', "ìíîïĩīĭįıǐ")
    fold('j', "ĵ")
    fold('k', "ķ")
    fold('l', "ĺļľŀł")
    fold('n', "ñńņňŉ")
    fold('o', "òóôõöøōŏőǒ")
    fold('r', "ŕŗř")
    fold('s', "śŝşšș")
    fold('t', "ţťŧț")
    fold('u', "ùúûüũūŭůűųǔ")
    fold('w', "ŵ")
    fold('y', "ýÿŷ")
    fold('z', "źżž")
}

/** Lowercase, accents dropped, anything but letters and digits as single spaces. */
internal fun normalizeTitle(value: String): String {
    val folded = buildString {
        for (c in value.lowercase()) append(FOLDS[c] ?: c)
    }
    return folded.replace(Regex("[^a-z0-9]+"), " ").trim()
}

private val LEADING_ARTICLE = Regex("^(the|a|an) ")

/** Works whose titles match what the player has typed, closest match first. */
fun searchPool(query: String, pool: List<DailyGameWork>, limit: Int = 6): List<DailyGameWork> {
    val needle = normalizeTitle(query)
    if (needle.isEmpty()) return emptyList()
    return pool
        .mapNotNull { work ->
            val title = normalizeTitle(work.title)
            val withoutArticle = title.replace(LEADING_ARTICLE, "")
            val score = when {
                title.startsWith(needle) || withoutArticle.startsWith(needle) -> 0
                title.split(" ").any { it.startsWith(needle) } -> 1
                title.contains(needle) -> 2
                else -> return@mapNotNull null
            }
            work to score
        }
        .sortedWith(compareBy<Pair<DailyGameWork, Int>> { it.second }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.first.title })
        .take(limit)
        .map { it.first }
}

/** A player's record across every finished day, here and (signed in) on other devices. */
data class DailyGameStats(
    val played: Int,
    val won: Int,
    /** Days in a row solved on the day, running back from today (or yesterday). */
    val streak: Int,
    val best: Int,
    /** Own guesses per solve on this device, hints left out; null before a first solve. */
    val averageGuesses: Double?,
    /** Whether today's puzzle was solved or given up on, here or on another device. */
    val finishedToday: Boolean,
)

private data class Finish(val solved: Boolean, val solvedOnTheDay: Boolean)

/**
 * Every finished day, from this device and the account. The server only takes
 * results on a puzzle's own day, so each of its solves counts for a streak; a day
 * solved here from the archive doesn't, even if it was given up on the day elsewhere.
 */
class DailyGameRecord(
    days: Map<LocalDate, DailyGameDayRecord>,
    history: List<DailyGameFinish>,
) {
    private val localDays = days
    private val finishes: Map<LocalDate, Finish> = buildMap {
        for ((date, day) in days) {
            if (day.solved || day.gaveUp) put(date, Finish(day.solved, day.solved && !day.fromArchive))
        }
        for (finish in history) {
            val local = get(finish.date)
            put(
                finish.date,
                Finish(
                    solved = finish.solved || local?.solved == true,
                    solvedOnTheDay = finish.solved || local?.solvedOnTheDay == true,
                ),
            )
        }
    }

    /** Whether the day's puzzle was solved or given up on, here or on another device. */
    fun finishedOn(date: LocalDate): Boolean = date in finishes

    private fun solvedOnTheDay(date: LocalDate) = finishes[date]?.solvedOnTheDay == true

    private fun runEndingOn(last: LocalDate): Int {
        var length = 0
        var date = last
        while (solvedOnTheDay(date)) {
            length++
            date = date.previousDay()
        }
        return length
    }

    fun stats(today: LocalDate): DailyGameStats {
        val played = finishes.size
        val won = finishes.values.count { it.solved }
        // Only this device's solves carry their guesses.
        val localSolves = localDays.values.filter { it.solved }
        val averageGuesses = if (localSolves.isEmpty()) null
        else localSolves.sumOf { day -> day.entries.count { !it.hint } }.toDouble() / localSolves.size
        // The streak runs back from the player's today, whichever day's puzzle is
        // open, and only through days solved on the day. Today's unfinished puzzle
        // doesn't break a streak that ran through yesterday.
        val finishedToday = finishedOn(today)
        val streak = runEndingOn(if (finishedToday) today else today.previousDay())
        // Every run ends on a day solved on the day whose next day wasn't.
        val best = finishes.keys
            .filter { solvedOnTheDay(it) && !solvedOnTheDay(it.nextDay()) }
            .maxOfOrNull { runEndingOn(it) } ?: 0
        return DailyGameStats(played, won, streak, best, averageGuesses, finishedToday)
    }
}

/** Whether the board offers a hint for being stuck: this many cold guesses in a row (web "Three cold in a row"). */
const val STUCK_AFTER_COLD_GUESSES = 3

/**
 * One day's game as the board plays it: the puzzle with the player's entries on it
 * (web `useDailyGame`). [today] is the player's own date; a puzzle from before it is
 * played from the archive.
 */
class DailyGameBoard(
    val puzzle: DailyGamePuzzle,
    val record: DailyGameDayRecord,
    today: LocalDate,
) {
    val poolSize: Int = puzzle.works.size
    private val worksById = puzzle.works.associateBy { it.id }
    val answer: DailyGameWork? = puzzle.works.firstOrNull { it.rank == 1 }
    val fromArchive: Boolean = puzzle.date < today

    /** In the order they were made. */
    val guesses: List<RankedGuess> = record.entries.mapNotNull { entry ->
        worksById[entry.id]?.let { rankGuess(it, poolSize, entry.hint, answer?.year) }
    }
    val guessesByRank: List<RankedGuess> = guesses.sortedBy { it.work.rank }
    val latestGuess: RankedGuess? = guesses.lastOrNull()
    val guessCount: Int = guesses.count { !it.hint }
    val hintCount: Int = guesses.size - guessCount

    val solved: Boolean = record.solved
    val gaveUp: Boolean = record.gaveUp && !solved
    val finished: Boolean = solved || gaveUp

    /** The work the next hint reveals, if any is left to give. */
    val nextHint: DailyGameWork? = hintRank(guesses.map { it.work.rank }.toSet(), poolSize)
        ?.let { rank -> puzzle.works.firstOrNull { it.rank == rank } }
    val canHint: Boolean = nextHint != null

    /** The spotlight's offer of a hint once the last three guesses were all cold. */
    val offerHint: Boolean = canHint && guesses.takeLast(STUCK_AFTER_COLD_GUESSES).let { recent ->
        recent.size == STUCK_AFTER_COLD_GUESSES && recent.all { !it.hint && it.temperature == Temperature.COLD }
    }

    fun hasGuessed(id: String): Boolean = record.entries.any { it.id == id }

    /** The record after guessing [id]; null for a work already on the board. */
    fun guess(id: String): DailyGameDayRecord? = if (hasGuessed(id)) null else addEntry(id, hint = false)

    /** The record after taking the next hint; null when there is none to give. */
    fun takeHint(): DailyGameDayRecord? = nextHint?.let { addEntry(it.id, hint = true) }

    fun giveUp(): DailyGameDayRecord = record.copy(gaveUp = true, fromArchive = record.fromArchive || fromArchive)

    private fun addEntry(id: String, hint: Boolean) = record.copy(
        entries = record.entries + DailyGameEntry(id, hint),
        solved = record.solved || id == answer?.id,
        fromArchive = record.fromArchive || fromArchive,
    )

    /** The spoiler-free share text; a streak is only shown for a puzzle played on its day. */
    fun share(streak: Int): String = shareText(
        name = puzzle.mode.gameName,
        puzzle = puzzle.puzzle,
        trail = guesses.map { TrailMark(it.work.rank, it.hint) },
        poolSize = poolSize,
        solved = solved,
        streak = if (fromArchive) 0 else streak,
        url = sharedGameUrl(puzzle.mode, if (fromArchive) puzzle.date else null),
    )
}

/** One cell of the archive calendar. */
data class CalendarDay<T>(val date: LocalDate, val day: Int, val entry: T?)

data class CalendarMonth<T>(
    val year: Int,
    val month: Month,
    /** Blank cells before the 1st, so it lands under its weekday (Sunday first). */
    val leadingBlanks: Int,
    val days: List<CalendarDay<T>>,
) {
    val label: String get() = "${month.displayName()} $year"
}

private fun DayOfWeek.sundayFirstIndex(): Int = isoDayNumber % 7

/** Lays dated entries out as calendar months, newest month first (web `calendarMonths`). */
fun <T> calendarMonths(entries: List<T>, dateOf: (T) -> LocalDate): List<CalendarMonth<T>> {
    val byDate = entries.associateBy(dateOf)
    val months = entries.map { dateOf(it).let { d -> d.year to d.month } }.distinct()
        .sortedWith(compareByDescending<Pair<Int, Month>> { it.first }.thenByDescending { it.second.number })
    return months.map { (year, month) ->
        val first = LocalDate(year, month, 1)
        val length = first.daysUntil(first.plus(DatePeriod(months = 1)))
        CalendarMonth(
            year = year,
            month = month,
            leadingBlanks = first.dayOfWeek.sundayFirstIndex(),
            days = (1..length).map { day ->
                val date = LocalDate(year, month, day)
                CalendarDay(date, day, byDate[date])
            },
        )
    }
}

/** Time left until the player's next midnight, as `H:MM:SS`. */
fun untilMidnight(now: LocalDateTime, timeZone: TimeZone): String {
    val midnight = now.date.nextDay().atStartOfDayIn(timeZone)
    val millis = (midnight - now.toInstant(timeZone)).inWholeMilliseconds
    val seconds = max(0L, ceil(millis / 1000.0).toLong())
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return "$hours:${(minutes).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
}
