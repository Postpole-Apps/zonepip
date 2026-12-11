package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratorTest {
    @Test fun sameSeedGivesSameLevel() {
        val a = Generator.generate(Difficulty.EASY, 7)
        val b = Generator.generate(Difficulty.EASY, 7)
        assertEquals(a.level, b.level)
    }

    @Test fun generatedLevelsAreUniqueAndInBand() {
        for (d in Difficulty.entries) {
            for (seed in 1L..3L) {
                val g = Generator.generate(d, seed)
                assertTrue(g.level.size in d.minSize..d.maxSize)
                assertTrue(LevelValidator.isPlayable(g.level))
                assertTrue(g.depth in d.minDepth..d.maxDepth)
                assertEquals(g.depth, Deduction.depth(g.level))
            }
        }
    }

    @Test fun tutorialLevelsArePlayable() {
        assertTrue(Catalog.tutorial.size >= 3)
        val bad = Catalog.tutorial.filterNot { LevelValidator.isPlayable(it.level) }.map { it.id }
        assertEquals(emptyList<String>(), bad)
    }

    @Test fun catalogLookupById() {
        assertNotNull(Catalog.byId("tutorial-1"))
        assertEquals(Catalog.generated(Difficulty.EASY, 0).level, Catalog.byId("easy-1")!!.level)
        assertEquals(null, Catalog.byId("nope"))
    }

    @Test fun catalogPacksArePlayable() {
        for (d in Difficulty.entries) {
            for (i in 0 until 3) assertTrue(LevelValidator.isPlayable(Catalog.generated(d, i).level))
        }
    }

    /** Frozen output: changing the generator changes every catalog level, so this must stay put. */
    @Test fun goldenGeneratedLevel() {
        val text = LevelFormat.serialize(Generator.generate(Difficulty.EASY, 42).level)
        assertEquals("zonepip 1\nsize 6\nFBBBEE\nFAEEEE\nFAACCC\nDDACCC\nDDCCCC\nDDDCCC\n", text)
    }
}
