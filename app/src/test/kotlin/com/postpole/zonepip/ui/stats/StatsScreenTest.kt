package com.postpole.zonepip.ui.stats

import android.content.Context
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.stats.Achievement
import com.postpole.zonepip.stats.LevelResult
import com.postpole.zonepip.stats.Achievements
import com.postpole.zonepip.stats.StatsCalculator
import com.postpole.zonepip.stats.StatsState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StatsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int, vararg args: Any) =
        ApplicationProvider.getApplicationContext<Context>().getString(id, *args)

    @Test
    fun emptyStateShowsFriendlyText() {
        composeRule.setContent {
            StatsContent(StatsState(StatsCalculator.compute(emptyList()), emptySet()), onBack = {})
        }
        composeRule.onNodeWithText(string(R.string.stats_empty)).assertExists()
        composeRule.onNodeWithText(string(R.string.ach_first_level)).assertExists()
    }

    @Test
    fun populatedStateShowsNumbersAndUnlockedAchievement() {
        val results = listOf(LevelResult("a", 5, 60, 1, 0), LevelResult("b", 5, 120, 0, 0))
        val state = StatsState(StatsCalculator.compute(results), Achievements.unlocked(results, 0))
        composeRule.setContent { StatsContent(state, onBack = {}) }
        composeRule.onNodeWithText(string(R.string.stats_levels_cleared, 2)).assertExists()
        composeRule.onNodeWithText(string(R.string.stats_total_time, "3m 00s")).assertExists()
        composeRule.onNodeWithText(string(R.string.stats_hints_used, 1)).assertExists()
        composeRule.onNodeWithText(string(R.string.ach_unlocked), useUnmergedTree = true).assertExists()
    }

    @Test
    fun formatDurationCases() {
        assertEquals("42s", formatDuration(42))
        assertEquals("3m 05s", formatDuration(185))
        assertEquals("1h 02m", formatDuration(3720))
        assertEquals("0s", formatDuration(-5))
        assertEquals(7, Achievement.entries.size)
    }
}
