package com.postpole.zonepip.debug

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.GameBoard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DemoSeedTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val today = LocalDate.parse("2026-03-09")
    private val clock = Clock.fixed(Instant.parse("2026-03-09T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun seedsClearedLevelsStreakAutosaveAndTutorial() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher())
        try {
            val file = File(tmp.newFolder(), "s.preferences_pb")
            val store = PreferenceDataStoreFactory.create(scope = scope) { file }
            val game = GameRepository(store, clock)
            val settings = SettingsRepository(store)

            DemoSeed.apply(game, settings, today)

            assertEquals(DemoSeed.CLEARED_LEVELS, game.completedLevels.first())
            assertTrue(DemoSeed.CLEARED_LEVELS.all { it in Catalog.allIds })

            val daily = game.daily.current()
            assertEquals(DemoSeed.STREAK_DAYS, daily.currentStreak(today))
            assertEquals(today, daily.lastCleared)

            val saved = game.current()
            assertNotNull(saved)
            assertEquals(DemoSeed.AUTOSAVE_LEVEL, saved!!.levelId)
            assertFalse(saved.levelId in DemoSeed.CLEARED_LEVELS)
            val board = GameBoard.decode(Catalog.byId(saved.levelId)!!.level, saved.board!!)
            assertNotNull(board)
            assertEquals(DemoSeed.AUTOSAVE_MARKERS, board!!.markers().size)
            assertFalse(board.isSolved())
            assertTrue(board.conflicts().isEmpty())

            assertTrue(settings.tutorialDone.first())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun onlyTheScreenshotsValueRequestsTheSeed() {
        assertTrue(DemoSeed.isRequested("screenshots"))
        assertFalse(DemoSeed.isRequested(null))
        assertFalse(DemoSeed.isRequested("other"))
    }
}
