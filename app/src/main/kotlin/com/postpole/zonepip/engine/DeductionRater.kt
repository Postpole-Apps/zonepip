package com.postpole.zonepip.engine

/**
 * Rates how deep the reasoning must go to solve a level without guessing.
 *
 * Techniques, cheapest first:
 * 1. Single: a row, column or region with one candidate cell left holds its marker there.
 * 2. Confinement: a region whose candidates all lie in one row (or column) clears the rest of that
 *    line, and a row/column whose candidates all lie in one region clears the rest of that region.
 * 3. Pairs: two regions confined to the same two rows (or columns) clear those lines elsewhere, and
 *    two rows (columns) confined to the same two regions clear those regions elsewhere.
 * 4. Guess: none of the above makes progress, so the player has to try a branch.
 */
object DeductionRater {
    const val SINGLE = 1
    const val CONFINEMENT = 2
    const val PAIRS = 3
    const val GUESS = 4

    /** Returns the hardest technique needed (1..4). Intended for levels that are already unique. */
    fun rate(level: Level): Int = Board(level).rate()

    private class Board(val level: Level) {
        val n = level.size
        val cand = Array(n) { BooleanArray(n) { true } }
        val placed = ArrayList<Cell>()

        fun rate(): Int {
            var hardest = SINGLE
            while (placed.size < n) {
                val used = when {
                    singles() -> SINGLE
                    confinement() -> CONFINEMENT
                    pairs() -> PAIRS
                    else -> return GUESS
                }
                if (used > hardest) hardest = used
            }
            return hardest
        }

        fun place(r: Int, c: Int) {
            placed += Cell(r, c)
            val reg = level.regionOf(r, c)
            for (i in 0 until n) for (j in 0 until n) {
                if (i == r || j == c || level.regionOf(i, j) == reg ||
                    (kotlin.math.abs(i - r) <= 1 && kotlin.math.abs(j - c) <= 1)
                ) cand[i][j] = false
            }
        }

        fun rowCells(r: Int) = (0 until n).filter { cand[r][it] }.map { Cell(r, it) }
        fun colCells(c: Int) = (0 until n).filter { cand[it][c] }.map { Cell(it, c) }
        fun regionCells(g: Int) = (0 until n * n).map { Cell(it / n, it % n) }
            .filter { cand[it.row][it.col] && level.regionOf(it) == g }

        /** Groups still needing a marker. Placed cells are cleared from [cand] so they are skipped. */
        fun rowDone(r: Int) = placed.any { it.row == r }
        fun colDone(c: Int) = placed.any { it.col == c }
        fun regionDone(g: Int) = placed.any { level.regionOf(it) == g }

        fun singles(): Boolean {
            for (r in 0 until n) if (!rowDone(r)) rowCells(r).singleOrNull()?.let { place(it.row, it.col); return true }
            for (c in 0 until n) if (!colDone(c)) colCells(c).singleOrNull()?.let { place(it.row, it.col); return true }
            for (g in 0 until n) if (!regionDone(g)) regionCells(g).singleOrNull()?.let { place(it.row, it.col); return true }
            return false
        }

        /** Candidate cells of each open group, as lists of cells. */
        private fun openRegions() = (0 until n).filter { !regionDone(it) }
        private fun openRows() = (0 until n).filter { !rowDone(it) }
        private fun openCols() = (0 until n).filter { !colDone(it) }

        fun confinement(): Boolean {
            var changed = false
            for (g in openRegions()) {
                val cells = regionCells(g)
                if (cells.isEmpty()) continue
                val rows = cells.map { it.row }.toSet()
                val cols = cells.map { it.col }.toSet()
                if (rows.size == 1) changed = eliminate { it.row == rows.first() && level.regionOf(it) != g } || changed
                if (cols.size == 1) changed = eliminate { it.col == cols.first() && level.regionOf(it) != g } || changed
            }
            for (r in openRows()) {
                val regs = rowCells(r).map { level.regionOf(it) }.toSet()
                if (regs.size == 1) changed = eliminate { level.regionOf(it) == regs.first() && it.row != r } || changed
            }
            for (c in openCols()) {
                val regs = colCells(c).map { level.regionOf(it) }.toSet()
                if (regs.size == 1) changed = eliminate { level.regionOf(it) == regs.first() && it.col != c } || changed
            }
            return changed
        }

        fun pairs(): Boolean {
            var changed = false
            val regions = openRegions()
            val rows = openRows()
            val cols = openCols()
            for (i in regions.indices) for (j in i + 1 until regions.size) {
                val a = regions[i]
                val b = regions[j]
                val cells = regionCells(a) + regionCells(b)
                val rs = cells.map { it.row }.toSet()
                val cs = cells.map { it.col }.toSet()
                if (rs.size == 2) changed = eliminate { it.row in rs && level.regionOf(it) != a && level.regionOf(it) != b } || changed
                if (cs.size == 2) changed = eliminate { it.col in cs && level.regionOf(it) != a && level.regionOf(it) != b } || changed
            }
            for (i in rows.indices) for (j in i + 1 until rows.size) {
                val cells = rowCells(rows[i]) + rowCells(rows[j])
                val gs = cells.map { level.regionOf(it) }.toSet()
                if (gs.size == 2) changed = eliminate { level.regionOf(it) in gs && it.row != rows[i] && it.row != rows[j] } || changed
            }
            for (i in cols.indices) for (j in i + 1 until cols.size) {
                val cells = colCells(cols[i]) + colCells(cols[j])
                val gs = cells.map { level.regionOf(it) }.toSet()
                if (gs.size == 2) changed = eliminate { level.regionOf(it) in gs && it.col != cols[i] && it.col != cols[j] } || changed
            }
            return changed
        }

        /** Removes every candidate matching [pred]; true if anything changed. */
        fun eliminate(pred: (Cell) -> Boolean): Boolean {
            var changed = false
            for (r in 0 until n) for (c in 0 until n) {
                if (cand[r][c] && pred(Cell(r, c))) {
                    cand[r][c] = false
                    changed = true
                }
            }
            return changed
        }
    }
}
