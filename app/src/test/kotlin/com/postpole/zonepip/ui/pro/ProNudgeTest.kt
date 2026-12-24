package com.postpole.zonepip.ui.pro

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.ui.AppNavHost
import com.postpole.zonepip.ui.AppScreens
import com.postpole.zonepip.ui.game.GameContent
import com.postpole.zonepip.ui.game.GameUiState
import com.postpole.zonepip.ui.theme.ZonepipTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProNudgeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun cleared(nudge: Boolean) = GameUiState(
        levelId = "t", title = "Test", size = 4,
        regions = List(16) { it / 4 }, cells = List(16) { CellState.EMPTY },
        conflictCells = emptySet(), canUndo = false, solved = true, hint = null,
        hasNext = true, showProNudge = nudge,
    )

    @Test
    fun nudgeShowsWhenEligible_withNextLevelStillPresent() {
        composeRule.setContent {
            GameContent(
                state = cleared(true), onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
                showTimer = false,
            )
        }
        composeRule.onNodeWithText(string(R.string.pro_nudge_message)).assertExists()
        composeRule.onNodeWithText(string(R.string.pro_nudge_see_pro)).assertExists()
        composeRule.onNodeWithText(string(R.string.pro_nudge_not_now)).assertExists()
        composeRule.onNodeWithText(string(R.string.game_next_level)).assertExists()
    }

    @Test
    fun noNudgeWhenNotEligible_orProArrives() {
        var nudge by mutableStateOf(true)
        composeRule.setContent {
            GameContent(
                state = cleared(nudge), onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
                showTimer = false,
            )
        }
        composeRule.onNodeWithText(string(R.string.pro_nudge_message)).assertExists()
        nudge = false // the entitlement arrived: the view model clears the flag
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.pro_nudge_message)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.pro_nudge_see_pro)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.pro_nudge_not_now)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.game_next_level)).assertExists()
    }

    @Test
    fun seePro_navigatesToProScreen() {
        var dismissed = 0
        composeRule.setContent {
            ZonepipTheme {
                AppNavHost(
                    screens = AppScreens(
                        levels = { _, _, _ -> Text("LEVELS_SCREEN") },
                        game = { onOpenPro ->
                            GameContent(
                                state = cleared(true), onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {},
                                onHint = {}, onNext = {}, showTimer = false,
                                onNudgeSeePro = onOpenPro, onNudgeDismiss = { dismissed++ },
                            )
                        },
                        pro = { Text("PRO_SCREEN") },
                    ),
                )
            }
        }
        composeRule.onNode(hasText(string(R.string.nav_game)) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.pro_nudge_not_now)).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
        composeRule.onNodeWithText(string(R.string.pro_nudge_see_pro)).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PRO_SCREEN").assertExists()
    }
}
