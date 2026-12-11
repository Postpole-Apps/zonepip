package com.postpole.zonepip.engine

/** A board position. */
data class Cell(val row: Int, val col: Int)

/** What the player has put on a cell. */
enum class CellState { EMPTY, NOTE, MARKER }

/**
 * A level: an N x N grid where the region map holds a region id (0 until size) per cell, row-major.
 * Structure (N regions, each connected) is checked by [LevelValidator.structureErrors].
 */
class Level(val size: Int, regions: IntArray) {
    private val regionIds: IntArray = regions.copyOf()

    init {
        require(size in 1..MAX_SIZE) { "size must be 1..$MAX_SIZE" }
        require(regionIds.size == size * size) { "region map must have size*size cells" }
        require(regionIds.all { it in 0 until size }) { "region ids must be in 0 until size" }
    }

    fun regionOf(row: Int, col: Int): Int = regionIds[row * size + col]
    fun regionOf(cell: Cell): Int = regionOf(cell.row, cell.col)
    fun regionMap(): IntArray = regionIds.copyOf()

    override fun equals(other: Any?): Boolean =
        other is Level && other.size == size && other.regionIds.contentEquals(regionIds)

    override fun hashCode(): Int = 31 * size + regionIds.contentHashCode()

    companion object {
        const val MAX_SIZE = 26
    }
}

/** True when two distinct cells touch, including diagonally. */
fun touching(a: Cell, b: Cell): Boolean =
    a != b && kotlin.math.abs(a.row - b.row) <= 1 && kotlin.math.abs(a.col - b.col) <= 1
