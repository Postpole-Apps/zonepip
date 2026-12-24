package com.postpole.zonepip.nudge

import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/** What is remembered between launches about Pro nudges. */
data class ProNudgeState(
    /** When a nudge was last shown (ms), or null if never. */
    val lastShownMs: Long? = null,
    /** How many nudges have ever been shown. */
    val shownCount: Int = 0,
    /** Levels cleared since the last nudge (or since install, before the first one). */
    val levelsSince: Int = 0,
    /** When the player last tapped "Not now" (ms), or null if never. */
    val lastDismissedMs: Long? = null,
)

/** Decides whether the level-cleared card carries a Pro nudge. Pure: all inputs are passed in or come from [clock]. */
class ProNudgePolicy @Inject constructor(private val clock: Clock) {

    fun shouldShow(state: ProNudgeState, isPro: Boolean, isTutorial: Boolean, totalCleared: Int): Boolean {
        if (isPro || isTutorial) return false
        if (totalCleared < MIN_TOTAL_CLEARED) return false
        if (state.levelsSince < MIN_LEVELS_SINCE) return false
        if (state.shownCount >= MAX_NUDGES) return false
        val now = clock.millis()
        if (state.lastShownMs?.let { now - it < MIN_GAP_MS } == true) return false
        if (state.lastDismissedMs?.let { now - it < DISMISS_COOLDOWN_MS } == true) return false
        return true
    }

    companion object {
        const val MIN_TOTAL_CLEARED = 8
        const val MIN_LEVELS_SINCE = 3
        const val MAX_NUDGES = 4
        val MIN_GAP_MS: Long = TimeUnit.DAYS.toMillis(7)
        val DISMISS_COOLDOWN_MS: Long = TimeUnit.DAYS.toMillis(14)
    }
}
