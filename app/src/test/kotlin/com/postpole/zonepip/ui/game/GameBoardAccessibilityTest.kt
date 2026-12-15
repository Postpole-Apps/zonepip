package com.postpole.zonepip.ui.game

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.engine.CellState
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
    fun colours_rendersWithDescriptions() { show(RegionStyleMode.COLOURS); assertCellsDescribed() }

    @Test
    fun coloursAndPatterns_rendersWithDescriptions() { show(RegionStyleMode.COLOURS_PATTERNS); assertCellsDescribed() }

    @Test
    fun patternsOnly_rendersWithDescriptions() { show(RegionStyleMode.PATTERNS_ONLY); assertCellsDescribed() }
}
