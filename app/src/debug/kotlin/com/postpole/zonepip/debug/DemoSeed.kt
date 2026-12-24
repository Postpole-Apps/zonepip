package com.postpole.zonepip.debug

import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Solver
import java.time.LocalDate

/**
 * Debug builds only (this file lives in `src/debug`): fills the app with a fixed, populated state so
 * store screenshots are repeatable. Started through [DemoSeedActivity] with the string extra
 * `zonepip_demo=screenshots`. See docs/SCREENSHOTS.md.
 */
object DemoSeed {
    const val EXTRA = "zonepip_demo"
    const val SCREENSHOTS = "screenshots"

    /** Levels marked as cleared. */
    val CLEARED_LEVELS: Set<String> = buildSet {
        addAll(listOf("tutorial-1", "tutorial-2", "tutorial-3"))
        (1..8).forEach { add("easy-$it") }
        (1..3).forEach { add("medium-$it") }
    }

    /** Daily streak length, ending today. */
    const val STREAK_DAYS = 5

    /** The level that gets a half-played board. It is not in [CLEARED_LEVELS]. */
    const val AUTOSAVE_LEVEL = "easy-9"

    /** Solution markers placed on the autosaved board (the rest of the board is left open). */
    const val AUTOSAVE_MARKERS = 2

    fun isRequested(extraValue: String?): Boolean = extraValue == SCREENSHOTS

    suspend fun apply(game: GameRepository, settings: SettingsRepository, today: LocalDate) {
        CLEARED_LEVELS.forEach { game.markCompleted(it) }
        (STREAK_DAYS - 1 downTo 0).forEach { game.daily.markCleared(today.minusDays(it.toLong())) }

        val level = checkNotNull(Catalog.byId(AUTOSAVE_LEVEL)).level
        val solution = checkNotNull(Solver.solve(level)).toList()
        val board = GameBoard(level)
        solution.take(AUTOSAVE_MARKERS).forEach(board::place)
        // A few "not here" notes on cells that hold no solution marker, to make the board look used.
        val spare = (0 until level.size).map { Cell(it, (it + 2) % level.size) }
            .filter { it !in solution }
        spare.take(3).forEach(board::note)
        game.saveBoard(AUTOSAVE_LEVEL, board.encode())

        settings.setTutorialDone(true)
    }
}
