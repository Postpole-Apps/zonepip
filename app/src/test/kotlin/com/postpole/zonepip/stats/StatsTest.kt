package com.postpole.zonepip.stats

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.data.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class StatsTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scopes = ArrayList<CoroutineScope>()

    @After
    fun tearDown() = scopes.forEach { it.cancel() }

    private fun store() = CoroutineScope(UnconfinedTestDispatcher()).also { scopes += it }
        .let { s -> PreferenceDataStoreFactory.create(scope = s) { File(tmp.newFolder(), "s.preferences_pb") } }

    private fun r(i: Int, size: Int? = 5, seconds: Long? = 60, hints: Int? = 0, undos: Int? = 0) =
        LevelResult("l$i", size, seconds, hints, undos)

    // ---- calculator ----

    @Test
    fun empty() {
        val s = StatsCalculator.compute(emptyList())
        assertEquals(0, s.levelsCleared)
        assertNull(s.totalSeconds)
        assertNull(s.hintsUsed)
        assertTrue(s.perSize.isEmpty())
        assertTrue(s.isEmpty)
    }

    @Test
    fun oneResult() {
        val s = StatsCalculator.compute(listOf(r(1, size = 6, seconds = 90, hints = 2)))
        assertEquals(1, s.levelsCleared)
        assertEquals(90L, s.totalSeconds)
        assertEquals(2, s.hintsUsed)
        assertEquals(listOf(SizeStat(6, 1, 90, 90)), s.perSize)
        assertFalse(s.isEmpty)
    }

    @Test
    fun manyResults() {
        val s = StatsCalculator.compute(
            listOf(
                r(1, size = 7, seconds = 100, hints = 1),
                r(2, size = 5, seconds = 30, hints = 0),
                r(3, size = 5, seconds = 50, hints = 3),
                r(4, size = 7, seconds = 200, hints = 0),
            ),
            currentStreak = 2,
            bestStreak = 5,
        )
        assertEquals(4, s.levelsCleared)
        assertEquals(380L, s.totalSeconds)
        assertEquals(4, s.hintsUsed)
        assertEquals(listOf(SizeStat(5, 2, 40, 30), SizeStat(7, 2, 150, 100)), s.perSize)
        assertEquals(2, s.currentStreak)
        assertEquals(5, s.bestStreak)
    }

    @Test
    fun tiesGiveSameBestAndAverage() {
        val s = StatsCalculator.compute(listOf(r(1, seconds = 45), r(2, seconds = 45)))
        assertEquals(listOf(SizeStat(5, 2, 45, 45)), s.perSize)
    }

    @Test
    fun missingTimesAreSkippedAndHiddenWhenAllMissing() {
        val partial = StatsCalculator.compute(listOf(r(1, seconds = null, hints = null), r(2, seconds = 80, hints = 1)))
        assertEquals(80L, partial.totalSeconds)
        assertEquals(1, partial.hintsUsed)
        assertEquals(listOf(SizeStat(5, 2, 80, 80)), partial.perSize)

        val none = StatsCalculator.compute(listOf(LevelResult("a"), LevelResult("b")))
        assertEquals(2, none.levelsCleared)
        assertNull(none.totalSeconds)
        assertNull(none.hintsUsed)
        assertTrue(none.perSize.isEmpty())
    }

    // ---- achievements: n-1 locked, n unlocked ----

    private fun many(n: Int) = (1..n).map { LevelResult("l$it") }

    private fun countAt(n: Int, a: Achievement) {
        assertFalse("${a.id} at ${n - 1}", a in Achievements.unlocked(many(n - 1), 0))
        assertTrue("${a.id} at $n", a in Achievements.unlocked(many(n), 0))
    }

    @Test
    fun clearCountThresholds() {
        countAt(1, Achievement.FIRST_LEVEL)
        countAt(10, Achievement.CLEAR_10)
        countAt(50, Achievement.CLEAR_50)
        countAt(100, Achievement.CLEAR_100)
    }

    @Test
    fun noHelpNeedsZeroHintsAndZeroUndos() {
        assertFalse(Achievement.NO_HELP in Achievements.unlocked(listOf(r(1, hints = 1, undos = 0)), 0))
        assertFalse(Achievement.NO_HELP in Achievements.unlocked(listOf(r(1, hints = 0, undos = 1)), 0))
        assertFalse(Achievement.NO_HELP in Achievements.unlocked(listOf(r(1, hints = null, undos = null)), 0))
        assertTrue(Achievement.NO_HELP in Achievements.unlocked(listOf(r(1, hints = 0, undos = 0)), 0))
    }

    @Test
    fun first8x8() {
        assertFalse(Achievement.FIRST_8X8 in Achievements.unlocked(listOf(r(1, size = 7), r(2, size = 9)), 0))
        assertTrue(Achievement.FIRST_8X8 in Achievements.unlocked(listOf(r(1, size = 8)), 0))
    }

    @Test
    fun sevenDayStreak() {
        assertFalse(Achievement.STREAK_7 in Achievements.unlocked(emptyList(), 6))
        assertTrue(Achievement.STREAK_7 in Achievements.unlocked(emptyList(), 7))
    }

    // ---- once-per-id event ----

    private class Recording : Analytics {
        val events = mutableListOf<Pair<String, Map<String, Any>>>()
        override fun logEvent(name: String, params: Map<String, Any>) {
            events += name to params
        }
        override fun setUserProperty(name: String, value: String?) = Unit
        override fun logScreenView(screenName: String) = Unit
        override fun recordNonFatal(throwable: Throwable) = Unit
    }

    @Test
    fun achievementUnlockedFiresOncePerId() = runTest {
        val analytics = Recording()
        val tracker = AchievementTracker(store(), analytics)
        tracker.report(setOf(Achievement.FIRST_LEVEL))
        tracker.report(setOf(Achievement.FIRST_LEVEL))
        tracker.report(setOf(Achievement.FIRST_LEVEL, Achievement.CLEAR_10))
        val ids = analytics.events.filter { it.first == AnalyticsEvents.ACHIEVEMENT_UNLOCKED }.map { it.second["item_id"] }
        assertEquals(listOf<Any?>("first_level", "clear_10"), ids)
    }

    // ---- repository dataset ----

    @Test
    fun repositoryResultsKeepFirstClearDetailsAndLegacyIds() = runTest {
        val games = GameRepository(store())
        games.markCompleted("old-1") // cleared before details existed
        games.markCompleted("new-1", LevelResult("x", 8, 75, 1, 2))
        games.markCompleted("new-1", LevelResult("x", 8, 10, 0, 0)) // replay: ignored
        val results = games.results.first()
        assertEquals(
            listOf(LevelResult("new-1", 8, 75, 1, 2), LevelResult("old-1")),
            results,
        )
        val s = StatsCalculator.compute(results)
        assertEquals(2, s.levelsCleared)
        assertEquals(75L, s.totalSeconds)
    }
}
