package cobresun.movieclub.app.dailygame.domain

import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.EmptyResult
import cobresun.movieclub.app.core.domain.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** `/api/daily-game/:clubType`: public, except a signed-in player's own history. */
@MustUseReturnValues
interface DailyGameRepository {
    /**
     * A day's puzzle. The answer for a date never changes once drawn, so it is kept for
     * the session and on disk, for a player who reopens it with no connection. A 404
     * (`httpCode`) means the day has no puzzle, or today's is still being put together.
     */
    suspend fun getPuzzle(mode: DailyGameMode, date: LocalDate): Result<DailyGamePuzzle, ApiError>

    /** Every puzzle the game has had, up to the furthest-ahead day anywhere, newest first. */
    suspend fun getArchive(mode: DailyGameMode): Result<List<DailyGameArchiveEntry>, DataError.Remote>

    /** The signed-in player's days finished on their own day, from every device. */
    suspend fun getHistory(mode: DailyGameMode): Result<List<DailyGameFinish>, DataError.Remote>

    /** Records a puzzle finished on its day, for the site's stats (and a signed-in player's history). */
    suspend fun recordResult(
        mode: DailyGameMode,
        date: LocalDate,
        guesses: List<String>,
        hints: Int,
    ): EmptyResult<DataError.Remote>

    /** Records that a signed-out finisher followed the call to start a club. */
    suspend fun recordCtaClick(mode: DailyGameMode, date: LocalDate): EmptyResult<DataError.Remote>
}

/**
 * The player's progress on this device, per mode and day (web keeps it in
 * `localStorage`), so a game can be left and come back to, and streaks count.
 */
interface DailyGameStore {
    fun days(mode: DailyGameMode): Flow<Map<LocalDate, DailyGameDayRecord>>

    suspend fun saveDay(mode: DailyGameMode, date: LocalDate, record: DailyGameDayRecord)
}
