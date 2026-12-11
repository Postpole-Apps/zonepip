package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorTest {
    @Test
    fun generatedLevelsAreUniqueWellFormedAndInBand() {
        for (d in Difficulty.values()) {
            for (seed in 1L..5L) {
                val g = LevelGenerator.generate(d, seed)
                assertTrue(g.level.size in d.sizes)
                assertTrue(g.depth in d.depths)
                assertTrue(LevelValidator.structureErrors(g.level).isEmpty())
                assertEquals(1, Solver.countSolutions(g.level, 3))
                assertTrue(LevelValidator.isSolved(g.level, g.solution))
            }
        }
    }

    @Test
    fun sameSeedGivesSameLevel() {
        for (d in Difficulty.values()) {
            val a = LevelGenerator.generate(d, 42L)
            val b = LevelGenerator.generate(d, 42L)
            assertEquals(a.level, b.level)
        }
    }

    @Test
    fun differentSeedsUsuallyDiffer() {
        val levels = (1L..6L).map { LevelGenerator.generate(Difficulty.MEDIUM, it).level }.toSet()
        assertTrue(levels.size > 1)
    }

    @Test
    fun raterOnKnownLevels() {
        val easy = Catalog.tutorials[0].level
        assertEquals(DeductionRater.SINGLE, DeductionRater.rate(easy))
    }

    @Test
    fun tutorialsArePlayable() {
        assertEquals(3, Catalog.tutorials.size)
        for (t in Catalog.tutorials) assertTrue(t.id, LevelValidator.isPlayable(t.level))
    }

    @Test
    fun catalogLookup() {
        val e = Catalog.generated(Difficulty.EASY, 3)
        assertEquals("easy-3", e.id)
        assertEquals(e.level, Catalog.find("easy-3")!!.level)
        assertNotNull(Catalog.find("tutorial-2"))
        assertNull(Catalog.find("easy-0"))
        assertNull(Catalog.find("nope"))
        assertEquals(4, Catalog.pack(Difficulty.EASY, 4).size)
    }

    /** Frozen output: changing the generator, rater or RNG must be a deliberate update to these. */
    @Test
    fun goldenGeneratedLevels() {
        assertGolden(Difficulty.EASY, 1, "zonepip 1\nsize 5\nAAAAB\nAAAAB\nDDCBB\nDDDEB\nDEEEB\n")
        assertGolden(Difficulty.EASY, 2, "zonepip 1\nsize 6\nAAABBB\nDDBBCC\nDDEECF\nDDDEEF\nDDEEFF\nDEEFFF\n")
        assertGolden(
            Difficulty.MEDIUM, 1,
            "zonepip 1\nsize 8\nBBCCAAAF\nBBCCCCFF\nBBCCEEFF\nBDCCEEFF\nBBGEEEFF\nGGGEHHFH\nGGGEHHHH\nGGGEHHHH\n",
        )
        assertGolden(
            Difficulty.HARD, 1,
            "zonepip 1\nsize 10\nFFBBBBAAAC\nFFBBBBBCCC\nFFBBBBBBEC\nFFDBBBEEEE\nFFFFFBBBEE\n" +
                "FFFFFFFGGG\nFFHHHHGGGG\nFFIIGHHHGG\nIFIGGGGGGG\nIIIGJJJJJJ\n",
        )
    }

    private fun assertGolden(d: Difficulty, seed: Long, expected: String) {
        assertEquals(expected, LevelFormat.serialize(LevelGenerator.generate(d, seed).level))
    }
}
