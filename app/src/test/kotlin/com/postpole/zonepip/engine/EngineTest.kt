package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EngineTest {
    private val unique5 = LevelFormat.parse(
        """
        zonepip 1
        size 5
        ADDDD
        DDBDD
        DDDDC
        DDDEE
        DEEEE
        """.trimIndent(),
    )

    // Column stripes: several solutions, so not playable.
    private val stripes4 = LevelFormat.parse("zonepip 1\nsize 4\nABCD\nABCD\nABCD\nABCD")

    // Regions A and B are each disconnected.
    private val badRegions = LevelFormat.parse("zonepip 1\nsize 2\nAB\nBA")

    @Test fun format_roundTrips() {
        assertEquals(unique5, LevelFormat.parse(LevelFormat.serialize(unique5)))
    }

    @Test fun format_ignoresCommentsAndBlankLines() {
        val l = LevelFormat.parse("# hi\n\nzonepip 1\nsize 1\n\nA\n")
        assertEquals(1, l.size)
    }

    @Test fun format_rejectsBadInput() {
        listOf(
            "",
            "size 2\nAB\nBA",
            "zonepip 1\nsize 2\nAB",
            "zonepip 1\nsize 2\nAB\nBAA",
            "zonepip 1\nsize 2\nAB\nBC",
            "zonepip 1\nsize x\nAB\nBA",
            "zonepip 1\nsize 27",
        ).forEach {
            try {
                LevelFormat.parse(it)
                fail("should reject: $it")
            } catch (_: LevelParseException) {
            }
        }
    }

    @Test fun solver_countsSolutions() {
        assertEquals(1, Solver.countSolutions(LevelFormat.parse("zonepip 1\nsize 1\nA")))
        assertEquals(0, Solver.countSolutions(LevelFormat.parse("zonepip 1\nsize 2\nAB\nAB")))
        assertEquals(2, Solver.countSolutions(stripes4, limit = 2))
        assertTrue(Solver.countSolutions(stripes4, limit = 10) >= 2)
    }

    @Test fun solver_solutionIsValid() {
        val sol = Solver.solve(stripes4)
        assertNotNull(sol)
        assertTrue(LevelValidator.isSolved(stripes4, sol!!))
        assertNull(Solver.solve(LevelFormat.parse("zonepip 1\nsize 2\nAB\nAB")))
    }

    @Test fun uniqueLevel_isPlayable() {
        assertEquals(1, Solver.countSolutions(unique5, limit = 5))
        assertTrue(LevelValidator.isPlayable(unique5))
    }

    @Test fun nonUniqueLevel_isNotPlayable() {
        assertFalse(LevelValidator.isPlayable(stripes4))
    }

    @Test fun solutionOfAnyLevel_isAccepted_andBruteForceAgrees() {
        // Brute-force count over all column permutations must match the solver.
        var brute = 0
        fun perms(prefix: List<Int>, rest: List<Int>) {
            if (rest.isEmpty()) {
                val cells = prefix.mapIndexed { r, c -> Cell(r, c) }
                if (LevelValidator.isSolved(unique5, cells)) brute++
                return
            }
            for (c in rest) perms(prefix + c, rest - c)
        }
        perms(emptyList(), (0 until 5).toList())
        assertEquals(brute, Solver.countSolutions(unique5, limit = 100))
    }

    @Test fun structure_detectsDisconnectedAndMissingRegions() {
        assertFalse(LevelValidator.structureErrors(badRegions).isEmpty())
        assertTrue(LevelValidator.structureErrors(unique5).isEmpty())
        val missing = LevelFormat.parse("zonepip 1\nsize 2\nAA\nAA")
        assertFalse(LevelValidator.structureErrors(missing).isEmpty())
    }

    @Test fun conflicts_detectEachRule() {
        val l = stripes4
        assertTrue(LevelValidator.conflicts(l, listOf(Cell(0, 0), Cell(0, 2))).any { it is Conflict.Row })
        assertTrue(LevelValidator.conflicts(l, listOf(Cell(0, 0), Cell(2, 0))).any { it is Conflict.Column })
        assertTrue(LevelValidator.conflicts(l, listOf(Cell(0, 0), Cell(2, 0))).any { it is Conflict.Region })
        assertTrue(LevelValidator.conflicts(l, listOf(Cell(0, 0), Cell(1, 1))).any { it is Conflict.Touch })
        assertTrue(LevelValidator.conflicts(l, listOf(Cell(0, 0), Cell(2, 2))).isEmpty())
    }

    @Test fun touching_includesDiagonals() {
        assertTrue(touching(Cell(1, 1), Cell(2, 2)))
        assertTrue(touching(Cell(1, 1), Cell(1, 2)))
        assertFalse(touching(Cell(1, 1), Cell(3, 1)))
        assertFalse(touching(Cell(1, 1), Cell(1, 1)))
    }

    @Test fun board_placeNoteClearCycle() {
        val b = GameBoard(unique5)
        val c = Cell(0, 0)
        assertTrue(b.place(c))
        assertFalse(b.place(c))
        assertEquals(CellState.MARKER, b.stateAt(c))
        b.note(c)
        assertEquals(CellState.NOTE, b.stateAt(c))
        b.clear(c)
        b.cycle(c)
        assertEquals(CellState.NOTE, b.stateAt(c))
        b.cycle(c)
        assertEquals(CellState.MARKER, b.stateAt(c))
        b.cycle(c)
        assertEquals(CellState.EMPTY, b.stateAt(c))
    }

    @Test fun board_undoAndRestart() {
        val b = GameBoard(unique5)
        assertFalse(b.undo())
        b.place(Cell(0, 0))
        b.note(Cell(0, 0))
        b.place(Cell(2, 2))
        assertTrue(b.undo())
        assertEquals(CellState.EMPTY, b.stateAt(Cell(2, 2)))
        assertTrue(b.undo())
        assertEquals(CellState.MARKER, b.stateAt(Cell(0, 0)))
        b.restart()
        assertTrue(b.markers().isEmpty())
        assertFalse(b.canUndo)
    }

    @Test fun board_notesDoNotCountAsMarkers() {
        val b = GameBoard(unique5)
        val sol = Solver.solve(unique5)!!
        sol.forEach { b.place(it) }
        assertTrue(b.isSolved())
        b.note(sol.first())
        assertFalse(b.isSolved())
        b.undo()
        assertTrue(b.isSolved())
        assertTrue(b.conflicts().isEmpty())
    }
}
