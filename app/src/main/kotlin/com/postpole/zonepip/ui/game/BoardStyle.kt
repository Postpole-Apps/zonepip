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
 * Colours: ten fills (Okabe-Ito-inspired hues, spread over lightness) cycled across regions; with
 * more than ten regions colours repeat, which is why every region ALSO gets its own pattern id.
 *   F0E442 56B4E9 E69F00 CC79A7 3FB68B F2F2F2 C8C8C8 E0794A 4A78B8 9A7B52
 *
 * Colour-vision check (BoardPaletteCvdTest): Machado 2009 protanopia/deuteranopia matrices at
 * severity 1.0, applied in linear RGB, converted to CIELAB (D65), CIE76 distance over all 45 pairs.
 * Minimum pairwise distance: normal vision 14.9, protanopia 11.8, deuteranopia 14.9. The test
 * requires >= 10 (a just-noticeable difference is about 2.3, so 10 is clearly separable for
 * adjacent fills). The first pastel palette scored 3.1 (protanopia) and 3.3 (deuteranopia) and was
 * replaced. Colour is still never the only cue: each region has a unique pattern (kind x density),
 * thick region borders are always drawn, and every cell has a text description with its region
 * letter. The "Patterns only" style removes colour entirely.
 */
object BoardPalette {
    /** Opaque 0xAARRGGBB values of the ten fill colours (also used by the CVD unit test). */
    val colors: List<Long> = listOf(
        0xFFF0E442, 0xFF56B4E9, 0xFFE69F00, 0xFFCC79A7, 0xFF3FB68B,
        0xFFF2F2F2, 0xFFC8C8C8, 0xFFE0794A, 0xFF4A78B8, 0xFF9A7B52,
    )
    private val COLORS = colors.map { Color(it) }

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
