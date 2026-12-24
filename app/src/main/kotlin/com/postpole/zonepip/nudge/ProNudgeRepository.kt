package com.postpole.zonepip.nudge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** Persists the Pro nudge counters in DataStore (on the device only) and applies [ProNudgePolicy]. */
@Singleton
class ProNudgeRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
    private val policy: ProNudgePolicy,
) {
    suspend fun state(): ProNudgeState = dataStore.data.first().toNudgeState()

    /**
     * Records one cleared level and returns true if the cleared card should show a nudge now. When it
     * does, the nudge is counted as shown straight away, so it appears at most once per card.
     * Tutorial clears neither count towards the "levels since" total nor show a nudge.
     */
    suspend fun onLevelCleared(isPro: Boolean, isTutorial: Boolean, totalCleared: Int): Boolean {
        var show = false
        dataStore.edit { prefs ->
            var s = prefs.toNudgeState()
            if (!isTutorial) s = s.copy(levelsSince = s.levelsSince + 1)
            if (policy.shouldShow(s, isPro, isTutorial, totalCleared)) {
                show = true
                s = s.copy(lastShownMs = clock.millis(), shownCount = s.shownCount + 1, levelsSince = 0)
            }
            prefs[LEVELS_SINCE] = s.levelsSince
            prefs[COUNT] = s.shownCount
            s.lastShownMs?.let { prefs[LAST_MS] = it }
        }
        return show
    }

    /** "Not now": no further nudge for 14 days. (The nudge was already counted as shown.) */
    suspend fun onDismissed() {
        dataStore.edit { it[DISMISSED_MS] = clock.millis() }
    }

    private fun Preferences.toNudgeState() = ProNudgeState(
        lastShownMs = asMap()[LAST_MS] as? Long,
        shownCount = asMap()[COUNT] as? Int ?: 0,
        levelsSince = asMap()[LEVELS_SINCE] as? Int ?: 0,
        lastDismissedMs = asMap()[DISMISSED_MS] as? Long,
    )

    private companion object {
        val LAST_MS = longPreferencesKey("pro_nudge_last_ms")
        val COUNT = intPreferencesKey("pro_nudge_count")
        val LEVELS_SINCE = intPreferencesKey("pro_nudge_levels_since")
        val DISMISSED_MS = longPreferencesKey("pro_nudge_dismissed_ms")
    }
}
