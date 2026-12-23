package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** The in-progress game: which level and the encoded board (see GameBoard.encode). */
data class SavedGame(val levelId: String, val board: String?)

/** Autosave of the current game and the set of cleared levels. Stored on the device only. */
@Singleton
class GameRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    clock: Clock = DeviceClock,
) {
    /** Daily puzzle progress, kept in the same DataStore. */
    val daily = DailyRepository(dataStore, clock)

    val completedLevels: Flow<Set<String>> = dataStore.data.map { (it.asMap()[COMPLETED] as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet() }

    /** The level the player was last on, with its saved board if any. */
    suspend fun current(): SavedGame? {
        val prefs = dataStore.data.first().asMap()
        val id = prefs[CURRENT_LEVEL] as? String ?: return null
        return SavedGame(id, prefs[CURRENT_BOARD] as? String)
    }

    /** Makes [levelId] the current level, dropping any saved board for a different level. */
    suspend fun setCurrent(levelId: String) {
        dataStore.edit {
            if (it[CURRENT_LEVEL] != levelId) it.remove(CURRENT_BOARD)
            it[CURRENT_LEVEL] = levelId
        }
    }

    suspend fun saveBoard(levelId: String, encoded: String) {
        dataStore.edit {
            it[CURRENT_LEVEL] = levelId
            it[CURRENT_BOARD] = encoded
        }
    }

    suspend fun clearBoard() {
        dataStore.edit { it.remove(CURRENT_BOARD) }
    }

    suspend fun markCompleted(levelId: String) {
        dataStore.edit {
            val done = (it.asMap()[COMPLETED] as? Set<*>)?.filterIsInstance<String>().orEmpty().toSet()
            it[COMPLETED] = done + levelId
            it.remove(CURRENT_BOARD)
        }
    }

    /** Replaces the cleared-level set (used by backup restore). The in-progress board is dropped. */
    suspend fun restoreCompleted(levelIds: Set<String>) {
        dataStore.edit {
            it[COMPLETED] = levelIds
            it.remove(CURRENT_BOARD)
            it.remove(CURRENT_LEVEL)
        }
    }

    private companion object {
        val CURRENT_LEVEL = stringPreferencesKey("game_current_level")
        val CURRENT_BOARD = stringPreferencesKey("game_current_board")
        val COMPLETED = stringSetPreferencesKey("game_completed_levels")
    }
}

/** System clock that re-reads the device time zone on every call, so a zone change takes effect at once. */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}
