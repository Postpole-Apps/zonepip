package com.postpole.zonepip.ui.levels

import com.postpole.zonepip.ui.pro.ProAccess

enum class LevelStatus { CLEARED, CURRENT, LOCKED }

/** [proLocked]: a Pro pack level beyond the free preview while Pro is not active. */
data class LevelEntry(val id: String, val number: Int, val status: LevelStatus, val proLocked: Boolean = false) {
    val playable: Boolean get() = status != LevelStatus.LOCKED && !proLocked
}

/** Pure progress rules: levels unlock in order, the first uncleared level is the current one. */
object LevelProgress {
    /** The first level in [ordered] that is not cleared, or null when all are cleared. */
    fun firstUncleared(ordered: List<String>, completed: Set<String>): String? = ordered.firstOrNull { it !in completed }

    fun entries(ordered: List<String>, completed: Set<String>): List<LevelEntry> {
        val frontier = firstUncleared(ordered, completed)
        return ordered.mapIndexed { i, id ->
            val status = when {
                id in completed -> LevelStatus.CLEARED
                id == frontier -> LevelStatus.CURRENT
                else -> LevelStatus.LOCKED
            }
            LevelEntry(id, i + 1, status)
        }
    }

    /**
     * Entries of one Pro pack. Progress inside the pack works as for the free sequence; levels
     * beyond the free preview are [LevelEntry.proLocked] unless [isPro]. Cleared levels keep their
     * status either way, so a revoked Pro never erases progress.
     */
    fun packEntries(ordered: List<String>, completed: Set<String>, isPro: Boolean): List<LevelEntry> =
        entries(ordered, completed).map { it.copy(proLocked = !ProAccess.isLevelUnlocked(it.id, isPro)) }

    /**
     * The level Continue should open: the saved level if it is still playable, otherwise the
     * first uncleared level, otherwise the last level (everything cleared).
     */
    fun continueTarget(ordered: List<String>, completed: Set<String>, saved: String?): String {
        val playable = entries(ordered, completed).filter { it.playable }.map { it.id }.toSet()
        return saved?.takeIf { it in playable } ?: firstUncleared(ordered, completed) ?: ordered.last()
    }
}
