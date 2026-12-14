package com.postpole.zonepip.engine

private data class Change(val cell: Cell, val before: CellState)

/** Mutable play state for one [Level]: place / note / clear, undo, restart. Pure Kotlin. */
class GameBoard(val level: Level) {
    private val states = Array(level.size * level.size) { CellState.EMPTY }
    private val history = ArrayList<Change>()

    val canUndo: Boolean get() = history.isNotEmpty()

    fun stateAt(cell: Cell): CellState = states[index(cell)]

    fun markers(): List<Cell> = cells().filter { stateAt(it) == CellState.MARKER }

    fun conflicts(): List<Conflict> = LevelValidator.conflicts(level, markers())

    fun isSolved(): Boolean = LevelValidator.isSolved(level, markers())

    /** Places a marker (replaces a note). Returns false if the cell already holds one. */
    fun place(cell: Cell): Boolean = set(cell, CellState.MARKER)

    /** Sets a "not here" note (replaces a marker). Returns false if already a note. */
    fun note(cell: Cell): Boolean = set(cell, CellState.NOTE)

    /** Clears the cell. Returns false if already empty. */
    fun clear(cell: Cell): Boolean = set(cell, CellState.EMPTY)

    /** Cycles EMPTY, NOTE, MARKER, EMPTY: the usual tap behaviour. */
    fun cycle(cell: Cell) {
        when (stateAt(cell)) {
            CellState.EMPTY -> note(cell)
            CellState.NOTE -> place(cell)
            CellState.MARKER -> clear(cell)
        }
    }

    fun undo(): Boolean {
        val last = history.removeLastOrNull() ?: return false
        states[index(last.cell)] = last.before
        return true
    }

    fun restart() {
        states.fill(CellState.EMPTY)
        history.clear()
    }

    /**
     * A hint for the current position, or null when there is nothing to suggest (solved, or the
     * level has no solution). A marker that is not part of the solution is flagged first.
     */
    fun hint(): Hint? {
        val solution = Solver.solve(level) ?: return null
        markers().firstOrNull { it !in solution }?.let { return Hint.Remove(it) }
        return solution.firstOrNull { stateAt(it) != CellState.MARKER }?.let { Hint.Place(it) }
    }

    /** Compact text form of the board and its undo history, for autosave. See [decode]. */
    fun encode(): String {
        val s = states.joinToString("") {
            when (it) {
                CellState.EMPTY -> "."
                CellState.NOTE -> "n"
                CellState.MARKER -> "m"
            }
        }
        val h = history.joinToString(",") { "${index(it.cell)}${it.before.code()}" }
        return "$s|$h"
    }

    private fun set(cell: Cell, new: CellState): Boolean {
        val i = index(cell)
        val old = states[i]
        if (old == new) return false
        states[i] = new
        history.add(Change(cell, old))
        return true
    }

    private fun index(cell: Cell): Int {
        require(cell.row in 0 until level.size && cell.col in 0 until level.size) { "cell out of range: $cell" }
        return cell.row * level.size + cell.col
    }

    private fun cells(): List<Cell> =
        (0 until level.size).flatMap { r -> (0 until level.size).map { c -> Cell(r, c) } }

    private fun restoreFrom(stateChars: String, changes: List<Change>) {
        stateChars.forEachIndexed { i, ch -> states[i] = stateOf(ch)!! }
        history.clear()
        history.addAll(changes)
    }

    companion object {
        private fun CellState.code(): Char = when (this) {
            CellState.EMPTY -> '.'
            CellState.NOTE -> 'n'
            CellState.MARKER -> 'm'
        }

        private fun stateOf(ch: Char): CellState? = when (ch) {
            '.' -> CellState.EMPTY
            'n' -> CellState.NOTE
            'm' -> CellState.MARKER
            else -> null
        }

        /** Rebuilds a board from [encode] output, or returns null if [text] doesn't fit [level]. */
        fun decode(level: Level, text: String): GameBoard? {
            val parts = text.split("|")
            if (parts.size != 2) return null
            val n = level.size * level.size
            if (parts[0].length != n || parts[0].any { stateOf(it) == null }) return null
            val changes = ArrayList<Change>()
            if (parts[1].isNotEmpty()) {
                for (entry in parts[1].split(",")) {
                    if (entry.length < 2) return null
                    val i = entry.dropLast(1).toIntOrNull() ?: return null
                    val before = stateOf(entry.last()) ?: return null
                    if (i !in 0 until n) return null
                    changes += Change(Cell(i / level.size, i % level.size), before)
                }
            }
            return GameBoard(level).also { it.restoreFrom(parts[0], changes) }
        }
    }
}

/** A suggestion from [GameBoard.hint]. */
sealed interface Hint {
    val cell: Cell

    /** A marker belongs here. */
    data class Place(override val cell: Cell) : Hint

    /** The marker here is not part of the solution. */
    data class Remove(override val cell: Cell) : Hint
}
