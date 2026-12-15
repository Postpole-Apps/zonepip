package com.postpole.zonepip.ui.game

import androidx.compose.ui.graphics.Color
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Level

/** How a region texture is drawn. [NONE] is a plain fill. */
enum class PatternKind { NONE, HORIZONTAL, VERTICAL, DIAGONAL, ANTI_DIAGONAL, DOTS, GRID, CROSSHATCH, RINGS }

/** [kind] drawn with [density] lines/dots per cell edge (higher = finer). */
data class Pattern(val id: Int, val kind: PatternKind, val density: Int)

/** Fill [color] plus [pattern] for one region. Two regions never share a pattern id. */
data class RegionStyle(val color: Color, val pattern: Pattern)

/**
 * Region palette.
 *
 * Colours: ten light tints (Material 100/200 family) cycled across regions; with more than ten
 * regions colours repeat, which is why every region ALSO gets its own pattern id.
 *   FFCDD2 BBDEFB C8E6C9 FFF9C4 E1BEE7 FFE0B2 B2EBF2 D7CCC8 F8BBD0 DCEDC8
 *
 * Colour-vision check: NOT yet verified by simulation. The pastel hues are close to each other
 * under deuteranopia/protanopia (pink/orange/yellow, blue/purple, green/lime), so the design does
 * not depend on colour: each region has a unique pattern (kind x density), thick region borders are
 * always drawn, and every cell has a text description with its region letter. The "Patterns only"
 * style removes colour entirely. TODO: run a Machado 2009 deuteranopia/protanopia simulation of
 * the values above and record the minimum pairwise CIELAB distance here.
 */
object BoardPalette {
    private val COLORS = listOf(
        Color(0xFFFFCDD2), Color(0xFFBBDEFB), Color(0xFFC8E6C9), Color(0xFFFFF9C4), Color(0xFFE1BEE7),
        Color(0xFFFFE0B2), Color(0xFFB2EBF2), Color(0xFFD7CCC8), Color(0xFFF8BBD0), Color(0xFFDCEDC8),
    )

    private val DENSITIES = listOf(3, 5, 7, 9)

    /** Plain fill first, then every non-plain kind at four densities: 1 + 8 * 4 = 33 patterns. */
    val patterns: List<Pattern> = buildList {
        add(Pattern(0, PatternKind.NONE, 0))
        PatternKind.entries.filter { it != PatternKind.NONE }.forEach { kind ->
            DENSITIES.forEach { d -> add(Pattern(size, kind, d)) }
        }
    }

    /** Styles for regions 0 until [Level.MAX_SIZE]; index = region id. */
    val styles: List<RegionStyle> = (0 until Level.MAX_SIZE).map { RegionStyle(COLORS[it % COLORS.size], patterns[it]) }

    /** Style for [region]; at least [count] distinct styles exist for every supported size. */
    fun styleFor(region: Int): RegionStyle = styles[region.coerceIn(0, styles.lastIndex)]

    fun stylesFor(count: Int): List<RegionStyle> = styles.take(count)
}

/** Region id 0.. as a letter: 0 -> "A", 25 -> "Z". */
fun regionLetter(region: Int): String = ('A' + region.coerceIn(0, 25)).toString()

/** Localised words used in cell descriptions. [template] takes row, column, region letter, state. */
data class CellLabels(
    val template: String,
    val empty: String,
    val note: String,
    val marker: String,
    val blocked: String,
    val conflict: String,
)

/**
 * Screen-reader text for one cell, e.g. "Row 3, column 5, region C, marker". [row] and [col] are
 * zero-based; [blocked] cells (ruled out by the game) read as blocked regardless of state.
 */
fun cellDescription(
    labels: CellLabels,
    row: Int,
    col: Int,
    region: Int,
    state: CellState,
    blocked: Boolean = false,
    conflict: Boolean = false,
): String {
    val stateText = when {
        blocked -> labels.blocked
        state == CellState.EMPTY -> labels.empty
        state == CellState.NOTE -> labels.note
        else -> labels.marker
    } + if (conflict) labels.conflict else ""
    return String.format(labels.template, row + 1, col + 1, regionLetter(region), stateText)
}

/** Rows that hold exactly one marker, none of them in conflict. */
fun completeRows(size: Int, cells: List<CellState>, conflicts: (Int, Int) -> Boolean): Set<Int> =
    (0 until size).filter { r ->
        val markers = (0 until size).filter { c -> cells[r * size + c] == CellState.MARKER }
        markers.size == 1 && !conflicts(r, markers.single())
    }.toSet()

/** Minimum cell edge: 48dp touch targets up to 9x9, never below 36dp on larger boards. */
fun minCellDp(size: Int): Int = if (size <= 9) 48 else 36
