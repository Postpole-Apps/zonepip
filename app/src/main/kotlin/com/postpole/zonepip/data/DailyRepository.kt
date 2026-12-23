package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

/** Cleared daily dates and streaks, as stored. Use [currentStreak] for what to show on a given day. */
data class DailyProgress(
    val clearedDates: Set<LocalDate> = emptySet(),
    val streak: Int = 0,
    val best: Int = 0,
    val lastCleared: LocalDate? = null,
) {
    /** The streak still alive on [today]: 0 once a whole local day was skipped. */
    fun currentStreak(today: LocalDate): Int {
        val last = lastCleared ?: return 0
        return if (today.isAfter(last.plusDays(1))) 0 else streak
    }

    fun isCleared(date: LocalDate) = date in clearedDates

    /** Progress after clearing [date]. Repeats are no-ops; a stored streak is never lowered. */
    fun withCleared(date: LocalDate): DailyProgress {
        if (date in clearedDates) return this
        val last = lastCleared
        val next = when {
            last == null -> 1
            date == last.plusDays(1) -> streak + 1
            // Clock moved backwards (or an older date): keep what is stored.
            !date.isAfter(last) -> streak
            else -> 1 // a day was skipped
        }
        return DailyProgress(
            clearedDates = clearedDates + date,
            streak = next,
            best = maxOf(best, next),
            lastCleared = if (last == null || date.isAfter(last)) date else last,
        )
    }
}

/** Daily puzzle progress in DataStore (no database). "Today" comes from the injected [clock]. */
class DailyRepository(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    val progress: Flow<DailyProgress> = dataStore.data.map { read(it) }

    /** Today's date in the device's current time zone. */
    fun today(): LocalDate = LocalDate.now(clock)

    suspend fun current(): DailyProgress = progress.first()

    /** Records [date] as cleared and returns the new progress. Clearing the same date twice counts once. */
    suspend fun markCleared(date: LocalDate): DailyProgress {
        var result = DailyProgress()
        dataStore.edit {
            result = read(it).withCleared(date)
            it[CLEARED] = result.clearedDates.map(LocalDate::toString).toSet()
            it[STREAK] = result.streak
            it[BEST] = result.best
            result.lastCleared?.let { d -> it[LAST] = d.toString() }
        }
        return result
    }

    private fun read(p: Preferences): DailyProgress {
        val dates = p[CLEARED].orEmpty().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
        return DailyProgress(
            clearedDates = dates,
            streak = p[STREAK] ?: 0,
            best = p[BEST] ?: 0,
            lastCleared = p[LAST]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        )
    }

    private companion object {
        val CLEARED = stringSetPreferencesKey("daily_cleared_dates")
        val STREAK = intPreferencesKey("daily_streak")
        val BEST = intPreferencesKey("daily_best_streak")
        val LAST = stringPreferencesKey("daily_last_cleared")
    }
}
