package com.postpole.zonepip.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.data.BoardTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Same pattern as ProGateTest: a locked theme shows the Pro badge and sends the user to the Pro screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BoardThemeChoicesTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) = ApplicationProvider.getApplicationContext<Context>().getString(id)

    @Test
    fun free_lockedThemesShowProBadge_andTapNavigatesToPro_withoutApplying() {
        val selected = mutableListOf<BoardTheme>()
        val locked = mutableListOf<BoardTheme>()
        composeRule.setContent {
            BoardThemeChoices(
                selected = BoardTheme.CLASSIC,
                isPro = false,
                onSelect = { selected += it },
                onLocked = { locked += it },
            )
        }
        composeRule.waitForIdle()

        // One badge per Pro theme; the default theme has none.
        composeRule.onAllNodesWithText(string(R.string.pro_badge)).assertCountEquals(3)

        composeRule.onNodeWithText(string(R.string.board_theme_dusk)).performClick()
        composeRule.onNodeWithText(string(R.string.board_theme_tide)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(BoardTheme.DUSK, BoardTheme.TIDE), locked)
        assertEquals(emptyList<BoardTheme>(), selected)
    }

    @Test
    fun free_defaultThemeIsApplied_notLocked() {
        val selected = mutableListOf<BoardTheme>()
        val locked = mutableListOf<BoardTheme>()
        composeRule.setContent {
            BoardThemeChoices(BoardTheme.CLASSIC, isPro = false, onSelect = { selected += it }, onLocked = { locked += it })
        }
        composeRule.onNodeWithText(string(R.string.board_theme_classic)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(BoardTheme.CLASSIC), selected)
        assertEquals(emptyList<BoardTheme>(), locked)
    }

    @Test
    fun pro_everyThemeAppliesAndNoBadgeShows() {
        val selected = mutableListOf<BoardTheme>()
        val locked = mutableListOf<BoardTheme>()
        composeRule.setContent {
            BoardThemeChoices(BoardTheme.CLASSIC, isPro = true, onSelect = { selected += it }, onLocked = { locked += it })
        }
        composeRule.onAllNodesWithText(string(R.string.pro_badge)).assertCountEquals(0)

        BoardTheme.entries.forEach { composeRule.onNodeWithText(string(it.label())).performClick() }
        composeRule.waitForIdle()

        assertEquals(BoardTheme.entries.toList(), selected)
        assertEquals(emptyList<BoardTheme>(), locked)
    }

    @Test
    fun revoke_relocksThemesInPlace() {
        var isPro by mutableStateOf(true)
        composeRule.setContent {
            BoardThemeChoices(BoardTheme.TIDE, isPro = isPro, onSelect = {}, onLocked = {})
        }
        composeRule.onAllNodesWithText(string(R.string.pro_badge)).assertCountEquals(0)

        isPro = false
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(string(R.string.pro_badge)).assertCountEquals(3)
    }
}
