package com.postpole.zonepip.engine

/** A rule violation among placed markers. */
sealed interface Conflict {
    data class Row(val row: Int, val cells: List<Cell>) : Conflict
    data class Column(val col: Int, val cells: List<Cell>) : Conflict
    data class Region(val region: Int, val cells: List<Cell>) : Conflict
    data class Touch(val a: Cell, val b: Cell) : Conflict
}

object LevelValidator {
    private val STEPS = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)

    /** Structural problems (empty = well-formed): every region 0 until size is used and connected. */
    fun structureErrors(level: Level): List<String> {
        val n = level.size
        val errors = ArrayList<String>()
        for (region in 0 until n) {
            val cells = (0 until n * n).filter { level.regionOf(it / n, it % n) == region }
            if (cells.isEmpty()) {
                errors += "Region $region has no cells"
                continue
            }
            val seen = HashSet<Int>()
            val stack = ArrayDeque<Int>()
            stack.add(cells.first())
            seen.add(cells.first())
            while (stack.isNotEmpty()) {
                val cur = stack.removeLast()
                for ((dr, dc) in STEPS) {
                    val nr = cur / n + dr
                    val nc = cur % n + dc
                    if (nr !in 0 until n || nc !in 0 until n) continue
                    if (level.regionOf(nr, nc) == region && seen.add(nr * n + nc)) stack.add(nr * n + nc)
                }
            }
            if (seen.size != cells.size) errors += "Region $region is not connected"
        }
        return errors
    }

    /** Playable = well-formed and exactly one solution. */
    fun isPlayable(level: Level): Boolean =
        structureErrors(level).isEmpty() && Solver.hasUniqueSolution(level)

    /** Rule violations among the given markers. */
    fun conflicts(level: Level, markers: Collection<Cell>): List<Conflict> {
        val list = markers.distinct()
        val out = ArrayList<Conflict>()
        list.groupBy { it.row }.filterValues { it.size > 1 }.forEach { (k, v) -> out += Conflict.Row(k, v) }
        list.groupBy { it.col }.filterValues { it.size > 1 }.forEach { (k, v) -> out += Conflict.Column(k, v) }
        list.groupBy { level.regionOf(it) }.filterValues { it.size > 1 }
            .forEach { (k, v) -> out += Conflict.Region(k, v) }
        for (i in list.indices) {
            for (j in i + 1 until list.size) {
                if (touching(list[i], list[j])) out += Conflict.Touch(list[i], list[j])
            }
        }
        return out
    }

    /** Solved = one marker per row/column/region and none touching. */
    fun isSolved(level: Level, markers: Collection<Cell>): Boolean {
        val list = markers.distinct()
        return list.size == level.size && conflicts(level, list).isEmpty()
    }
}
