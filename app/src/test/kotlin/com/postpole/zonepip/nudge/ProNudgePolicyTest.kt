package com.postpole.zonepip.nudge

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

private class MutableClock(var ms: Long) : Clock() {
    override fun getZone() = ZoneOffset.UTC
    override fun withZone(zone: java.time.ZoneId): Clock = this
    override fun instant(): Instant = Instant.ofEpochMilli(ms)
    override fun millis(): Long = ms
}

class ProNudgePolicyTest {
    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 100 * day
    private val clock = MutableClock(now)
    private val policy = ProNudgePolicy(clock)

    private val eligible = ProNudgeState(lastShownMs = null, shownCount = 0, levelsSince = 3)

    private fun show(
        s: ProNudgeState = eligible,
        isPro: Boolean = false,
        tutorial: Boolean = false,
        total: Int = 8,
    ) = policy.shouldShow(s, isPro, tutorial, total)

    @Test fun eligibleBaseline_allows() = assertTrue(show())

    @Test fun pro_blocks() = assertFalse(show(isPro = true))

    @Test fun tutorial_blocks() = assertFalse(show(tutorial = true))

    @Test fun totalCleared_7blocks_8allows() {
        assertFalse(show(total = 7))
        assertTrue(show(total = 8))
    }

    @Test fun levelsSince_2blocks_3allows() {
        assertFalse(show(eligible.copy(levelsSince = 2)))
        assertTrue(show(eligible.copy(levelsSince = 3)))
    }

    @Test fun sevenDayGap_justUnderBlocks_exactlyAllows() {
        assertFalse(show(eligible.copy(lastShownMs = now - 7 * day + 1, shownCount = 1)))
        assertTrue(show(eligible.copy(lastShownMs = now - 7 * day, shownCount = 1)))
    }

    @Test fun lifetimeCap_3allows_4blocks() {
        assertTrue(show(eligible.copy(lastShownMs = now - 30 * day, shownCount = 3)))
        assertFalse(show(eligible.copy(lastShownMs = now - 30 * day, shownCount = 4)))
    }

    @Test fun notNowCooldown_14days() {
        val dismissed = eligible.copy(lastShownMs = now - 30 * day, shownCount = 1, lastDismissedMs = now - 14 * day + 1)
        assertFalse(show(dismissed))
        assertTrue(show(dismissed.copy(lastDismissedMs = now - 14 * day)))
    }
}

class ProNudgeRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()
    private val day = TimeUnit.DAYS.toMillis(1)
    private val clock = MutableClock(100 * day)

    @After
    fun tearDown() = scopes.forEach { it.cancel() }

    private fun repo(file: File): ProNudgeRepository {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
        val store = PreferenceDataStoreFactory.create(scope = scope) { file }
        return ProNudgeRepository(store, clock, ProNudgePolicy(clock))
    }

    private fun clearThree(r: ProNudgeRepository, total: Int = 10) = runBlocking {
        r.onLevelCleared(false, false, total)
        r.onLevelCleared(false, false, total)
        r.onLevelCleared(false, false, total)
    }

    @Test
    fun thirdClearShows_andCountersPersistAcrossNewInstance() = runBlocking {
        val file = File(tmp.newFolder(), "n.preferences_pb")
        val first = repo(file)
        assertFalse(first.onLevelCleared(false, false, 10))
        assertFalse(first.onLevelCleared(false, false, 10))
        assertTrue(first.onLevelCleared(false, false, 10))
        scopes.forEach { it.cancel() }

        val second = repo(file)
        val s = second.state()
        assertEquals(1, s.shownCount)
        assertEquals(100 * day, s.lastShownMs)
        assertEquals(0, s.levelsSince)
        // Still inside the 7 day gap after a restart, even with enough levels cleared.
        assertFalse(clearThree(second))
        clock.ms += 7 * day
        assertTrue(second.onLevelCleared(false, false, 10))
    }

    @Test
    fun tutorialClearsNeverCountOrShow() = runBlocking {
        val r = repo(File(tmp.newFolder(), "n.preferences_pb"))
        repeat(5) { assertFalse(r.onLevelCleared(false, true, 10)) }
        assertEquals(0, r.state().levelsSince)
    }

    @Test
    fun proClearsNeverShow() = runBlocking {
        val r = repo(File(tmp.newFolder(), "n.preferences_pb"))
        repeat(5) { assertFalse(r.onLevelCleared(true, false, 10)) }
        assertEquals(0, r.state().shownCount)
    }

    @Test
    fun notNow_blocksFor14Days_acrossRestart() = runBlocking {
        val file = File(tmp.newFolder(), "n.preferences_pb")
        val first = repo(file)
        clearThree(first)
        first.onDismissed()
        scopes.forEach { it.cancel() }

        val second = repo(file)
        clock.ms += 13 * day
        repeat(3) { assertFalse(second.onLevelCleared(false, false, 10)) }
        clock.ms += 1 * day
        assertTrue(second.onLevelCleared(false, false, 10))
    }

    @Test
    fun lifetimeCapOf4() = runBlocking {
        val r = repo(File(tmp.newFolder(), "n.preferences_pb"))
        var shown = 0
        repeat(10) {
            clock.ms += 15 * day
            repeat(3) { if (r.onLevelCleared(false, false, 20)) shown++ }
        }
        assertEquals(4, shown)
        assertEquals(4, r.state().shownCount)
    }
}
