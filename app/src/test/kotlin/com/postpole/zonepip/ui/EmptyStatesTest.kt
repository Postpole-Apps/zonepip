package com.postpole.zonepip.ui

import android.content.Context
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.ui.game.DailyStreaks
import com.postpole.zonepip.ui.game.GameContent
import com.postpole.zonepip.ui.game.GameUiState
import com.postpole.zonepip.ui.theme.ZonepipTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every screen renders with no saved progress, and the game with an autosaved board and a cleared level. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmptyStatesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var app: TestApp

    @Before
    fun setUp() {
        app = TestApp(context, tmp.newFolder())
    }

    @After
    fun tearDown() = app.close()

    private fun string(id: Int, vararg args: Any) = context.getString(id, *args)

    /** Data loads on background threads, so wait on the UI condition instead of sleeping. */
    private fun awaitText(text: String) {
        composeRule.waitUntil(timeoutMillis = 30_000) {
            composeRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun levelsRendersWithNoProgress() {
        composeRule.setContent {
            ZonepipTheme { app.screens().levels({}, {}, {}) }
        }
        composeRule.onNode(hasText(string(R.string.levels_progress, 0, Catalog.orderedIds.size))).assertExists()
        composeRule.onNode(hasText(string(R.string.levels_continue))).assertExists()
    }

    @Test
    fun statsRendersWithNoProgress() {
        composeRule.setContent {
            ZonepipTheme { app.screens().stats {} }
        }
        composeRule.onNode(hasText(string(R.string.stats_empty))).assertExists()
    }

    @Test
    fun settingsRendersWithNoProgress() {
        composeRule.setContent {
            ZonepipTheme { app.screens().settings({}, {}, {}, {}) }
        }
        composeRule.onNode(hasText(string(R.string.settings_section_gameplay))).assertExists()
    }

    @Test
    fun gameRendersTheFirstLevelWithNoProgress() {
        composeRule.setContent {
            ZonepipTheme { app.screens().game {} }
        }
        awaitText(Catalog.tutorial.first().title)
        composeRule.onNode(hasText(string(R.string.game_instructions))).assertExists()
    }

    @Test
    fun gameRendersAnAutosavedBoard() {
        val first = Catalog.tutorial.first()
        val saved = GameBoard(first.level).apply { place(Cell(0, 0)) }
        runBlocking { app.games.saveBoard(first.id, saved.encode()) }
        val vm = app.gameViewModel()
        composeRule.setContent {
            ZonepipTheme { app.screens().game {} }
        }
        awaitText(first.title)
        // The view model reads the same autosave the screen shows: the saved marker and undo history are back.
        composeRule.waitUntil(timeoutMillis = 30_000) { vm.state.value != null }
        val state = vm.state.value!!
        assertEquals(CellState.MARKER, state.stateAt(Cell(0, 0)))
        assertEquals(true, state.canUndo)
    }

    @Test
    fun gameRendersAClearedLevel() {
        val level = Catalog.tutorial.first()
        val size = level.level.size
        val cleared = GameUiState(
            levelId = level.id,
            title = level.title,
            size = size,
            regions = List(size * size) { 0 },
            cells = List(size * size) { CellState.EMPTY },
            conflictCells = emptySet(),
            canUndo = true,
            solved = true,
            hint = null,
            hasNext = true,
        )
        composeRule.setContent {
            ZonepipTheme {
                GameContent(cleared, {}, {}, {}, {}, {}, {})
            }
        }
        composeRule.onNode(hasText(string(R.string.game_cleared_title))).assertExists()
    }

    @Test
    fun gameRendersAClearedDailyLevel() {
        val level = Catalog.tutorial.first()
        val size = level.level.size
        val cleared = GameUiState(
            levelId = level.id,
            title = level.title,
            size = size,
            regions = List(size * size) { 0 },
            cells = List(size * size) { CellState.EMPTY },
            conflictCells = emptySet(),
            canUndo = false,
            solved = true,
            hint = null,
            hasNext = false,
            daily = DailyStreaks(current = 1, best = 1),
        )
        composeRule.setContent {
            ZonepipTheme { GameContent(cleared, {}, {}, {}, {}, {}, {}) }
        }
        composeRule.onNode(hasText(string(R.string.daily_cleared_title))).assertExists()
    }
}
