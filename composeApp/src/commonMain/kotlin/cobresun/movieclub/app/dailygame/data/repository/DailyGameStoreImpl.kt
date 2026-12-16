package cobresun.movieclub.app.dailygame.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import cobresun.movieclub.app.core.domain.runSuspendCatching
import cobresun.movieclub.app.dailygame.data.dto.StoredDaysDto
import cobresun.movieclub.app.dailygame.data.mappers.toDays
import cobresun.movieclub.app.dailygame.data.mappers.toStored
import cobresun.movieclub.app.dailygame.domain.DailyGameDayRecord
import cobresun.movieclub.app.dailygame.domain.DailyGameMode
import cobresun.movieclub.app.dailygame.domain.DailyGameStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

/**
 * Each mode's days as one JSON value in the preferences DataStore, in the web's
 * `localStorage` shape. Unreadable data reads as a fresh start, like web.
 */
class DailyGameStoreImpl(
    private val dataStore: DataStore<Preferences>,
) : DailyGameStore {
    private fun key(mode: DailyGameMode) = stringPreferencesKey("daily_game:${mode.clubType}")

    private fun decode(raw: String?): StoredDaysDto =
        raw?.let { runCatching { json.decodeFromString(StoredDaysDto.serializer(), it) }.getOrNull() } ?: StoredDaysDto()

    override fun days(mode: DailyGameMode): Flow<Map<LocalDate, DailyGameDayRecord>> = dataStore.data
        .map { prefs -> prefs[key(mode)] }
        .distinctUntilChanged()
        .map { decode(it).toDays() }
        .catch { emit(emptyMap()) }

    override suspend fun saveDay(mode: DailyGameMode, date: LocalDate, record: DailyGameDayRecord) {
        val _ = runSuspendCatching {
            dataStore.edit { prefs ->
                val stored = decode(prefs[key(mode)])
                val next = stored.copy(days = stored.days + (date.toString() to record.toStored()))
                prefs[key(mode)] = json.encodeToString(StoredDaysDto.serializer(), next)
            }
        }
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
