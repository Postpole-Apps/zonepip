package com.postpole.zonepip.ui.game

import com.postpole.zonepip.data.BoardTheme
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Colour-vision-deficiency check of [BoardPalette.colors]: Machado 2009 (severity 1.0) matrices
 * applied in linear RGB, then CIELAB (D65), then pairwise CIE76 distance.
 */
class BoardPaletteCvdTest {
    private val protanopia = arrayOf(
        doubleArrayOf(0.152286, 1.052583, -0.204868),
        doubleArrayOf(0.114503, 0.786281, 0.099216),
        doubleArrayOf(-0.003882, -0.048116, 1.051998),
    )
    private val deuteranopia = arrayOf(
        doubleArrayOf(0.367322, 0.860646, -0.227968),
        doubleArrayOf(0.280085, 0.672501, 0.047413),
        doubleArrayOf(-0.011820, 0.042940, 0.968881),
    )
    private val normal = arrayOf(
        doubleArrayOf(1.0, 0.0, 0.0),
        doubleArrayOf(0.0, 1.0, 0.0),
        doubleArrayOf(0.0, 0.0, 1.0),
    )

    private fun linear(c: Int): Double {
        val s = c / 255.0
        return if (s <= 0.04045) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun lab(argb: Long, m: Array<DoubleArray>): DoubleArray {
        val rgb = doubleArrayOf(
            linear(((argb shr 16) and 0xFF).toInt()),
            linear(((argb shr 8) and 0xFF).toInt()),
            linear((argb and 0xFF).toInt()),
        )
        val s = DoubleArray(3) { i -> (m[i][0] * rgb[0] + m[i][1] * rgb[1] + m[i][2] * rgb[2]).coerceIn(0.0, 1.0) }
        val x = 0.4124564 * s[0] + 0.3575761 * s[1] + 0.1804375 * s[2]
        val y = 0.2126729 * s[0] + 0.7151522 * s[1] + 0.0721750 * s[2]
        val z = 0.0193339 * s[0] + 0.1191920 * s[1] + 0.9503041 * s[2]
        fun f(t: Double) = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16) / 116
        val fx = f(x / 0.95047)
        val fy = f(y)
        val fz = f(z / 1.08883)
        return doubleArrayOf(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    private fun minDistance(colors: List<Long>, m: Array<DoubleArray>): Triple<Double, Int, Int> {
        val labs = colors.map { lab(it, m) }
        var best = Triple(Double.MAX_VALUE, -1, -1)
        for (i in labs.indices) for (j in i + 1 until labs.size) {
            val d = sqrt((0..2).sumOf { (labs[i][it] - labs[j][it]).pow(2) })
            if (d < best.first) best = Triple(d, i, j)
        }
        return best
    }

    @Test
    fun paletteStaysDistinguishableUnderColourVisionDeficiency() = assertDistinguishable("classic", BoardPalette.colors)

    /** Every board theme (including the Pro ones) must meet the same colour-vision bar. */
    @Test
    fun everyThemeStaysDistinguishableUnderColourVisionDeficiency() {
        BoardTheme.entries.forEach { assertDistinguishable(it.name, it.look().colors) }
    }

    @Test
    fun themesAreOriginalColourSetsWithTheirOwnMarkerShape() {
        val looks = BoardTheme.entries.map { it.look() }
        assertTrue(looks.all { it.colors.size == 10 && it.colors.toSet().size == 10 })
        assertTrue("colour sets differ", looks.map { it.colors.toSet() }.toSet().size == looks.size)
        assertTrue("marker shapes differ", looks.map { it.marker }.toSet().size == looks.size)
    }

    private fun assertDistinguishable(name: String, colors: List<Long>) {
        val results = mapOf("normal" to normal, "protanopia" to protanopia, "deuteranopia" to deuteranopia)
            .mapValues { minDistance(colors, it.value) }
        val report = results.entries.joinToString("; ") {
            "${it.key}: min dE76=%.1f (colours %d and %d)".format(it.value.first, it.value.second, it.value.third)
        }
        println("CVD report $name: $report")
        results.forEach { (mode, r) ->
            assertTrue("$name $mode too close: $report", r.first >= MIN_DELTA_E)
        }
    }

    private companion object {
        /** dE76 of ~10 is a clearly noticeable difference for adjacent fills (JND is ~2.3). */
        const val MIN_DELTA_E = 10.0
    }
}
