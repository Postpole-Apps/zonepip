package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackTest {

    private fun text(pack: Pack, index: Int) = LevelFormat.serialize(Catalog.generated(pack, index).level)

    /** Every pack level tested here has exactly one solution, a valid structure and a size in the pack's band. */
    @Test
    fun packLevelsAreValidUniqueAndInBand() {
        for (pack in Pack.entries) {
            for (i in CHECKED_LEVELS) {
                val c = Catalog.generated(pack, i)
                val level = c.level
                assertEquals(Pack.idFor(pack, i), c.id)
                assertTrue("${c.id} size ${level.size}", level.size in pack.minSize..pack.maxSize)
                assertTrue("${c.id} playable", LevelValidator.isPlayable(level))
                assertEquals("${c.id} unique solution", 1, Solver.countSolutions(level, 2))
                assertTrue("${c.id} depth", Deduction.depth(level) in pack.minDepth..pack.maxDepth)
            }
        }
    }

    @Test
    fun levelsAreDeterministicAndFoundById() {
        for (pack in Pack.entries) {
            assertEquals(text(pack, 1), text(pack, 1))
            assertEquals(Catalog.generated(pack, 1).level, Catalog.byId(Pack.idFor(pack, 1))!!.level)
        }
        assertNotNull(Catalog.byId("expert-3"))
        assertEquals(null, Catalog.byId("expert-21"))
    }

    @Test
    fun levelsInAPackDiffer() {
        for (pack in Pack.entries) {
            val texts = (0 until 3).map { text(pack, it) }
            assertEquals(3, texts.toSet().size)
        }
    }

    @Test
    fun packLevelsAreAcceptedAsKnownIds() {
        assertTrue("large-20" in Catalog.allIds && "expert-1" in Catalog.allIds && "easy-1" in Catalog.allIds)
    }

    /**
     * Frozen output: these levels (and so their ids) must never change between app versions.
     * Changing the generator or the seeds breaks players' progress, so this must stay put.
     */
    @Test
    fun goldenFirstThreeLevelsOfEachPack() {
        for ((pack, expected) in GOLDEN) {
            assertEquals(3, expected.size)
            expected.forEachIndexed { i, frozen ->
                assertEquals("${pack.idPrefix}-${i + 1}", frozen.replace('|', '\n'), text(pack, i))
                assertEquals(1, Solver.countSolutions(Catalog.generated(pack, i).level, 2))
            }
        }
    }

    private companion object {
        /** The first three plus levels spread over every size step (9x9 .. 11x11 in the Large pack). */
        val CHECKED_LEVELS = listOf(0, 1, 2, 7, 10, 14, 16, 17, 19)

        /** Frozen level text, rows separated by `|` (a newline in the real format). */
        val GOLDEN: Map<Pack, List<String>> = mapOf(
            Pack.LARGE to listOf(
                "zonepip 1|size 9|CCCCIIIIG|CHCCIGGGG|HHCIIIIFF|HHHHBIIFF|HHHHBIIFF|HHHHHDIIF|HHHEAAAFF|HHAAAAAAF|HHAAAAFFF|",
                "zonepip 1|size 9|BBBBBBBGG|BBBBBBGGG|EBBFFFGGG|DDDFFGGGH|DDFFFHHAH|DDFFFHHHH|DDDDIHHHH|DDDDHHHHC|DDDHHHHHH|",
                "zonepip 1|size 9|DDDDIIFFF|DCCCIIIIF|CCCIIHIII|ECBBHHHII|CCCBBBIII|CBBBBBBII|CCCACBBBB|CCCCCBBBB|CCCCGBBBB|",
            ),
            Pack.EXPERT to listOf(
                "zonepip 1|size 10|BBBFFFFHHH|BFFFFFFFHH|BBIFFFHFFH|IIIFFFHHHH|IIICFFHHHH|ICCCHHHHHE|ICCCJJHHHE|IICJJJHGGD|IIJJAGHGGD|IIJGGGGGDD|",
                "zonepip 1|size 10|AAAAAAAEEE|AAAAAEEEDD|AAAAAAEEFF|AAAAAAGFFF|AAAAGGGFBB|AAAAFFFFBB|IAAFFCFBBB|IFFFFCCCBB|IHHHHHCCCB|JJJHHHCCCC|",
                "zonepip 1|size 10|IIIIIIBBEB|IFFFFIIBEB|IIGFFCIBBB|FFGFFBIIBB|AFFFFBBBBB|ABBBBBBBBB|ABBBBDDBBB|ABJJDDDDBB|AAJDDDJDHB|AAJJJJJDHH|",
            ),
        )
    }
}
