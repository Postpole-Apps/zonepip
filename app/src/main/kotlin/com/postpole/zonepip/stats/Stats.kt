package com.postpole.zonepip.stats

/**
 * One cleared level. Levels cleared before play details were recorded only have an id, so every
 * other field can be null; the calculator uses what is known and the screen hides the rest.
 */
data class LevelResult(
    val levelId: String,
    val size: Int? = null,
    val seconds: Long? = null,
    val hints: Int? = null,
    val undos: Int? = null,
)

data class SizeStat(val size: Int, val cleared: Int, val averageSeconds: Long?, val bestSeconds: Long?)

data class Stats(
    val levelsCleared: Int,
    /** Sum of the known times, or null when no time is known. */
    val totalSeconds: Long?,
    /** Sum of the known hint counts, or null when no hint count is known. */
    val hintsUsed: Int?,
    /** One row per grid size that has at least one cleared level of known size, ascending. */
    val perSize: List<SizeStat>,
    val currentStreak: Int,
    val bestStreak: Int,
) {
    val isEmpty: Boolean get() = levelsCleared == 0 && bestStreak == 0
}

object StatsCalculator {
    fun compute(results: List<LevelResult>, currentStreak: Int = 0, bestStreak: Int = 0): Stats {
        val times = results.mapNotNull { it.seconds }
        val hints = results.mapNotNull { it.hints }
        val perSize = results.mapNotNull { r -> r.size?.let { it to r } }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .map { (size, rs) ->
                val t = rs.mapNotNull { it.seconds }
                SizeStat(
                    size = size,
                    cleared = rs.size,
                    averageSeconds = if (t.isEmpty()) null else t.sum() / t.size,
                    bestSeconds = t.minOrNull(),
                )
            }
        return Stats(
            levelsCleared = results.size,
            totalSeconds = if (times.isEmpty()) null else times.sum(),
            hintsUsed = if (hints.isEmpty()) null else hints.sum(),
            perSize = perSize,
            currentStreak = currentStreak,
            bestStreak = bestStreak,
        )
    }
}

/** Achievements are derived from the results and the best daily streak; nothing about them is stored. */
enum class Achievement(val id: String) {
    FIRST_LEVEL("first_level"),
    CLEAR_10("clear_10"),
    CLEAR_50("clear_50"),
    CLEAR_100("clear_100"),
    NO_HELP("no_help"),
    FIRST_8X8("first_8x8"),
    STREAK_7("streak_7"),
}

object Achievements {
    const val STREAK_TARGET = 7
    const val BIG_SIZE = 8

    fun unlocked(results: List<LevelResult>, bestStreak: Int): Set<Achievement> = buildSet {
        val n = results.size
        if (n >= 1) add(Achievement.FIRST_LEVEL)
        if (n >= 10) add(Achievement.CLEAR_10)
        if (n >= 50) add(Achievement.CLEAR_50)
        if (n >= 100) add(Achievement.CLEAR_100)
        if (results.any { it.hints == 0 && it.undos == 0 }) add(Achievement.NO_HELP)
        if (results.any { it.size == BIG_SIZE }) add(Achievement.FIRST_8X8)
        if (bestStreak >= STREAK_TARGET) add(Achievement.STREAK_7)
    }
}
