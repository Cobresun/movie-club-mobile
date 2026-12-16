package cobresun.movieclub.app.dailygame.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cobresun.movieclub.app.core.data.OfflineStore
import cobresun.movieclub.app.core.data.toRemote
import cobresun.movieclub.app.core.domain.ApiError
import cobresun.movieclub.app.core.domain.DataError
import cobresun.movieclub.app.core.domain.EmptyResult
import cobresun.movieclub.app.core.domain.Result
import cobresun.movieclub.app.core.domain.map
import cobresun.movieclub.app.core.domain.runSuspendCatching
import cobresun.movieclub.app.dailygame.data.dto.DailyGameCtaClickBodyDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGamePuzzleDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGameResultBodyDto
import cobresun.movieclub.app.dailygame.data.mappers.toEntries
import cobresun.movieclub.app.dailygame.data.mappers.toFinishes
import cobresun.movieclub.app.dailygame.data.mappers.toPuzzle
import cobresun.movieclub.app.dailygame.data.network.DailyGameDataSource
import cobresun.movieclub.app.dailygame.domain.DailyGameArchiveEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameFinish
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGamePuzzle
import cobresun.movieclub.app.dailygame.domain.DailyGameRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Puzzles are kept for the session (a date's answer never changes once drawn), and the
 * last one per mode on disk, so today's game reopens with no connection. Not through
 * `readThrough`: the game isn't club data, and shouldn't mark the club as showing saved data.
 */
class DailyGameRepositoryImpl(
    private val dataSource: DailyGameDataSource,
    private val offline: OfflineStore,
    private val dataStore: DataStore<Preferences>,
) : DailyGameRepository {
    private val mutex = Mutex()
    private val puzzles = LinkedHashMap<Pair<DailyGameMode, LocalDate>, DailyGamePuzzle>()
    private val playerKey = stringPreferencesKey("daily_game_player")

    private fun offlineKey(mode: DailyGameMode) = "daily-game/${mode.clubType}/puzzle"

    override suspend fun getPuzzle(mode: DailyGameMode, date: LocalDate): Result<DailyGamePuzzle, ApiError> {
        mutex.withLock { puzzles[mode to date] }?.let { return Result.Success(it) }
        return when (val result = dataSource.getPuzzle(mode.clubType, date.toString())) {
            is Result.Success -> {
                offline.save(offlineKey(mode), DailyGamePuzzleDto.serializer(), result.data)
                val puzzle = result.data.toPuzzle(mode, date)
                remember(mode to date, puzzle)
                Result.Success(puzzle)
            }
            is Result.Error -> {
                val saved = if (result.error.remote.isConnectivityFailure) {
                    offline.load(offlineKey(mode), DailyGamePuzzleDto.serializer())
                        ?.takeIf { it.date == date.toString() }
                } else null
                if (saved != null) Result.Success(saved.toPuzzle(mode, date)) else result
            }
        }
    }

    private suspend fun remember(key: Pair<DailyGameMode, LocalDate>, puzzle: DailyGamePuzzle) = mutex.withLock {
        puzzles[key] = puzzle
        // A puzzle holds thousands of ranked works: keep the few a session moves between.
        while (puzzles.size > MAX_CACHED_PUZZLES) puzzles.remove(puzzles.keys.first())
    }

    override suspend fun getArchive(mode: DailyGameMode): Result<List<DailyGameArchiveEntry>, DataError.Remote> =
        dataSource.getArchive(mode.clubType).map { it.toEntries() }

    override suspend fun getHistory(mode: DailyGameMode): Result<List<DailyGameFinish>, DataError.Remote> =
        dataSource.getHistory(mode.clubType).map { it.toFinishes() }

    override suspend fun recordResult(
        mode: DailyGameMode,
        date: LocalDate,
        guesses: List<String>,
        hints: Int,
    ): EmptyResult<DataError.Remote> =
        dataSource.postResult(mode.clubType, date.toString(), DailyGameResultBodyDto(playerId(), guesses, hints)).toRemote()

    override suspend fun recordCtaClick(mode: DailyGameMode, date: LocalDate): EmptyResult<DataError.Remote> =
        dataSource.postCtaClick(mode.clubType, date.toString(), DailyGameCtaClickBodyDto(playerId())).toRemote()

    /**
     * A random id this install keeps for every daily game, so a finished puzzle counts
     * once per player in the site's stats (web `playerId`). Without storage it lasts the run.
     */
    @OptIn(ExperimentalUuidApi::class)
    private suspend fun playerId(): String {
        runSuspendCatching { dataStore.data.first()[playerKey] }.getOrNull()
            ?.takeIf { runCatching { Uuid.parse(it) }.isSuccess }
            ?.let { return it }
        val id = Uuid.random().toString()
        val _ = runSuspendCatching { dataStore.edit { it[playerKey] = id } }
        return id
    }

    private companion object {
        const val MAX_CACHED_PUZZLES = 4
    }
}
