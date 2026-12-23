package com.postpole.zonepip.ui.tutorial

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TutorialGateTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show(showTutorial: Boolean?) = composeRule.setContent {
        TutorialGate(
            showTutorial = showTutorial,
            tutorial = {
                val vm = TutorialMachine()
                // Render the real tutorial content from a fresh machine's first step.
                TutorialContent(
                    state = vm.toUiState(),
                    onCell = {}, onUndo = {}, onSkip = {}, onFinish = {},
                )
            },
            main = { Text("MAIN_SCREEN") },
        )
    }

    @Test
    fun firstLaunchShowsTutorialWithSkip() {
        show(showTutorial = true)
        composeRule.onNodeWithText(string(R.string.tutorial_skip)).assertExists()
        composeRule.onNodeWithText(string(R.string.tutorial_step1)).assertExists()
        composeRule.onNodeWithText("MAIN_SCREEN").assertDoesNotExist()
    }

    @Test
    fun withTheFlagSetTheTutorialIsNotShown() {
        show(showTutorial = false)
        composeRule.onNodeWithText("MAIN_SCREEN").assertExists()
        composeRule.onNodeWithText(string(R.string.tutorial_skip)).assertDoesNotExist()
    }

    @Test
    fun nothingShownWhileTheFlagLoads() {
        show(showTutorial = null)
        composeRule.onNodeWithText("MAIN_SCREEN").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.tutorial_skip)).assertDoesNotExist()
    }
}
