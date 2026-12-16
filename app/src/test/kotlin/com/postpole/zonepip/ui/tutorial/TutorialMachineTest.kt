package com.postpole.zonepip.ui.tutorial

import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Solver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialMachineTest {

    private fun TutorialMachine.play(action: TutorialAction): TutorialResult = when (action) {
        is TutorialAction.Place -> onCell(action.cell)
        is TutorialAction.Note -> onCell(action.cell)
        TutorialAction.Undo -> onUndo()
    }

    @Test
    fun stepCountIsThreeToFourOnSmallBoards() {
        assertTrue(TutorialSteps.all.size in 3..4)
        TutorialSteps.all.forEach { assertTrue(it.level.size in 4..5) }
    }

    @Test
    fun everyStepsExpectedMovesAreLegalOnItsBoard() {
        for (step in TutorialSteps.all) {
            val solution = Solver.solve(step.level)!!
            val board = GameBoard(step.level)
            step.prefill.forEach { assertTrue("prefill $it", board.place(it)) }
            for (action in step.actions) {
                when (action) {
                    is TutorialAction.Place -> {
                        assertTrue("place ${action.cell} is part of the solution", action.cell in solution)
                        assertTrue(board.place(action.cell))
                        assertTrue("no clash after ${action.cell}", board.conflicts().isEmpty())
                    }
                    is TutorialAction.Note -> {
                        assertTrue(board.note(action.cell))
                        assertTrue("a note must not be on a solution cell", action.cell !in solution)
                    }
                    TutorialAction.Undo -> assertTrue(board.undo())
                }
            }
        }
    }

    @Test
    fun correctMoveAdvancesAndIsCheckedByTheBoard() {
        val m = TutorialMachine()
        val first = m.step.actions.single() as TutorialAction.Place
        assertEquals(TutorialResult.StepDone, m.onCell(first.cell))
        assertEquals(1, m.stepIndex)
        // The first step's board is gone; the new one carries the prefilled marker from step 1.
        assertEquals(CellState.MARKER, m.board.stateAt(first.cell))
    }

    @Test
    fun wrongMovesAreIgnoredWithAHintAndNoPenalty() {
        val m = TutorialMachine()
        val target = (m.expected as TutorialAction.Place).cell
        val wrong = Cell(3, 3)
        assertEquals(TutorialResult.Wrong(TutorialHint.WRONG_CELL), m.onCell(wrong))
        assertEquals(TutorialResult.Wrong(TutorialHint.TAP_CELL), m.onUndo())
        assertEquals(0, m.stepIndex)
        assertTrue(m.board.markers().isEmpty())
        assertEquals(target, (m.expected as TutorialAction.Place).cell)
    }

    @Test
    fun tappingATouchingCellGivesTheBlockedHint() {
        val m = TutorialMachine()
        while (m.stepIndex < 2) m.play(m.expected!!)
        // Step 3 has a marker at (0,0); (1,1) touches it diagonally.
        assertEquals(TutorialResult.Wrong(TutorialHint.BLOCKED_CELL), m.onCell(Cell(1, 1)))
        assertTrue(Cell(1, 1) in m.blockedCells())
        assertEquals(2, m.stepIndex)
    }

    @Test
    fun undoStepNeedsTheNoteFirstAndRejectsCellTapsAfterwards() {
        val m = TutorialMachine()
        while (m.stepIndex < 3) m.play(m.expected!!)
        assertEquals(TutorialResult.Wrong(TutorialHint.TAP_CELL), m.onUndo())
        assertEquals(TutorialResult.Progress, m.play(m.expected!!))
        assertEquals(TutorialAction.Undo, m.expected)
        assertEquals(TutorialResult.Wrong(TutorialHint.USE_UNDO), m.onCell(Cell(0, 0)))
        assertFalse(m.finished)
        assertEquals(TutorialResult.Finished, m.onUndo())
        assertTrue(m.finished)
        assertNull(m.expected)
        assertEquals(TutorialResult.Ignored, m.onCell(Cell(0, 0)))
    }
}
