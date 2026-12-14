package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameBoardSaveTest {
    private val level = Catalog.tutorial.first().level

    @Test
    fun encodeDecodeRoundTripKeepsStatesAndUndo() {
        val b = GameBoard(level)
        b.note(Cell(0, 0))
        b.place(Cell(1, 2))
        b.place(Cell(0, 0))
        val copy = GameBoard.decode(level, b.encode())!!
        assertEquals(b.encode(), copy.encode())
        assertEquals(CellState.MARKER, copy.stateAt(Cell(0, 0)))
        assertTrue(copy.undo())
        assertEquals(CellState.NOTE, copy.stateAt(Cell(0, 0)))
    }

    @Test
    fun emptyBoardRoundTrips() {
        val copy = GameBoard.decode(level, GameBoard(level).encode())!!
        assertFalse(copy.canUndo)
    }

    @Test
    fun badTextIsRejected() {
        assertNull(GameBoard.decode(level, ""))
        assertNull(GameBoard.decode(level, "...|"))
        assertNull(GameBoard.decode(level, ".".repeat(16) + "|99m"))
        assertNull(GameBoard.decode(level, "x".repeat(16) + "|"))
        assertNull(GameBoard.decode(level, ".".repeat(16) + "|zz"))
    }

    @Test
    fun hintPlacesSolutionCellOnEmptyBoard() {
        val solution = Solver.solve(level)!!
        val hint = GameBoard(level).hint()
        assertTrue(hint is Hint.Place)
        assertTrue(hint!!.cell in solution)
    }

    @Test
    fun hintFlagsWrongMarkerFirst() {
        val solution = Solver.solve(level)!!
        val wrong = (0 until level.size).flatMap { r -> (0 until level.size).map { c -> Cell(r, c) } }
            .first { it !in solution }
        val b = GameBoard(level)
        b.place(wrong)
        assertEquals(Hint.Remove(wrong), b.hint())
    }

    @Test
    fun noHintWhenSolved() {
        val b = GameBoard(level)
        Solver.solve(level)!!.forEach { b.place(it) }
        assertTrue(b.isSolved())
        assertNull(b.hint())
    }

    @Test
    fun catalogOrderAndNext() {
        assertEquals("tutorial-2", Catalog.nextId("tutorial-1"))
        assertEquals("easy-1", Catalog.nextId("tutorial-3"))
        assertNull(Catalog.nextId(Catalog.orderedIds.last()))
        assertNull(Catalog.nextId("nope"))
        assertNotNull(Catalog.byId(Catalog.orderedIds[3]))
    }
}
