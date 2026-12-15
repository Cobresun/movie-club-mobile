package cobresun.movieclub.app.dailygame.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class DailyGameClueDto(
    val text: String,
    val shared: Boolean,
    val era: Boolean = false,
)

@Serializable
data class DailyGameWorkDto(
    val id: String,
    val title: String,
    val year: Int? = null,
    val imageUrl: String? = null,
    val rank: Int,
    val clues: List<DailyGameClueDto> = emptyList(),
)

/** `GET /api/daily-game/:clubType/:date`. */
@Serializable
data class DailyGamePuzzleDto(
    val clubType: String,
    val date: String,
    val puzzle: Int,
    val works: List<DailyGameWorkDto>,
    val answerImageUrl: String? = null,
)

@Serializable
data class DailyGameArchiveEntryDto(val date: String, val puzzle: Int)

/** `GET /api/daily-game/:clubType/archive`. */
@Serializable
data class DailyGameArchiveDto(
    val clubType: String,
    val puzzles: List<DailyGameArchiveEntryDto> = emptyList(),
)

@Serializable
data class DailyGameFinishDto(val date: String, val solved: Boolean)

/** `GET /api/daily-game/:clubType/history` (signed in). */
@Serializable
data class DailyGameHistoryDto(
    val clubType: String,
    val finishes: List<DailyGameFinishDto> = emptyList(),
)

/** `POST /api/daily-game/:clubType/:date/result`. */
@Serializable
data class DailyGameResultBodyDto(
    /** A random id this install keeps, so a day counts once per player. */
    val playerId: String,
    /** The works the player guessed themselves, in order. */
    val guesses: List<String>,
    val hints: Int,
)

/** `POST /api/daily-game/:clubType/:date/cta-click`. */
@Serializable
data class DailyGameCtaClickBodyDto(val playerId: String)

/** One day's progress as this device stores it (the web's `localStorage` shape). */
@Serializable
data class StoredDayDto(
    val entries: List<StoredEntryDto> = emptyList(),
    val solved: Boolean = false,
    val gaveUp: Boolean = false,
    val fromArchive: Boolean = false,
)

@Serializable
data class StoredEntryDto(val id: String, val hint: Boolean)

@Serializable
data class StoredDaysDto(val days: Map<String, StoredDayDto> = emptyMap())
