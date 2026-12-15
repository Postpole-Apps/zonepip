package com.postpole.zonepip.ui.game

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.NoOpAnalytics
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Hint
import com.postpole.zonepip.engine.Solver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var file: File
    private val scopes = ArrayList<CoroutineScope>()

    @Before
    fun setUp() {
        kotlinx.coroutines.Dispatchers.setMain(UnconfinedTestDispatcher())
        file = File(tmp.newFolder(), "game.preferences_pb")
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        kotlinx.coroutines.Dispatchers.resetMain()
    }

    private fun repo(): GameRepository {
        val scope = CoroutineScope(UnconfinedTestDispatcher())
        scopes += scope
        return GameRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
    }

    /** Waits in real time (levels load on Dispatchers.Default) for a loaded state, optionally of a given level. */
    private suspend fun GameViewModel.loaded(levelId: String? = null): GameUiState =
        withContext(Dispatchers.Default) {
            withTimeout(30_000) { state.first { it != null && (levelId == null || it.levelId == levelId) }!! }
        }

    private val level = Catalog.tutorial.first().level
    private val solution get() = Solver.solve(level)!!

    @Test
    fun startsOnFirstTutorialLevelWithEmptyBoard() = runTest {
        val vm = GameViewModel(repo(), NoOpAnalytics)
        val s = vm.loaded()
        assertEquals("tutorial-1", s.levelId)
        assertTrue(s.cells.all { it == CellState.EMPTY })
        assertFalse(s.solved)
    }

    @Test
    fun tapCyclesAndUndoReverts() = runTest {
        val vm = GameViewModel(repo(), NoOpAnalytics)
        vm.loaded()
        val c = Cell(0, 0)
        vm.tap(c)
        assertEquals(CellState.NOTE, vm.state.value!!.stateAt(c))
        vm.tap(c)
        assertEquals(CellState.MARKER, vm.state.value!!.stateAt(c))
        vm.tap(c)
        assertEquals(CellState.EMPTY, vm.state.value!!.stateAt(c))
        vm.undo()
        assertEquals(CellState.MARKER, vm.state.value!!.stateAt(c))
        vm.restart()
        assertTrue(vm.state.value!!.cells.all { it == CellState.EMPTY })
        assertFalse(vm.state.value!!.canUndo)
    }

    @Test
    fun clashingMarkersAreFlaggedWithoutEndingTheGame() = runTest {
        val vm = GameViewModel(repo(), NoOpAnalytics)
        vm.loaded()
        vm.longPress(Cell(0, 0))
        vm.longPress(Cell(0, 1))
        val s = vm.state.value!!
        assertEquals(setOf(Cell(0, 0), Cell(0, 1)), s.conflictCells)
        assertFalse(s.solved)
        vm.undo()
        assertTrue(vm.state.value!!.conflictCells.isEmpty())
    }

    @Test
    fun hintShowsThenClearsOnNextAction() = runTest {
        val vm = GameViewModel(repo(), NoOpAnalytics)
        vm.loaded()
        vm.showHint()
        assertTrue(vm.state.value!!.hint is Hint.Place)
        vm.tap(Cell(0, 0))
        assertNull(vm.state.value!!.hint)
    }

    @Test
    fun solvingMarksClearedAndOffersNextLevel() = runTest {
        val repo = repo()
        val vm = GameViewModel(repo, NoOpAnalytics)
        vm.loaded()
        solution.forEach { vm.longPress(it) }
        assertTrue(vm.state.value!!.solved)
        assertTrue(vm.state.value!!.hasNext)
        assertEquals(setOf("tutorial-1"), repo.completedLevels.first())
        vm.nextLevel()
        assertEquals("tutorial-2", vm.loaded("tutorial-2").levelId)
    }

    private class FakeAnalytics : Analytics {
        val events = mutableListOf<Pair<String, Map<String, Any>>>()
        override fun logEvent(name: String, params: Map<String, Any>) {
            events += name to params
        }
        override fun setUserProperty(name: String, value: String?) = Unit
        override fun logScreenView(screenName: String) = Unit
        override fun recordNonFatal(throwable: Throwable) = Unit
        fun named(n: String) = events.filter { it.first == n }.map { it.second }
    }

    @Test
    fun levelStartEmitsOnceWithSizeAndBand() = runTest {
        val a = FakeAnalytics()
        GameViewModel(repo(), a).loaded()
        assertEquals(
            listOf(mapOf("level_id" to "tutorial-1", "size" to 4, "band" to "tutorial")),
            a.named("level_start"),
        )
    }

    @Test
    fun hintAndRestartEmitOnce() = runTest {
        val a = FakeAnalytics()
        val vm = GameViewModel(repo(), a)
        vm.loaded()
        vm.showHint()
        vm.restart()
        assertEquals(listOf(mapOf<String, Any>("level_id" to "tutorial-1")), a.named("hint_used"))
        assertEquals(listOf(mapOf<String, Any>("level_id" to "tutorial-1")), a.named("level_restart"))
    }

    @Test
    fun completeEmitsOnceWithStatsAndNoAbandon() = runTest {
        val a = FakeAnalytics()
        var now = 0L
        val vm = GameViewModel(repo(), a) { now }
        vm.loaded()
        now = 12_500
        vm.showHint()
        val sol = solution.toList()
        vm.longPress(sol[0])
        vm.undo()
        sol.forEach { vm.longPress(it) }
        assertTrue(vm.state.value!!.solved)
        assertEquals(
            listOf(
                mapOf<String, Any>(
                    "level_id" to "tutorial-1", "seconds" to 12L, "hints_used" to 1, "undo_count" to 1,
                ),
            ),
            a.named("level_complete"),
        )
        vm.onClearedForTest()
        assertTrue(a.named("level_abandon").isEmpty())
    }

    @Test
    fun leavingUnclearedLevelEmitsAbandonOnce() = runTest {
        val a = FakeAnalytics()
        var now = 0L
        val vm = GameViewModel(repo(), a) { now }
        vm.loaded()
        now = 7_000
        vm.onClearedForTest()
        assertEquals(
            listOf(mapOf<String, Any>("level_id" to "tutorial-1", "seconds" to 7L)),
            a.named("level_abandon"),
        )
    }

    @Test
    fun restoringSavedGameDoesNotEmitLevelStart() = runTest {
        val first = GameViewModel(repo(), NoOpAnalytics)
        first.loaded()
        first.tap(Cell(0, 0))
        scopes.first().cancel()

        val a = FakeAnalytics()
        GameViewModel(repo(), a).loaded()
        assertTrue(a.named("level_start").isEmpty())
    }

    @Test
    fun inProgressGameIsRestoredAfterRestart() = runTest {
        val first = GameViewModel(repo(), NoOpAnalytics)
        first.loaded()
        first.tap(Cell(0, 0))
        first.longPress(Cell(2, 2))
        scopes.first().cancel() // simulate process death: release the DataStore file

        val second = GameViewModel(repo(), NoOpAnalytics)
        val s = second.loaded()
        assertEquals(CellState.NOTE, s.stateAt(Cell(0, 0)))
        assertEquals(CellState.MARKER, s.stateAt(Cell(2, 2)))
        assertTrue(s.canUndo)
    }
}
