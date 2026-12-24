package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.stats.AchievementTracker
import com.postpole.zonepip.stats.LevelResult
import com.postpole.zonepip.stats.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private class FakeAnalytics : Analytics {
    val nonFatals = ArrayList<Throwable>()
    override fun logEvent(name: String, params: Map<String, Any>) = Unit
    override fun setUserProperty(name: String, value: String?) = Unit
    override fun logScreenView(screenName: String) = Unit
    override fun recordNonFatal(throwable: Throwable) { nonFatals += throwable }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CrashSafetyTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scopes = ArrayList<CoroutineScope>()
    private val analytics = FakeAnalytics()

    private val levelKey = stringPreferencesKey("game_current_level")
    private val boardKey = stringPreferencesKey("game_current_board")
    private val resultsKey = stringSetPreferencesKey("game_level_results")
    private val completedKey = stringSetPreferencesKey("game_completed_levels")

    @After
    fun tearDown() = scopes.forEach { it.cancel() }

    private fun scope() = CoroutineScope(UnconfinedTestDispatcher()).also { scopes += it }

    private fun plainStore(): DataStore<Preferences> =
        createSafeDataStore(analytics, scope()) { File(tmp.newFolder(), "s.preferences_pb") }

    private val levelId = Catalog.orderedIds.first()
    private val validBoard get() = GameBoard(Catalog.byId(levelId)!!.level).encode()

    private suspend fun seed(store: DataStore<Preferences>, id: String?, board: String?) {
        store.edit {
            id?.let { v -> it[levelKey] = v }
            board?.let { v -> it[boardKey] = v }
        }
    }

    @Test
    fun corruptDataStoreFileStartsWithDefaultsAndRecordsOnce() = runTest {
        val file = File(tmp.newFolder(), "settings.preferences_pb")
        file.writeBytes(byteArrayOf(1, 2, 3, 120, -5, 99, 0, 77, -128, 42))
        val store = createSafeDataStore(analytics, scope()) { file }

        val settings = SettingsRepository(store)
        val games = GameRepository(store, analytics = analytics)
        assertFalse(settings.tutorialDone.first())
        assertTrue(settings.soundEnabled.first())
        assertTrue(games.completedLevels.first().isEmpty())
        assertTrue(games.results.first().isEmpty())
        assertNull(games.current())
        assertEquals(1, analytics.nonFatals.size)
    }

    @Test
    fun validAutosaveIsKeptAndNotRecorded() = runTest {
        val store = plainStore()
        seed(store, levelId, validBoard)
        val saved = GameRepository(store, analytics = analytics).current()
        assertEquals(SavedGame(levelId, validBoard), saved)
        assertEquals(validBoard, store.data.first()[boardKey])
        assertTrue(analytics.nonFatals.isEmpty())
    }

    @Test
    fun unknownLevelIdIsDropped() = runTest {
        val store = plainStore()
        seed(store, "no-such-level", validBoard)
        assertNull(GameRepository(store, analytics = analytics).current())
        assertCleared(store)
        assertEquals(1, analytics.nonFatals.size)
    }

    @Test
    fun wrongLengthBoardIsDropped() = runTest {
        val store = plainStore()
        seed(store, levelId, "...|")
        assertNull(GameRepository(store, analytics = analytics).current())
        assertCleared(store)
        assertEquals(1, analytics.nonFatals.size)
    }

    @Test
    fun invalidCharactersAreDropped() = runTest {
        val store = plainStore()
        val n = Catalog.byId(levelId)!!.level.size.let { it * it }
        seed(store, levelId, "x".repeat(n) + "|")
        assertNull(GameRepository(store, analytics = analytics).current())
        assertCleared(store)
        assertEquals(1, analytics.nonFatals.size)
    }

    @Test
    fun levelWithoutBoardIsKeptWithoutRecording() = runTest {
        val store = plainStore()
        seed(store, levelId, null)
        assertEquals(SavedGame(levelId, null), GameRepository(store, analytics = analytics).current())
        assertTrue(analytics.nonFatals.isEmpty())
    }

    @Test
    fun malformedResultEntryKeepsTheGoodOnes() = runTest {
        val store = plainStore()
        store.edit {
            it[completedKey] = setOf("a", "b")
            it[resultsKey] = setOf("a|5|60|1|2", "garbage", "|1|2|3|4", "b|x|y|z|w")
        }
        val results = GameRepository(store, analytics = analytics).results.first()
        assertEquals(listOf(LevelResult("a", 5, 60, 1, 2), LevelResult("b", null, null, null, null)), results)
    }

    @Test
    fun statsSurviveAMalformedResultEntry() = runTest {
        val store = plainStore()
        store.edit {
            it[completedKey] = setOf("a", "b")
            it[resultsKey] = setOf("a|5|60|1|2", "garbage")
        }
        val games = GameRepository(store, analytics = analytics)
        val state = StatsRepository(games, AchievementTracker(store, analytics)).state.first()
        assertEquals(2, state.stats.levelsCleared)
        assertEquals(60L, state.stats.totalSeconds)
    }

    private suspend fun assertCleared(store: DataStore<Preferences>) {
        val p = store.data.first()
        assertNull(p[levelKey])
        assertNull(p[boardKey])
    }
}
