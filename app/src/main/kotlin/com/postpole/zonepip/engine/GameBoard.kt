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
}
