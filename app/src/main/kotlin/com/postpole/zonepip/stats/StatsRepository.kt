package com.postpole.zonepip.stats

import com.postpole.zonepip.data.GameRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** What the Stats screen shows: the numbers and which achievements are unlocked. */
data class StatsState(val stats: Stats, val unlocked: Set<Achievement>)

@Singleton
class StatsRepository @Inject constructor(
    private val games: GameRepository,
    private val tracker: AchievementTracker,
) {
    val state: Flow<StatsState> = combine(games.results, games.daily.progress) { results, daily ->
        val today = games.daily.today()
        StatsState(
            stats = StatsCalculator.compute(results, daily.currentStreak(today), daily.best),
            unlocked = Achievements.unlocked(results, daily.best),
        )
    }

    /** Logs any newly unlocked achievements (once per id, ever). */
    suspend fun reportAchievements() {
        tracker.report(state.first().unlocked)
    }
}
