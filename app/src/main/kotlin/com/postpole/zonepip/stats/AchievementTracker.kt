package com.postpole.zonepip.stats

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.analytics.AnalyticsParams
import javax.inject.Inject
import javax.inject.Singleton

/** Logs `achievement_unlocked` once per id on this device; emitted ids live in DataStore. */
@Singleton
class AchievementTracker @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val analytics: Analytics,
) {
    /** Emits an event for each of [unlocked] not seen before and returns those new ones. */
    suspend fun report(unlocked: Set<Achievement>): Set<Achievement> {
        var fresh: Set<Achievement> = emptySet()
        dataStore.edit {
            val seen = it[EMITTED].orEmpty()
            fresh = unlocked.filter { a -> a.id !in seen }.toSet()
            if (fresh.isNotEmpty()) it[EMITTED] = seen + fresh.map(Achievement::id)
        }
        fresh.forEach { analytics.logEvent(AnalyticsEvents.ACHIEVEMENT_UNLOCKED, mapOf(AnalyticsParams.ITEM_ID to it.id)) }
        return fresh
    }

    private companion object {
        val EMITTED = stringSetPreferencesKey("achievements_emitted")
    }
}
