package com.postpole.zonepip.ui.tutorial

import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Level
import com.postpole.zonepip.engine.touching

/** One thing the player must do in a step. */
sealed interface TutorialAction {
    data class Place(val cell: Cell) : TutorialAction
    data class Note(val cell: Cell) : TutorialAction
    data object Undo : TutorialAction
}

/** A tutorial step: a board (a catalog tutorial level plus markers already in place) and the actions to do. */
class TutorialStep(
    val levelId: String,
    val prefill: List<Cell>,
    val actions: List<TutorialAction>,
    val instruction: Int,
    /** What the player just achieved, shown once the step is done. */
    val result: Int,
) {
    val level: Level get() = Catalog.byId(levelId)!!.level
}

/** Why a tap was not the highlighted move; the UI maps this to a hint line. */
enum class TutorialHint { WRONG_CELL, BLOCKED_CELL, USE_UNDO, TAP_CELL }

sealed interface TutorialResult {
    /** The highlighted move was made and the step needs more. */
    data object Progress : TutorialResult
    data object StepDone : TutorialResult
    data object Finished : TutorialResult
    data class Wrong(val hint: TutorialHint) : TutorialResult
    /** Nothing happened (the tutorial is already finished). */
    data object Ignored : TutorialResult
}

/**
 * Pure state machine for the tutorial. Every accepted move is applied to a real [GameBoard], so
 * the engine decides legality; a step advances only when the player makes the highlighted move.
 * Wrong moves change nothing: no penalty, lives or timer.
 */
class TutorialMachine(val steps: List<TutorialStep> = TutorialSteps.all) {
    var stepIndex = 0
        private set
    var finished = false
        private set

    /** Result text of the step completed last, or null. */
    var lastResult: Int? = null
        private set
    var board: GameBoard = newBoard(steps.first())
        private set
    private var actionIndex = 0

    val step: TutorialStep get() = steps[stepIndex]

    /** The move the player should make now, or null when finished. */
    val expected: TutorialAction? get() = if (finished) null else step.actions[actionIndex]

    /** Cells that touch a marker (diagonals included) and so cannot hold one. */
    fun blockedCells(): Set<Cell> {
        val markers = board.markers()
        val n = board.level.size
        return buildSet {
            for (r in 0 until n) for (c in 0 until n) {
                val cell = Cell(r, c)
                if (markers.any { touching(it, cell) }) add(cell)
            }
        }
    }

    fun onCell(cell: Cell): TutorialResult {
        val action = expected ?: return TutorialResult.Ignored
        return when (action) {
            is TutorialAction.Place ->
                if (cell == action.cell && board.place(cell)) accept() else wrongCell(cell)
            is TutorialAction.Note ->
                if (cell == action.cell && board.note(cell)) accept() else wrongCell(cell)
            TutorialAction.Undo -> TutorialResult.Wrong(TutorialHint.USE_UNDO)
        }
    }

    fun onUndo(): TutorialResult {
        val action = expected ?: return TutorialResult.Ignored
        return if (action == TutorialAction.Undo && board.undo()) accept() else TutorialResult.Wrong(TutorialHint.TAP_CELL)
    }

    private fun wrongCell(cell: Cell): TutorialResult =
        TutorialResult.Wrong(
            if (board.markers().any { touching(it, cell) }) TutorialHint.BLOCKED_CELL else TutorialHint.WRONG_CELL,
        )

    private fun accept(): TutorialResult {
        actionIndex++
        if (actionIndex < step.actions.size) return TutorialResult.Progress
        lastResult = step.result
        if (stepIndex == steps.lastIndex) {
            finished = true
            return TutorialResult.Finished
        }
        stepIndex++
        actionIndex = 0
        board = newBoard(step)
        return TutorialResult.StepDone
    }

    private fun newBoard(step: TutorialStep): GameBoard =
        GameBoard(step.level).also { b -> step.prefill.forEach { b.place(it) } }
}
