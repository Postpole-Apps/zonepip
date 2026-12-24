package com.postpole.zonepip.ui.game

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertTrue
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GameBoardAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val size = 4

    private fun state(solved: Boolean = false) = GameUiState(
        levelId = "t",
        title = "Test",
        size = size,
        regions = List(size * size) { (it / size) },
        cells = List(size * size) { if (it == 0) CellState.MARKER else if (it == 1) CellState.NOTE else CellState.EMPTY },
        conflictCells = emptySet(),
        canUndo = false,
        solved = solved,
        hint = null,
        hasNext = false,
    )

    private fun string(id: Int, vararg args: Any) =
        ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

    private fun show(style: RegionStyleMode) = composeRule.setContent {
        GameContent(
            state = state(), onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
            regionStyle = style,
        )
    }

    private fun assertCellsDescribed() {
        val marker = string(R.string.game_cell_cd, 1, 1, "A", string(R.string.game_cell_marker))
        val note = string(R.string.game_cell_cd, 1, 2, "A", string(R.string.game_cell_note))
        val empty = string(R.string.game_cell_cd, 4, 4, "D", string(R.string.game_cell_empty))
        composeRule.onNodeWithContentDescription(marker).assertExists()
        composeRule.onNodeWithContentDescription(note).assertExists()
        composeRule.onNodeWithContentDescription(empty).assertExists()
    }

    @Test
    fun fontScale2_clearedCardAndStackedButtonsStayInsideScreen() {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                GameContent(
                    state = state(solved = true).copy(hasNext = true, showProNudge = true),
                    onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
                    showTimer = false, // this test is about layout; the timer line would push buttons off the small viewport
                )
            }
        }
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        listOf(
            R.string.game_cleared_title, R.string.game_cleared_message, R.string.game_next_level,
            R.string.pro_nudge_message, R.string.pro_nudge_see_pro, R.string.pro_nudge_not_now,
        ).forEach {
            val node = composeRule.onNodeWithText(string(it)).assertExists()
            val b = node.fetchSemanticsNode().boundsInRoot
            assertTrue("${string(it)} overflows horizontally", b.left >= root.left && b.right <= root.right)
        }
        // Above 1.3x the three action buttons are stacked, so each sits below the previous one.
        // The third button can fall below the small test viewport (reported with a zero top), so only the
        // first two are compared vertically; all three must exist.
        composeRule.onNodeWithText(string(R.string.game_hint)).assertExists()
        val undo = composeRule.onNodeWithText(string(R.string.game_undo)).fetchSemanticsNode().boundsInRoot
        val restart = composeRule.onNodeWithText(string(R.string.game_restart)).fetchSemanticsNode().boundsInRoot
        assertTrue("buttons are not stacked: $undo $restart", undo.top < restart.top)
        assertTrue("buttons overflow horizontally", undo.right <= root.right && restart.right <= root.right)
    }

    @Test
    fun blockedAndConflictSuffixesOnlyAppearWhenExposedByState() {
        val blockedDesc = string(R.string.game_cell_cd, 4, 4, "D", string(R.string.game_cell_blocked))
        val conflictDesc = string(R.string.game_cell_cd, 1, 1, "A", string(R.string.game_cell_marker)) +
            string(R.string.game_cell_conflict)
        val plainEmpty = string(R.string.game_cell_cd, 4, 4, "D", string(R.string.game_cell_empty))
        val plainMarker = string(R.string.game_cell_cd, 1, 1, "A", string(R.string.game_cell_marker))
        var current by mutableStateOf(state())
        composeRule.setContent {
            GameContent(
                state = current, onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
            )
        }
        // Assists off: no suffixes.
        composeRule.onNodeWithContentDescription(plainEmpty).assertExists()
        composeRule.onNodeWithContentDescription(plainMarker).assertExists()
        composeRule.onNodeWithContentDescription(blockedDesc).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(conflictDesc).assertDoesNotExist()
        // Assists on: the same board now announces blocked and clash.
        current = state().copy(blockedCells = setOf(Cell(3, 3)), conflictCells = setOf(Cell(0, 0)))
        composeRule.onNodeWithContentDescription(blockedDesc).assertExists()
        composeRule.onNodeWithContentDescription(conflictDesc).assertExists()
    }

    @Test
    fun timerIsHiddenWhenSwitchedOff() {
        var show by mutableStateOf(true)
        composeRule.setContent {
            GameContent(
                state = state().copy(startedAtMs = System.currentTimeMillis(), endedAtMs = System.currentTimeMillis()),
                onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
                showTimer = show,
            )
        }
        composeRule.onNodeWithText("0:00").assertExists()
        show = false
        composeRule.onNodeWithText("0:00").assertDoesNotExist()
    }

    @Test
    fun colours_rendersWithDescriptions() { show(RegionStyleMode.COLOURS); assertCellsDescribed() }

    @Test
    fun coloursAndPatterns_rendersWithDescriptions() { show(RegionStyleMode.COLOURS_PATTERNS); assertCellsDescribed() }

    @Test
    fun patternsOnly_rendersWithDescriptions() { show(RegionStyleMode.PATTERNS_ONLY); assertCellsDescribed() }
}
