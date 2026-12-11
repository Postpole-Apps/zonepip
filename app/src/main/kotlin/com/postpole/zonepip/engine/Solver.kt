package com.postpole.zonepip.engine

/** Counts and finds solutions by row-by-row backtracking. */
object Solver {
    /** Counts solutions, stopping early at [limit] (use 2 to test uniqueness). */
    fun countSolutions(level: Level, limit: Int = 2): Int {
        require(limit >= 1)
        return search(level, limit, null)
    }

    /** Returns one solution (one marker per row) or null. */
    fun solve(level: Level): List<Cell>? {
        val out = ArrayList<Cell>()
        return if (search(level, 1, out) > 0) out else null
    }

    fun hasUniqueSolution(level: Level): Boolean = countSolutions(level, 2) == 1

    private fun search(level: Level, limit: Int, firstOut: MutableList<Cell>?): Int {
        val n = level.size
        val colUsed = BooleanArray(n)
        val regionUsed = BooleanArray(n)
        val colOfRow = IntArray(n) { -1 }
        var count = 0

        fun go(row: Int) {
            if (count >= limit) return
            if (row == n) {
                if (count == 0 && firstOut != null) {
                    for (r in 0 until n) firstOut.add(Cell(r, colOfRow[r]))
                }
                count++
                return
            }
            for (c in 0 until n) {
                val reg = level.regionOf(row, c)
                if (colUsed[c] || regionUsed[reg]) continue
                if (row > 0 && kotlin.math.abs(colOfRow[row - 1] - c) <= 1) continue
                colUsed[c] = true
                regionUsed[reg] = true
                colOfRow[row] = c
                go(row + 1)
                colUsed[c] = false
                regionUsed[reg] = false
                colOfRow[row] = -1
                if (count >= limit) return
            }
        }
        go(0)
        return count
    }
}
