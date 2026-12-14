package com.postpole.zonepip.ui.game

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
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
