package com.postpole.zonepip.ui.game

import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardStyleTest {
    private val labels = CellLabels(
        template = "Row %1\$d, column %2\$d, region %3\$s, %4\$s",
        empty = "empty",
        note = "not-here note",
        marker = "marker",
        blocked = "blocked",
        conflict = ", clashes",
    )

    @Test
    fun description_coversEveryStateForN4() {
        assertEquals("Row 1, column 1, region A, empty", cellDescription(labels, 0, 0, 0, CellState.EMPTY))
        assertEquals("Row 3, column 4, region C, marker", cellDescription(labels, 2, 3, 2, CellState.MARKER))
        assertEquals("Row 2, column 2, region D, not-here note", cellDescription(labels, 1, 1, 3, CellState.NOTE))
        assertEquals("Row 4, column 1, region B, blocked", cellDescription(labels, 3, 0, 1, CellState.EMPTY, blocked = true))
        assertEquals("Row 1, column 2, region A, marker, clashes", cellDescription(labels, 0, 1, 0, CellState.MARKER, conflict = true))
    }

    @Test
    fun description_coversEveryStateForN26() {
        assertEquals("Row 26, column 26, region Z, empty", cellDescription(labels, 25, 25, 25, CellState.EMPTY))
        assertEquals("Row 1, column 26, region Z, marker", cellDescription(labels, 0, 25, 25, CellState.MARKER))
        assertEquals("Row 13, column 5, region M, not-here note", cellDescription(labels, 12, 4, 12, CellState.NOTE))
        assertEquals("Row 26, column 1, region A, blocked", cellDescription(labels, 25, 0, 0, CellState.EMPTY, blocked = true))
    }

    @Test
    fun regionLetters_runAToZ() {
        assertEquals("A", regionLetter(0))
        assertEquals("Z", regionLetter(25))
    }

    @Test
    fun palette_hasDistinctStylesAndPatternsForEverySupportedSize() {
        for (n in 1..Level.MAX_SIZE) {
            val styles = BoardPalette.stylesFor(n)
            assertEquals("styles for N=$n", n, styles.size)
            assertEquals("distinct pattern ids for N=$n", n, styles.map { it.pattern.id }.distinct().size)
            assertEquals("distinct styles for N=$n", n, styles.distinct().size)
        }
    }

    @Test
    fun palette_patternsAreVisuallyDistinct() {
        val looks = BoardPalette.patterns.map { it.kind to it.density }
        assertEquals(looks.size, looks.distinct().size)
        assertTrue(BoardPalette.patterns.size >= Level.MAX_SIZE)
    }

    @Test
    fun cellSizeRule() {
        assertEquals(48, minCellDp(9))
        assertEquals(36, minCellDp(10))
    }

    @Test
    fun completeRows_needsExactlyOneCleanMarker() {
        val e = CellState.EMPTY
        val m = CellState.MARKER
        val cells = listOf(m, e, e, e, m, m, e, e, e)
        assertEquals(setOf(0), completeRows(3, cells) { _, _ -> false })
        assertEquals(emptySet<Int>(), completeRows(3, cells) { r, _ -> r == 0 })
    }
}
