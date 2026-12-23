package com.postpole.zonepip.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DailyPuzzleTest {
    private fun text(date: String) = LevelFormat.serialize(DailyPuzzle.generate(LocalDate.parse(date)).level)

    @Test
    fun seedKey_isLocalDateThenHashSuffix() {
        val d = LocalDate.of(2026, 3, 9)
        assertEquals("2026-03-09", DailyPuzzle.seedKey(d, 0))
        assertEquals("2026-03-09#1", DailyPuzzle.seedKey(d, 1))
        assertEquals("2026-03-09#7", DailyPuzzle.seedKey(d, 7))
    }

    @Test
    fun seed_isDeterministicAndDiffersPerKey() {
        assertEquals(DailyPuzzle.seedOf("2026-03-09"), DailyPuzzle.seedOf("2026-03-09"))
        assertNotEquals(DailyPuzzle.seedOf("2026-03-09"), DailyPuzzle.seedOf("2026-03-10"))
        assertNotEquals(DailyPuzzle.seedOf("2026-03-09"), DailyPuzzle.seedOf("2026-03-09#1"))
        // FNV-1a 64 of the empty string is the offset basis; pins the algorithm.
        assertEquals(-0x340d631b7bdddcdbL, DailyPuzzle.seedOf(""))
    }

    @Test
    fun sizeTable_byWeekday() {
        val expected = mapOf(
            DayOfWeek.MONDAY to 5, DayOfWeek.TUESDAY to 5,
            DayOfWeek.WEDNESDAY to 6, DayOfWeek.THURSDAY to 6,
            DayOfWeek.FRIDAY to 7, DayOfWeek.SATURDAY to 7,
            DayOfWeek.SUNDAY to 8,
        )
        for (d in DayOfWeek.entries) assertEquals(expected.getValue(d), DailyPuzzle.sizeFor(d))
    }

    @Test
    fun sameDateGivesIdenticalLevel() {
        assertEquals(text("2026-03-09"), text("2026-03-09"))
    }

    @Test
    fun differentDatesGiveDifferentLevels() {
        val start = LocalDate.of(2026, 3, 1)
        val texts = (0 until 21).map { text(start.plusDays(it.toLong()).toString()) }
        assertEquals(texts.size, texts.toSet().size)
    }

    @Test
    fun everyDailyLevelHasExactlyOneSolutionAndMatchesTheTable() {
        val start = LocalDate.of(2026, 3, 2) // a Monday: covers every weekday twice
        for (i in 0 until 14) {
            val date = start.plusDays(i.toLong())
            val daily = DailyPuzzle.generate(date)
            assertEquals(DailyPuzzle.sizeFor(date.dayOfWeek), daily.level.size)
            assertTrue("$date", LevelValidator.isPlayable(daily.level))
            assertEquals("$date", 1, Solver.countSolutions(daily.level, 2))
        }
    }

    @Test
    fun failedValidationAdvancesTheSeed() {
        val date = LocalDate.of(2026, 3, 9)
        val seeds = ArrayList<Long>()
        // A 5x5 board of one region is well-formed enough to build but has no valid solution.
        val bad = Level(5, IntArray(25))
        val daily = DailyPuzzle.generate(date) { size, seed ->
            seeds += seed
            if (seeds.size <= 3) bad else Generator.generateUnique(size, seed)
        }
        assertEquals(3, daily.attempt)
        assertEquals("2026-03-09#3", daily.seedKey)
        assertEquals(
            listOf("2026-03-09", "2026-03-09#1", "2026-03-09#2", "2026-03-09#3").map(DailyPuzzle::seedOf),
            seeds,
        )
        assertTrue(LevelValidator.isPlayable(daily.level))
    }

    @Test
    fun generatorFailureAlsoAdvancesTheSeed() {
        val daily = DailyPuzzle.generate(LocalDate.of(2026, 3, 9)) { size, seed ->
            if (seed == DailyPuzzle.seedOf("2026-03-09")) throw IllegalStateException("none") else Generator.generateUnique(size, seed)
        }
        assertEquals(1, daily.attempt)
    }

    @Test
    fun idRoundTrips() {
        val d = LocalDate.of(2026, 12, 23)
        assertEquals("daily-2026-12-23", DailyPuzzle.idFor(d))
        assertEquals(d, DailyPuzzle.dateOf("daily-2026-12-23"))
        assertNull(DailyPuzzle.dateOf("easy-1"))
        assertNull(DailyPuzzle.dateOf("daily-nonsense"))
    }

    /** Frozen daily levels: changing the generator or seeding must be a deliberate decision. */
    @Test
    fun golden_threeFixedDates() {
        assertEquals(
            "zonepip 1\nsize 5\nBBBDD\nBBDDD\nABDDD\nABDEC\nABEEE\n",
            text("2026-03-02"),
        )
        assertEquals(
            "zonepip 1\nsize 7\nFEBBBBD\nEEBBBDD\nAEEEDDD\nAEECDGG\nAACCGGG\nAACGGGG\nACCCGGG\n",
            text("2026-03-07"),
        )
        assertEquals(
            "zonepip 1\nsize 8\nGEEEEEEE\nGEEEFFFF\nGGEEEEAH\nGGGCAAAA\nBGGCAAAA\nCCCCAAAA\nCACAAAAA\nCAAADAAA\n",
            text("2026-03-08"),
        )
    }
}
