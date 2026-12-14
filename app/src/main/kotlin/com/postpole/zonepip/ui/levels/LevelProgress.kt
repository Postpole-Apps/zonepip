package com.postpole.zonepip.ui.levels

enum class LevelStatus { CLEARED, CURRENT, LOCKED }

data class LevelEntry(val id: String, val number: Int, val status: LevelStatus) {
    val playable: Boolean get() = status != LevelStatus.LOCKED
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
     * The level Continue should open: the saved level if it is still playable, otherwise the
     * first uncleared level, otherwise the last level (everything cleared).
     */
    fun continueTarget(ordered: List<String>, completed: Set<String>, saved: String?): String {
        val playable = entries(ordered, completed).filter { it.playable }.map { it.id }.toSet()
        return saved?.takeIf { it in playable } ?: firstUncleared(ordered, completed) ?: ordered.last()
    }
}
