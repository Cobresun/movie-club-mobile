package cobresun.movieclub.app.dailygame.data.mappers

import cobresun.movieclub.app.dailygame.data.dto.DailyGameArchiveDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGameHistoryDto
import cobresun.movieclub.app.dailygame.data.dto.DailyGamePuzzleDto
import cobresun.movieclub.app.dailygame.data.dto.StoredDayDto
import cobresun.movieclub.app.dailygame.data.dto.StoredDaysDto
import cobresun.movieclub.app.dailygame.data.dto.StoredEntryDto
import cobresun.movieclub.app.dailygame.domain.DailyGameArchiveEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameClue
import cobresun.movieclub.app.dailygame.domain.DailyGameDayRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameEntry
import cobresun.movieclub.app.dailygame.domain.DailyGameFinish
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGamePuzzle
import cobresun.movieclub.app.dailygame.domain.DailyGameWork
import kotlinx.datetime.LocalDate

private fun String.toDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

fun DailyGamePuzzleDto.toPuzzle(mode: DailyGameMode, requested: LocalDate): DailyGamePuzzle = DailyGamePuzzle(
    mode = mode,
    date = date.toDateOrNull() ?: requested,
    puzzle = puzzle,
    works = works.map { work ->
        DailyGameWork(
            id = work.id,
            title = work.title,
            year = work.year,
            imageUrl = work.imageUrl,
            rank = work.rank,
            clues = work.clues.map { DailyGameClue(it.text, it.shared, it.era) },
        )
    },
    answerImageUrl = answerImageUrl,
)

fun DailyGameArchiveDto.toEntries(): List<DailyGameArchiveEntry> =
    puzzles.mapNotNull { entry -> entry.date.toDateOrNull()?.let { DailyGameArchiveEntry(it, entry.puzzle) } }

fun DailyGameHistoryDto.toFinishes(): List<DailyGameFinish> =
    finishes.mapNotNull { finish -> finish.date.toDateOrNull()?.let { DailyGameFinish(it, finish.solved) } }

fun StoredDaysDto.toDays(): Map<LocalDate, DailyGameDayRecord> = days.mapNotNull { (date, day) ->
    date.toDateOrNull()?.let { parsed ->
        parsed to DailyGameDayRecord(
            entries = day.entries.map { DailyGameEntry(it.id, it.hint) },
            solved = day.solved,
            gaveUp = day.gaveUp,
            fromArchive = day.fromArchive,
        )
    }
}.toMap()

fun DailyGameDayRecord.toStored(): StoredDayDto = StoredDayDto(
    entries = entries.map { StoredEntryDto(it.id, it.hint) },
    solved = solved,
    gaveUp = gaveUp,
    fromArchive = fromArchive,
)
