package com.postpole.zonepip.engine

/**
 * A human-style logic solver used to rate how deep the deductions go.
 *
 * Depth 1: a row, column or region has only one cell left (single).
 * Depth 2: one row/column/region confines another kind of unit (for example a region that
 *          lies inside a single row clears the rest of that row).
 * Depth 3: the same idea with groups of 2 or more units (k units confined to k others).
 * Depth [NEEDS_SEARCH]: logic alone gets stuck, so the player has to try and backtrack.
 */
object Deduction {
    const val NEEDS_SEARCH = 4

    /** Hardest technique needed to solve [level] by logic, or [NEEDS_SEARCH]. */
    fun depth(level: Level): Int {
        val n = level.size
        val total = n * n
        val cand = BooleanArray(total) { true }
        val placed = BooleanArray(total)
        var placedCount = 0
        // unitOf[type][cell]: type 0 = row, 1 = column, 2 = region
        val unitOf = arrayOf(
            IntArray(total) { it / n },
            IntArray(total) { it % n },
            IntArray(total) { level.regionOf(it / n, it % n) },
        )
        var maxDepth = 1

        fun place(i: Int) {
            placed[i] = true
            placedCount++
            val r = i / n
            val c = i % n
            for (j in 0 until total) {
                if (j == i) continue
                val jr = j / n
                val jc = j % n
                if (jr == r || jc == c || unitOf[2][j] == unitOf[2][i] ||
                    (kotlin.math.abs(jr - r) <= 1 && kotlin.math.abs(jc - c) <= 1)
                ) {
                    cand[j] = false
                }
            }
        }

        fun singles(): Boolean {
            for (t in 0..2) {
                for (u in 0 until n) {
                    var only = -1
                    var count = 0
                    for (i in 0 until total) {
                        if (unitOf[t][i] == u && cand[i]) {
                            count++
                            only = i
                        }
                    }
                    if (count == 1 && !placed[only]) {
                        place(only)
                        return true
                    }
                }
            }
            return false
        }

        /** Groups of [k] units of type [x] whose candidates sit in exactly [k] units of type [y]. */
        fun confine(k: Int): Boolean {
            var changed = false
            for (x in 0..2) {
                for (y in 0..2) {
                    if (x == y) continue
                    for (mask in 1 until (1 shl n)) {
                        if (Integer.bitCount(mask) != k) continue
                        var ys = 0
                        for (i in 0 until total) {
                            if (cand[i] && (mask shr unitOf[x][i]) and 1 == 1) ys = ys or (1 shl unitOf[y][i])
                        }
                        if (Integer.bitCount(ys) != k) continue
                        for (i in 0 until total) {
                            if (cand[i] && (ys shr unitOf[y][i]) and 1 == 1 && (mask shr unitOf[x][i]) and 1 == 0) {
                                cand[i] = false
                                changed = true
                            }
                        }
                    }
                }
            }
            return changed
        }

        while (placedCount < n) {
            if (singles()) continue
            var progressed = false
            for (k in 1..maxOf(1, n / 2)) {
                if (confine(k)) {
                    maxDepth = maxOf(maxDepth, if (k == 1) 2 else 3)
                    progressed = true
                    break
                }
            }
            if (!progressed) return NEEDS_SEARCH
            if ((0 until n).any { u -> (0 until total).none { unitOf[0][it] == u && cand[it] } }) {
                return NEEDS_SEARCH
            }
        }
        return maxDepth
    }
}
