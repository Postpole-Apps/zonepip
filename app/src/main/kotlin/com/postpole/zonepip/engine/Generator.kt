package com.postpole.zonepip.engine

import java.util.Random

/** Difficulty bands: grid size range plus the allowed deduction depth (see [Deduction]). */
enum class Difficulty(val minSize: Int, val maxSize: Int, val minDepth: Int, val maxDepth: Int) {
    EASY(5, 6, 1, 2),
    MEDIUM(7, 8, 2, 3),
    HARD(9, 10, 3, Deduction.NEEDS_SEARCH),
}

/** A generated, uniquely solvable level together with how it was made. */
class GeneratedLevel(val level: Level, val difficulty: Difficulty, val seed: Long, val depth: Int)

/**
 * Seeded level generator. The same difficulty and seed always give the same level
 * (it only uses [java.util.Random], whose sequence is specified).
 *
 * Method: plant a valid marker layout, grow one connected region around each marker, then
 * reshape region borders until the planted layout is the only solution.
 */
object Generator {
    private const val MAX_ATTEMPTS = 300
    private const val PACK_ROUNDS = 4
    private const val PACK_REPAIR_PER_CELL = 15
    private const val REPAIR_STEPS = 600
    private const val COUNT_LIMIT = 64

    private val STEPS = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)

    fun generate(difficulty: Difficulty, seed: Long): GeneratedLevel {
        val rnd = Random(seed * 31 + difficulty.ordinal)
        val size = difficulty.minSize + rnd.nextInt(difficulty.maxSize - difficulty.minSize + 1)
        repeat(MAX_ATTEMPTS) {
            val level = tryBuild(size, rnd) ?: return@repeat
            val depth = Deduction.depth(level)
            if (depth in difficulty.minDepth..difficulty.maxDepth) {
                return GeneratedLevel(level, difficulty, seed, depth)
            }
        }
        throw IllegalStateException("No $difficulty level found for seed $seed")
    }

    /**
     * A level of a Pro [pack] with the given [size]. Deterministic like [generate]. If a whole round of attempts
     * finds nothing in the band, the next round continues from the same random stream, so the
     * result is still a pure function of the pack and seed (level ids stay stable).
     */
    fun generate(pack: Pack, seed: Long, size: Int): Level {
        require(size in pack.minSize..pack.maxSize) { "size $size is outside $pack" }
        val rnd = Random(seed * 31 + 100 + pack.ordinal)
        // Big boards need a longer repair phase than the 600 steps that suit the free bands.
        val repairSteps = maxOf(REPAIR_STEPS, PACK_REPAIR_PER_CELL * size * size)
        repeat(PACK_ROUNDS * MAX_ATTEMPTS) {
            val level = tryBuild(size, rnd, repairSteps) ?: return@repeat
            if (Deduction.depth(level) in pack.minDepth..pack.maxDepth) return level
        }
        throw IllegalStateException("No $pack level found for seed $seed")
    }

    /** A uniquely solvable level of [size], ignoring difficulty depth. */
    fun generateUnique(size: Int, seed: Long): Level {
        val rnd = Random(seed)
        repeat(MAX_ATTEMPTS) {
            tryBuild(size, rnd)?.let { return it }
        }
        throw IllegalStateException("No unique level of size $size found for seed $seed")
    }

    private fun tryBuild(n: Int, rnd: Random, repairSteps: Int = REPAIR_STEPS): Level? {
        val markers = plantMarkers(n, rnd) ?: return null
        val regions = growRegions(n, markers, rnd)
        var level = Level(n, regions)
        var count = Solver.countSolutions(level, COUNT_LIMIT)
        var steps = 0
        val isMarker = BooleanArray(n * n).also { a -> markers.forEach { a[it.row * n + it.col] = true } }
        while (count > 1 && steps++ < repairSteps) {
            val cell = rnd.nextInt(n * n)
            if (isMarker[cell]) continue
            val (r, c) = cell / n to cell % n
            val step = STEPS[rnd.nextInt(STEPS.size)]
            val nr = r + step.first
            val nc = c + step.second
            if (nr !in 0 until n || nc !in 0 until n) continue
            val target = regions[nr * n + nc]
            if (target == regions[cell]) continue
            val old = regions[cell]
            regions[cell] = target
            val candidate = Level(n, regions)
            if (LevelValidator.structureErrors(candidate).isEmpty()) {
                val next = Solver.countSolutions(candidate, COUNT_LIMIT)
                if (next <= count) {
                    level = candidate
                    count = next
                    continue
                }
            }
            regions[cell] = old
        }
        return if (count == 1) level else null
    }

    /** Random marker layout: one per row and column, none touching. */
    private fun plantMarkers(n: Int, rnd: Random): List<Cell>? {
        val colOfRow = IntArray(n) { -1 }
        val used = BooleanArray(n)
        fun go(row: Int): Boolean {
            if (row == n) return true
            val order = (0 until n).shuffled(rnd)
            for (c in order) {
                if (used[c] || (row > 0 && kotlin.math.abs(colOfRow[row - 1] - c) <= 1)) continue
                used[c] = true
                colOfRow[row] = c
                if (go(row + 1)) return true
                used[c] = false
            }
            colOfRow[row] = -1
            return false
        }
        return if (go(0)) (0 until n).map { Cell(it, colOfRow[it]) } else null
    }

    /** Grow one connected region from each marker until every cell is owned. */
    private fun growRegions(n: Int, markers: List<Cell>, rnd: Random): IntArray {
        val owner = IntArray(n * n) { -1 }
        markers.shuffled(rnd).forEachIndexed { id, m -> owner[m.row * n + m.col] = id }
        var free = n * n - n
        while (free > 0) {
            val options = ArrayList<IntArray>()
            for (i in 0 until n * n) {
                if (owner[i] != -1) continue
                for ((dr, dc) in STEPS) {
                    val r = i / n + dr
                    val c = i % n + dc
                    if (r in 0 until n && c in 0 until n && owner[r * n + c] != -1) {
                        options += intArrayOf(i, owner[r * n + c])
                    }
                }
            }
            val pick = options[rnd.nextInt(options.size)]
            owner[pick[0]] = pick[1]
            free--
        }
        return owner
    }
}
