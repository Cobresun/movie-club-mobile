package cobresun.movieclub.app.dailygame.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cobresun.movieclub.app.core.domain.AsyncResult
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.toAsyncResult
import cobresun.movieclub.app.dailygame.domain.DailyGameArchiveEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameBoard
import cobresun.movieclub.app.dailygame.domain.DailyGameDayRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameFinish
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGamePuzzle
import cobresun.movieclub.app.dailygame.domain.DailyGameRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameRepository
import cobresun.movieclub.app.dailygame.domain.DailyGameStats
import cobresun.movieclub.app.dailygame.domain.DailyGameStore
import cobresun.movieclub.app.dailygame.domain.DailyGameWork
import cobresun.movieclub.app.dailygame.domain.DayProgress
import cobresun.movieclub.app.dailygame.domain.Temperature
import cobresun.movieclub.app.dailygame.domain.progress
import cobresun.movieclub.app.dailygame.domain.temperature
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** A replayed flash on a row, as when the player guesses it again. */
data class Nudge(val id: String, val count: Int)

data class DailyGameState(
    val mode: DailyGameMode,
    /** The player's own date; the puzzle turns over at their midnight. */
    val today: LocalDate,
    /** The past day being played from the archive; null plays today's puzzle. */
    val date: LocalDate?,
    val signedIn: Boolean,
    val puzzle: AsyncResult<DailyGamePuzzle> = AsyncResult.Loading,
    /** The puzzle answered 404: today's isn't ready yet, or a past day never had one. */
    val puzzleNotFound: Boolean = false,
    /** This device's days, by date. */
    val days: Map<LocalDate, DailyGameDayRecord> = emptyMap(),
    /** A signed-in player's finishes from every device. */
    val history: List<DailyGameFinish> = emptyList(),
    /** Every puzzle so far, newest first, for the archive and "Catch up". */
    val archive: AsyncResult<List<DailyGameArchiveEntry>> = AsyncResult.Loading,
    /** A game restored already finished renders still; only one finished on this visit celebrates. */
    val finishedOnArrival: Boolean = false,
    /** "You already guessed X — it's #N." */
    val notice: String? = null,
    /** The guess just made, which gets its entrance. */
    val freshId: String? = null,
    val nudge: Nudge? = null,
    /** Bumped to shake the guess field (a repeated guess). */
    val shake: Int = 0,
) {
    val board: DailyGameBoard? = (puzzle as? AsyncResult.Success)?.data?.let { puzzle ->
        DailyGameBoard(puzzle, days[puzzle.date] ?: DailyGameDayRecord(), today)
    }

    val record: DailyGameRecord = DailyGameRecord(days, history)

    val stats: DailyGameStats = record.stats(today)

    /** The archive as the player can open it: nothing past their today. */
    val playableArchive: List<DailyGameArchiveEntry>
        get() = (archive as? AsyncResult.Success)?.data.orEmpty().filter { it.date <= today }

    /** How far the player got with each day, for the archive calendar. */
    val progress: Map<LocalDate, DayProgress> = days.mapNotNull { (date, day) -> day.progress()?.let { date to it } }.toMap()

    /** The newest past day the player hasn't finished, here or on another device (web `CatchUpLink`). */
    val missed: DailyGameArchiveEntry?
        get() = playableArchive.firstOrNull { it.date < today && !record.finishedOn(it.date) }

    /** The day the archive highlights: the open puzzle. */
    val openDate: LocalDate get() = date ?: today
}

sealed interface DailyGameAction {
    data class Guess(val work: DailyGameWork) : DailyGameAction
    data object TakeHint : DailyGameAction
    data object GiveUp : DailyGameAction
    data object Share : DailyGameAction
    /** A signed-out finisher followed the call to start a club. */
    data object StartClub : DailyGameAction
    data object Retry : DailyGameAction
    /** Back in view: read the clock again, since a sleeping device holds timers back. */
    data object Resumed : DailyGameAction
    data object LoadArchive : DailyGameAction
}

sealed interface DailyGameEvent {
    data class Share(val text: String) : DailyGameEvent
    /** A new entry on the board, for its haptic: [answer] when it solved the puzzle. */
    data class Entered(val temperature: Temperature, val answer: Boolean, val hint: Boolean) : DailyGameEvent
    data object Duplicate : DailyGameEvent
    data object GaveUp : DailyGameEvent
}

/**
 * Plays one mode's puzzle for a day (web `DailyGameView` + `DailyGameBoard` +
 * `useDailyGame`). Progress is kept on the device; a finish on its own day is
 * sent for the site's stats, and a signed-in player's history merges in so the
 * streak follows the account.
 */
class DailyGameViewModel(
    private val mode: DailyGameMode,
    requestedDate: LocalDate?,
    signedIn: Boolean,
    private val repository: DailyGameRepository,
    private val store: DailyGameStore,
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) : ViewModel() {

    private val _state = MutableStateFlow(
        DailyGameState(
            mode = mode,
            today = today(),
            // Today, or a day still to come for this player, is the game's own page.
            date = requestedDate?.takeIf { it < today() },
            signedIn = signedIn,
        )
    )
    val state: StateFlow<DailyGameState> = _state.asStateFlow()

    private val events = Channel<DailyGameEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    private var puzzleJob: Job? = null
    private var daysLoaded = false
    /** The puzzle dates whose arrival was already judged finished-or-not. */
    private var arrivedFor: LocalDate? = null

    init {
        viewModelScope.launch {
            store.days(mode).collect { days ->
                daysLoaded = true
                _state.update { it.copy(days = days) }
                markArrival()
            }
        }
        loadPuzzle()
        loadArchive()
        if (signedIn) {
            viewModelScope.launch {
                (repository.getHistory(mode) as? Result.Success)?.data?.let { history ->
                    _state.update { it.copy(history = history) }
                }
            }
        }
        // The player's clock, so a game left open overnight turns over at their midnight.
        viewModelScope.launch {
            while (true) {
                delay(CLOCK_TICK_MS)
                checkDate()
            }
        }
    }

    fun onAction(action: DailyGameAction) {
        when (action) {
            is DailyGameAction.Guess -> guess(action.work)
            DailyGameAction.TakeHint -> takeHint()
            DailyGameAction.GiveUp -> giveUp()
            DailyGameAction.Share -> share()
            DailyGameAction.StartClub -> recordStart()
            DailyGameAction.Retry -> loadPuzzle()
            DailyGameAction.Resumed -> checkDate()
            DailyGameAction.LoadArchive -> loadArchive()
        }
    }

    private fun checkDate() {
        val now = today()
        val current = _state.value
        if (now == current.today) return
        _state.update { it.copy(today = now, date = it.date?.takeIf { date -> date < now }) }
        // Today's puzzle is a new one now; a past day's stays open.
        if (current.date == null) loadPuzzle()
        loadArchive()
    }

    private fun loadPuzzle() {
        puzzleJob?.cancel()
        val date = _state.value.openDate
        _state.update {
            it.copy(puzzle = AsyncResult.Loading, puzzleNotFound = false, notice = null, freshId = null, nudge = null)
        }
        puzzleJob = viewModelScope.launch {
            val result = repository.getPuzzle(mode, date)
            _state.update { state ->
                when (result) {
                    is Result.Success -> state.copy(puzzle = AsyncResult.Success(result.data))
                    is Result.Error -> state.copy(
                        puzzle = AsyncResult.Error(result.error.remote),
                        puzzleNotFound = result.error.httpCode == 404,
                    )
                }
            }
            markArrival()
        }
    }

    private fun loadArchive() {
        viewModelScope.launch {
            val result = repository.getArchive(mode).toAsyncResult()
            // A refresh that fails keeps the archive already shown.
            _state.update { if (result is AsyncResult.Error && it.archive is AsyncResult.Success) it else it.copy(archive = result) }
        }
    }

    private fun markArrival() {
        val board = _state.value.board ?: return
        if (!daysLoaded || arrivedFor == board.puzzle.date) return
        arrivedFor = board.puzzle.date
        _state.update { it.copy(finishedOnArrival = board.finished) }
    }

    private fun save(board: DailyGameBoard, record: DailyGameDayRecord) {
        val date = board.puzzle.date
        // Painted at once; the store's flow then confirms it.
        _state.update { it.copy(days = it.days + (date to record)) }
        viewModelScope.launch { store.saveDay(mode, date, record) }
        val after = DailyGameBoard(board.puzzle, record, _state.value.today)
        // Only a game finished on this visit is sent; reopening a finished day isn't a new
        // result. The stats count each puzzle on its own day, so archive plays aren't sent.
        if (!board.finished && after.finished && !after.fromArchive) {
            viewModelScope.launch {
                // Stats only: a lost result never bothers the player.
                val _ = repository.recordResult(
                    mode,
                    date,
                    guesses = after.guesses.filter { !it.hint }.map { it.work.id },
                    hints = after.hintCount,
                )
            }
        }
    }

    private fun guess(work: DailyGameWork) {
        val board = _state.value.board ?: return
        if (board.finished) return
        val record = board.guess(work.id)
        if (record == null) {
            _state.update {
                it.copy(
                    notice = "You already guessed ${work.title} — it's #${work.rank}.",
                    shake = it.shake + 1,
                    nudge = Nudge(work.id, (it.nudge?.count ?: 0) + 1),
                )
            }
            events.trySend(DailyGameEvent.Duplicate)
            return
        }
        _state.update { it.copy(notice = null, freshId = work.id) }
        save(board, record)
        events.trySend(DailyGameEvent.Entered(temperatureOf(board, work), answer = work.rank == 1, hint = false))
    }

    private fun takeHint() {
        val board = _state.value.board ?: return
        if (board.finished) return
        val hint = board.nextHint ?: return
        val record = board.takeHint() ?: return
        _state.update { it.copy(notice = null, freshId = hint.id) }
        save(board, record)
        events.trySend(DailyGameEvent.Entered(temperatureOf(board, hint), answer = hint.rank == 1, hint = true))
    }

    private fun temperatureOf(board: DailyGameBoard, work: DailyGameWork) = temperature(work.rank, board.poolSize)

    private fun giveUp() {
        val board = _state.value.board ?: return
        if (board.finished) return
        save(board, board.giveUp())
        events.trySend(DailyGameEvent.GaveUp)
    }

    private fun share() {
        val state = _state.value
        val board = state.board ?: return
        events.trySend(DailyGameEvent.Share(board.share(state.stats.streak)))
    }

    // Counted against the same days as results, so archive plays aren't sent.
    private fun recordStart() {
        val board = _state.value.board ?: return
        if (board.fromArchive) return
        viewModelScope.launch { val _ = repository.recordCtaClick(mode, board.puzzle.date) }
    }

    private companion object {
        const val CLOCK_TICK_MS = 1_000L
    }
}
