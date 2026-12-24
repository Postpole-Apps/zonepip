package com.postpole.zonepip.ui.game

import androidx.compose.ui.graphics.Color
import com.postpole.zonepip.data.BoardTheme

/** Shape of the marker drawn in a cell. Shape is an extra cue on top of colour and patterns. */
enum class MarkerShape { CIRCLE, DIAMOND, SQUARE, TRIANGLE }

/** What a [BoardTheme] looks like: ten opaque 0xAARRGGBB fills (cycled over regions) and a marker shape. */
class ThemeLook(val colors: List<Long>, val marker: MarkerShape) {
    private val compose = colors.map { Color(it) }
    fun color(region: Int): Color = compose[region.coerceAtLeast(0) % compose.size]
}

private val CLASSIC_LOOK = ThemeLook(BoardPalette.colors, MarkerShape.CIRCLE)

// The three Pro colour sets were found with a seeded search that maximises the smallest pairwise
// CIE76 distance under normal, protanopia and deuteranopia vision (same maths as BoardPaletteCvdTest,
// which checks every theme). All three stay above 22; the classic set is 11.8. Colour is still never the
// only cue: regions also carry a pattern, thick borders and a text description.
private val DUSK_LOOK = ThemeLook(
    listOf(
        0xFF9A65FB, 0xFFBE9BFF, 0xFF8A8747, 0xFFCEDC86, 0xFF917CA7,
        0xFFF0CCFF, 0xFFA09D0A, 0xFFECEA56, 0xFFAA9991, 0xFFEAECD5,
    ),
    MarkerShape.DIAMOND,
)

private val TIDE_LOOK = ThemeLook(
    listOf(
        0xFF6D74FF, 0xFF7FA8FF, 0xFF0C984E, 0xFFA3D9FF, 0xFF318FAD,
        0xFF5EEE96, 0xFF2BAE1A, 0xFF7BFF69, 0xFF46AC97, 0xFF87FFE1,
    ),
    MarkerShape.SQUARE,
)

private val GROVE_LOOK = ThemeLook(
    listOf(
        0xFF698F47, 0xFFB2C866, 0xFF28947E, 0xFF95ECFF, 0xFF968E03,
        0xFFEEEA59, 0xFF3EABBF, 0xFFA7FFB0, 0xFF6AC491, 0xFF92FFDE,
    ),
    MarkerShape.TRIANGLE,
)

fun BoardTheme.look(): ThemeLook = when (this) {
    BoardTheme.CLASSIC -> CLASSIC_LOOK
    BoardTheme.DUSK -> DUSK_LOOK
    BoardTheme.TIDE -> TIDE_LOOK
    BoardTheme.GROVE -> GROVE_LOOK
}
