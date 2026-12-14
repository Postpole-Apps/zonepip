package com.postpole.zonepip.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.analytics.AnalyticsParams
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.CatalogLevel
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Conflict
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Hint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Everything the board UI needs for one frame. */
data class GameUiState(
    val levelId: String,
    val title: String,
    val size: Int,
    /** Region id per cell, row-major. */
    val regions: List<Int>,
    /** Cell state per cell, row-major. */
    val cells: List<CellState>,
    /** Markers that break a rule right now. */
    val conflictCells: Set<Cell>,
    val canUndo: Boolean,
    val solved: Boolean,
    val hint: Hint?,
    val hasNext: Boolean,
) {
    fun stateAt(cell: Cell): CellState = cells[cell.row * size + cell.col]
    fun regionAt(cell: Cell): Int = regions[cell.row * size + cell.col]
}

@HiltViewModel
class GameViewModel @Inject constructor(
    private val repo: GameRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private val _state = MutableStateFlow<GameUiState?>(null)

    /** Null while the level is loading. */
    val state: StateFlow<GameUiState?> = _state

    private var board: GameBoard? = null
    private var current: CatalogLevel? = null
    private var hint: Hint? = null

    init {
        viewModelScope.launch {
            val saved = repo.current()
            val done = repo.completedLevels.first()
            val id = saved?.levelId?.takeIf { it in Catalog.orderedIds }
                ?: Catalog.orderedIds.firstOrNull { it !in done }
                ?: Catalog.orderedIds.first()
            open(id, if (id == saved?.levelId) saved.board else null)
        }
    }

    private suspend fun open(id: String, encodedBoard: String?) {
        val level = withContext(Dispatchers.Default) { Catalog.byId(id) } ?: return
        val restored = encodedBoard?.let { GameBoard.decode(level.level, it) }?.takeUnless { it.isSolved() }
        current = level
        board = restored ?: GameBoard(level.level)
        hint = null
        repo.setCurrent(id)
        publish()
    }

    /** Tap: cycles empty, "not here" note, marker, empty. */
    fun tap(cell: Cell) = act { it.cycle(cell) }

    /** Long press: place a marker directly, or clear it if one is already there. */
    fun longPress(cell: Cell) = act {
        if (it.stateAt(cell) == CellState.MARKER) it.clear(cell) else it.place(cell)
    }

    fun undo() = act { it.undo() }

    fun restart() = act {
        it.restart()
        true
    }

    /** Shows a hint on the board; the next action removes it. */
    fun showHint() {
        val b = board ?: return
        if (_state.value?.solved == true) return
        hint = b.hint()
        publish()
    }

    fun nextLevel() {
        val id = current?.id?.let(Catalog::nextId) ?: return
        viewModelScope.launch { open(id, null) }
    }

    private fun act(action: (GameBoard) -> Boolean) {
        val b = board ?: return
        if (_state.value?.solved == true) return
        action(b)
        hint = null
        publish()
        val level = current ?: return
        viewModelScope.launch {
            if (b.isSolved()) {
                repo.markCompleted(level.id)
                analytics.logEvent(AnalyticsEvents.LEVEL_COMPLETE, mapOf(AnalyticsParams.LEVEL_ID to level.id))
            } else {
                repo.saveBoard(level.id, b.encode())
            }
        }
    }

    private fun publish() {
        val b = board ?: return
        val level = current ?: return
        val n = b.level.size
        val conflicts = b.conflicts().flatMap {
            when (it) {
                is Conflict.Row -> it.cells
                is Conflict.Column -> it.cells
                is Conflict.Region -> it.cells
                is Conflict.Touch -> listOf(it.a, it.b)
            }
        }.toSet()
        _state.value = GameUiState(
            levelId = level.id,
            title = level.title,
            size = n,
            regions = (0 until n * n).map { b.level.regionOf(it / n, it % n) },
            cells = (0 until n * n).map { b.stateAt(Cell(it / n, it % n)) },
            conflictCells = conflicts,
            canUndo = b.canUndo,
            solved = b.isSolved(),
            hint = hint,
            hasNext = Catalog.nextId(level.id) != null,
        )
    }
}
