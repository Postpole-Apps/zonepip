package com.postpole.zonepip.ui.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.R
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.analytics.AnalyticsParams
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.ui.game.GameUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Everything the tutorial screen shows. */
data class TutorialUiState(
    val stepIndex: Int,
    val stepCount: Int,
    val instruction: Int,
    /** What the previous step achieved, or null on the first step. */
    val previousResult: Int?,
    /** Hint after a wrong move; cleared by the next correct move. */
    val hint: TutorialHint?,
    val board: GameUiState,
    val blocked: Set<Cell>,
    /** Cell to highlight, or null when the highlighted move is the Undo button. */
    val target: Cell?,
    val expectsUndo: Boolean,
    val rowsDone: Int,
    val columnsDone: Int,
    val regionsDone: Int,
    val finished: Boolean,
)

@HiltViewModel
class TutorialViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val analytics: Analytics,
) : ViewModel() {
    private var machine = TutorialMachine()
    private var hint: TutorialHint? = null

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<TutorialUiState> = _state

    /** Begins (or restarts, for a replay) the tutorial from step one. */
    fun start() {
        machine = TutorialMachine()
        hint = null
        _state.value = snapshot()
        analytics.logEvent(AnalyticsEvents.TUTORIAL_START)
        logStep()
    }

    fun onCell(cell: Cell) = handle(machine.onCell(cell))

    fun onUndo() = handle(machine.onUndo())

    /** Skip: marks the tutorial done. */
    fun skip() {
        analytics.logEvent(AnalyticsEvents.TUTORIAL_SKIP, mapOf(AnalyticsParams.STEP_INDEX to machine.stepIndex))
        markDone()
    }

    private fun handle(result: TutorialResult) {
        hint = (result as? TutorialResult.Wrong)?.hint
        when (result) {
            TutorialResult.StepDone -> logStep()
            TutorialResult.Finished -> {
                analytics.logEvent(AnalyticsEvents.TUTORIAL_COMPLETE)
                markDone()
            }
            else -> Unit
        }
        _state.value = snapshot()
    }

    private fun logStep() {
        analytics.logEvent(AnalyticsEvents.TUTORIAL_STEP, mapOf(AnalyticsParams.STEP_INDEX to machine.stepIndex))
    }

    private fun markDone() {
        viewModelScope.launch { settings.setTutorialDone(true) }
    }

    private fun snapshot(): TutorialUiState = machine.toUiState(hint)
}

/** The screen state for the machine's current position, with an optional wrong-move [hint]. */
internal fun TutorialMachine.toUiState(hint: TutorialHint? = null): TutorialUiState {
    val m = this
    val board = m.board
        val level = board.level
        val n = level.size
        val markers = board.markers()
        val expected = m.expected
        val target = when (expected) {
            is TutorialAction.Place -> expected.cell
            is TutorialAction.Note -> expected.cell
            else -> null
        }
        val game = GameUiState(
            levelId = "tutorial-step-${m.stepIndex}",
            title = "",
            size = n,
            regions = (0 until n * n).map { level.regionOf(it / n, it % n) },
            cells = (0 until n * n).map { board.stateAt(Cell(it / n, it % n)) },
            conflictCells = emptySet(),
            canUndo = board.canUndo,
            solved = false,
            hint = null,
            hasNext = false,
        )
        val instruction = if (expected == TutorialAction.Undo) R.string.tutorial_step4_undo else m.step.instruction
        return TutorialUiState(
            stepIndex = m.stepIndex,
            stepCount = m.steps.size,
            instruction = instruction,
            previousResult = m.lastResult,
            hint = hint,
            board = game,
            blocked = m.blockedCells(),
            target = target,
            expectsUndo = expected == TutorialAction.Undo,
            rowsDone = markers.groupBy { it.row }.count { it.value.size == 1 },
            columnsDone = markers.groupBy { it.col }.count { it.value.size == 1 },
            regionsDone = markers.groupBy { level.regionOf(it) }.count { it.value.size == 1 },
            finished = m.finished,
        )
}
