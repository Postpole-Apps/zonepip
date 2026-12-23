package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.postpole.zonepip.stats.LevelResult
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

    /**
     * Cleared levels with whatever play details were recorded (first clear only). Levels cleared
     * before details were recorded appear with just an id. Details of levels no longer in the
     * cleared set (e.g. after a restore) are ignored.
     */
    val results: Flow<List<LevelResult>> = dataStore.data.map { prefs ->
        val done = (prefs.asMap()[COMPLETED] as? Set<*>)?.filterIsInstance<String>().orEmpty()
        val details = (prefs.asMap()[RESULTS] as? Set<*>)?.filterIsInstance<String>().orEmpty()
            .mapNotNull(::parseResult).associateBy { it.levelId }
        done.sorted().map { details[it] ?: LevelResult(it) }
    }

    /** Marks [levelId] cleared; [details] (size, time, hints, undos) is kept if none was recorded yet. */
    suspend fun markCompleted(levelId: String, details: LevelResult? = null) {
        dataStore.edit {
            val done = (it.asMap()[COMPLETED] as? Set<*>)?.filterIsInstance<String>().orEmpty().toSet()
            it[COMPLETED] = done + levelId
            if (details != null) {
                val old = (it.asMap()[RESULTS] as? Set<*>)?.filterIsInstance<String>().orEmpty().toSet()
                if (old.none { r -> r.substringBefore("|") == levelId }) {
                    it[RESULTS] = old + encodeResult(details.copy(levelId = levelId))
                }
            }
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
        val RESULTS = stringSetPreferencesKey("game_level_results")

        fun encodeResult(r: LevelResult) =
            listOf(r.levelId, r.size, r.seconds, r.hints, r.undos).joinToString("|") { it?.toString() ?: "" }

        fun parseResult(s: String): LevelResult? {
            val p = s.split("|")
            if (p.size != 5 || p[0].isEmpty()) return null
            return LevelResult(p[0], p[1].toIntOrNull(), p[2].toLongOrNull(), p[3].toIntOrNull(), p[4].toIntOrNull())
        }
    }
}

/** System clock that re-reads the device time zone on every call, so a zone change takes effect at once. */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}
