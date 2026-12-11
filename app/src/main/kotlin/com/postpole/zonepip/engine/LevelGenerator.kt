package com.postpole.zonepip.engine

/** Difficulty bands: grid sizes plus the range of deduction depth (see [DeductionRater]). */
enum class Difficulty(val sizes: IntRange, val depths: IntRange) {
    EASY(5..6, DeductionRater.SINGLE..DeductionRater.CONFINEMENT),
    MEDIUM(7..8, DeductionRater.CONFINEMENT..DeductionRater.PAIRS),
    HARD(9..10, DeductionRater.PAIRS..DeductionRater.GUESS),
}

class GeneratedLevel(val level: Level, val solution: List<Cell>, val depth: Int, val seed: Long)

class GenerationException(message: String) : Exception(message)

/** Builds levels with exactly one solution. The same difficulty and seed always give the same level. */
object LevelGenerator {
    private const val MAX_ATTEMPTS = 5_000

    fun generate(difficulty: Difficulty, seed: Long): GeneratedLevel {
        val rng = SeededRandom(seed xor (difficulty.ordinal.toLong() shl 56))
        val sizes = difficulty.sizes.toList()
        val size = sizes[rng.nextInt(sizes.size)]
        repeat(MAX_ATTEMPTS) {
            val candidate = tryBuild(size, rng) ?: return@repeat
            val depth = DeductionRater.rate(candidate.first)
            if (depth in difficulty.depths) {
                return GeneratedLevel(candidate.first, candidate.second, depth, seed)
            }
        }
        throw GenerationException("No $difficulty level found for seed $seed")
    }

    /** One random attempt: a random solution, regions grown around it, kept only when unique. */
    internal fun tryBuild(size: Int, rng: SeededRandom): Pair<Level, List<Cell>>? {
        val solution = randomSolution(size, rng) ?: return null
        val regions = IntArray(size * size) { -1 }
        val frontier = Array(size) { ArrayList<Int>() }
        fun claim(region: Int, idx: Int) {
            regions[idx] = region
            val r = idx / size
            val c = idx % size
            if (r > 0) frontier[region] += idx - size
            if (r < size - 1) frontier[region] += idx + size
            if (c > 0) frontier[region] += idx - 1
            if (c < size - 1) frontier[region] += idx + 1
        }
        solution.forEachIndexed { g, cell -> claim(g, cell.row * size + cell.col) }
        var left = size * size - size
        while (left > 0) {
            val g = rng.nextInt(size)
            val f = frontier[g]
            if (f.isEmpty()) continue
            val pick = rng.nextInt(f.size)
            val idx = f[pick]
            f[pick] = f[f.size - 1]
            f.removeAt(f.size - 1)
            if (regions[idx] != -1) continue
            claim(g, idx)
            left--
        }
        // Repair: while another solution exists, move one of its cells into a neighbouring region.
        val planted = IntArray(size) { solution[it].col }
        repeat(REPAIR_STEPS) {
            val level = Level(size, regions)
            val found = findSolutions(level, 2)
            if (found.size == 1) return level to solution
            val other = found.first { !it.contentEquals(planted) }
            val moves = ArrayList<Pair<Int, Int>>()
            for (r in 0 until size) {
                if (other[r] == planted[r]) continue
                val idx = r * size + other[r]
                for (nb in intArrayOf(idx - size, idx + size, idx - 1, idx + 1)) {
                    val adjacent = nb in 0 until size * size &&
                        (nb / size == r || nb % size == idx % size)
                    if (adjacent && regions[nb] != regions[idx]) moves += idx to regions[nb]
                }
            }
            rng.shuffle(moves)
            for ((idx, newRegion) in moves) {
                val old = regions[idx]
                regions[idx] = newRegion
                if (LevelValidator.structureErrors(Level(size, regions)).isEmpty()) return@repeat
                regions[idx] = old
            }
            return null
        }
        return null
    }

    private const val REPAIR_STEPS = 400

    private fun randomSolution(size: Int, rng: SeededRandom): List<Cell>? {
        val colOfRow = IntArray(size) { -1 }
        val used = BooleanArray(size)
        fun go(row: Int): Boolean {
            if (row == size) return true
            val cols = (0 until size).toMutableList()
            rng.shuffle(cols)
            for (c in cols) {
                if (used[c] || (row > 0 && kotlin.math.abs(colOfRow[row - 1] - c) <= 1)) continue
                used[c] = true
                colOfRow[row] = c
                if (go(row + 1)) return true
                used[c] = false
            }
            return false
        }
        return if (go(0)) List(size) { Cell(it, colOfRow[it]) } else null
    }
}

/** Finds up to [limit] solutions, each as the column of every row. */
internal fun findSolutions(level: Level, limit: Int): List<IntArray> {
    val n = level.size
    val colUsed = BooleanArray(n)
    val regionUsed = BooleanArray(n)
    val cols = IntArray(n) { -1 }
    val out = ArrayList<IntArray>()
    fun go(row: Int) {
        if (out.size >= limit) return
        if (row == n) {
            out += cols.copyOf()
            return
        }
        for (c in 0 until n) {
            val reg = level.regionOf(row, c)
            if (colUsed[c] || regionUsed[reg]) continue
            if (row > 0 && kotlin.math.abs(cols[row - 1] - c) <= 1) continue
            colUsed[c] = true
            regionUsed[reg] = true
            cols[row] = c
            go(row + 1)
            colUsed[c] = false
            regionUsed[reg] = false
            cols[row] = -1
        }
    }
    go(0)
    return out
}
