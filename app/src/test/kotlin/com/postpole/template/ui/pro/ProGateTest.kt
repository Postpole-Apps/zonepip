package com.postpole.template.ui.pro

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.postpole.template.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) =
        ApplicationProvider.getApplicationContext<Context>().getString(id)

    @Test
    fun locked_showsDefaultLockUi_andDoesNotComposeContent() {
        var contentComposed = false
        composeRule.setContent {
            ProGate(isPro = false, onUpgrade = {}) {
                contentComposed = true
                Text("PRO_CONTENT")
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.pro_locked)).assertExists()
        composeRule.onNodeWithText(string(R.string.upgrade_to_pro)).assertExists()
        composeRule.onNodeWithText("PRO_CONTENT").assertDoesNotExist()
        assertFalse(contentComposed)
    }

    @Test
    fun pro_showsContent_withoutLockOrUpgradeButton() {
        composeRule.setContent {
            ProGate(isPro = true, onUpgrade = {}) { Text("PRO_CONTENT") }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PRO_CONTENT").assertExists()
        composeRule.onNodeWithText(string(R.string.pro_locked)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.upgrade_to_pro)).assertDoesNotExist()
    }

    @Test
    fun upgradeButton_invokesOnUpgradeExactlyOnce() {
        var upgrades = 0
        composeRule.setContent {
            ProGate(isPro = false, onUpgrade = { upgrades++ }) { Text("PRO_CONTENT") }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.upgrade_to_pro)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, upgrades)
    }

    @Test
    fun customLocked_replacesDefaultLockUi() {
        composeRule.setContent {
            ProGate(
                isPro = false,
                onUpgrade = {},
                locked = { Text("CUSTOM_LOCKED") },
            ) { Text("PRO_CONTENT") }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("CUSTOM_LOCKED").assertExists()
        composeRule.onNodeWithText(string(R.string.pro_locked)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.upgrade_to_pro)).assertDoesNotExist()
        composeRule.onNodeWithText("PRO_CONTENT").assertDoesNotExist()
    }

    @Test
    fun flippingIsPro_swapsLockForContent() {
        var isPro by mutableStateOf(false)
        composeRule.setContent {
            ProGate(isPro = isPro, onUpgrade = {}) { Text("PRO_CONTENT") }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.pro_locked)).assertExists()
        composeRule.onNodeWithText("PRO_CONTENT").assertDoesNotExist()

        isPro = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PRO_CONTENT").assertExists()
        composeRule.onNodeWithText(string(R.string.pro_locked)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.upgrade_to_pro)).assertDoesNotExist()
    }
}
