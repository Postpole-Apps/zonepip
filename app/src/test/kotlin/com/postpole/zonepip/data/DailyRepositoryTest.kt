package com.postpole.zonepip.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A clock the test can move, including backwards and across time zones. */
private class TestClock(var now: Instant, var tz: ZoneId) : Clock() {
    override fun getZone(): ZoneId = tz
    override fun withZone(zone: ZoneId): Clock = TestClock(now, zone)
    override fun instant(): Instant = now
}

@OptIn(ExperimentalCoroutinesApi::class)
class DailyRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scopes = ArrayList<CoroutineScope>()
    private val utc = ZoneId.of("UTC")
    private val clock = TestClock(Instant.parse("2026-03-09T12:00:00Z"), utc)

    @After
    fun tearDown() = scopes.forEach { it.cancel() }

    private fun repo(file: File = File(tmp.newFolder(), "d.preferences_pb")): Pair<DailyRepository, File> {
        val scope = CoroutineScope(UnconfinedTestDispatcher())
        scopes += scope
        return DailyRepository(PreferenceDataStoreFactory.create(scope = scope) { file }, clock) to file
    }

    private fun day(s: String) = LocalDate.parse(s)

    @Test
    fun firstClearStartsStreakAtOne() = runTest {
        val (r, _) = repo()
        val p = r.markCleared(r.today())
        assertEquals(1, p.streak)
        assertEquals(1, p.best)
        assertEquals(1, r.current().currentStreak(r.today()))
    }

    @Test
    fun consecutiveDaysIncrement() = runTest {
        val (r, _) = repo()
        r.markCleared(day("2026-03-09"))
        r.markCleared(day("2026-03-10"))
        val p = r.markCleared(day("2026-03-11"))
        assertEquals(3, p.streak)
        assertEquals(3, p.best)
    }

    @Test
    fun clearingTheSameDayTwiceDoesNotDoubleCount() = runTest {
        val (r, _) = repo()
        r.markCleared(day("2026-03-09"))
        r.markCleared(day("2026-03-10"))
        val again = r.markCleared(day("2026-03-10"))
        assertEquals(2, again.streak)
        assertEquals(2, again.best)
        assertEquals(2, again.clearedDates.size)
    }

    @Test
    fun skippedDayResetsStreakButKeepsBest() = runTest {
        val (r, _) = repo()
        r.markCleared(day("2026-03-09"))
        r.markCleared(day("2026-03-10"))
        // 2026-03-11 skipped.
        clock.now =Instant.parse("2026-03-12T08:00:00Z")
        assertEquals("shown as 0 once a day was missed", 0, r.current().currentStreak(r.today()))
        val p = r.markCleared(r.today())
        assertEquals(1, p.streak)
        assertEquals(2, p.best)
    }

    @Test
    fun streakIsStillAliveTheDayAfterAClear() = runTest {
        val (r, _) = repo()
        r.markCleared(day("2026-03-09"))
        clock.now =Instant.parse("2026-03-10T23:59:00Z")
        assertEquals(1, r.current().currentStreak(r.today()))
    }

    @Test
    fun survivesARestart() = runTest {
        val (first, file) = repo()
        first.markCleared(day("2026-03-09"))
        first.markCleared(day("2026-03-10"))
        scopes.forEach { it.cancel() }
        val (second, _) = repo(file)
        val p = second.current()
        assertEquals(2, p.streak)
        assertEquals(2, p.best)
        assertEquals(setOf(day("2026-03-09"), day("2026-03-10")), p.clearedDates)
        assertEquals(3, second.markCleared(day("2026-03-11")).streak)
    }

    @Test
    fun timeZoneChangeUsesTheNewLocalDate() = runTest {
        val (r, _) = repo()
        clock.now =Instant.parse("2026-03-09T23:30:00Z")
        assertEquals(day("2026-03-09"), r.today())
        r.markCleared(r.today())
        // Same instant, the player travels east: it is already the next local date.
        clock.tz =ZoneId.of("Pacific/Auckland")
        assertEquals(day("2026-03-10"), r.today())
        assertEquals(2, r.markCleared(r.today()).streak)
    }

    @Test
    fun clockMovingBackwardsNeverLowersAStoredStreak() = runTest {
        val (r, _) = repo()
        r.markCleared(day("2026-03-09"))
        r.markCleared(day("2026-03-10"))
        r.markCleared(day("2026-03-11"))
        clock.now =Instant.parse("2026-03-05T12:00:00Z")
        assertEquals(3, r.current().currentStreak(r.today()))
        // Clearing an earlier date neither lowers nor inflates it.
        val p = r.markCleared(r.today())
        assertEquals(3, p.streak)
        assertEquals(3, p.best)
        assertEquals(day("2026-03-11"), p.lastCleared)
        assertTrue(p.isCleared(day("2026-03-05")))
        // Back to the real date, the streak carries on.
        assertEquals(4, r.markCleared(day("2026-03-12")).streak)
    }
}
