package com.postpole.zonepip.ui

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.ui.theme.ZonepipTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppNavHostTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var app: TestApp
    private val screensSeen = mutableListOf<String>()
    private var replayed = 0

    @Before
    fun setUp() {
        app = TestApp(context, tmp.newFolder())
        composeRule.setContent {
            ZonepipTheme {
                AppNavHost(
                    onScreen = { screensSeen += it },
                    onReplayTutorial = { replayed++ },
                    screens = app.screens(),
                )
            }
        }
    }

    @After
    fun tearDown() = app.close()

    private fun string(id: Int, vararg args: Any) = context.getString(id, *args)

    /** A clickable node with this label: the bottom-bar item or a button, never a plain title. */
    private fun clickable(label: String): SemanticsMatcher = hasText(label) and hasClickAction()

    private fun tapBottomBar(labelRes: Int) {
        composeRule.onNode(clickable(string(labelRes))).performClick()
        composeRule.waitForIdle()
    }

    private fun assertBottomBar(visible: Boolean) {
        listOf(R.string.nav_levels, R.string.nav_game, R.string.nav_settings).forEach {
            val bar = composeRule.onAllNodes(clickable(string(it))).fetchSemanticsNodes()
            assertEquals("bottom bar item ${string(it)}", if (visible) 1 else 0, bar.size)
        }
    }

    private fun assertOnLevels() =
        composeRule.onNode(hasText(string(R.string.levels_continue))).assertExists()

    private fun assertOnSettings() =
        composeRule.onNode(hasText(string(R.string.settings_section_gameplay))).assertExists()

    private fun assertOnStats() =
        composeRule.onNode(hasText(string(R.string.stats_title))).assertExists()

    private fun assertOnPro() =
        composeRule.onNode(hasText(string(R.string.pro_features_title))).assertExists()

    private fun assertOnHowToPlay() =
        composeRule.onNode(hasText(string(R.string.how_to_play_goal))).assertExists()

    private fun openSettingsRow(labelRes: Int) {
        composeRule.onNode(clickable(string(labelRes))).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun startsOnLevelsWithBottomBar() {
        assertOnLevels()
        assertBottomBar(visible = true)
        assertEquals(listOf(Routes.LEVELS), screensSeen)
    }

    @Test
    fun bottomBarWalksEveryTopLevelScreenAndBack() {
        tapBottomBar(R.string.nav_game)
        composeRule.onNode(hasText(string(R.string.levels_continue))).assertDoesNotExist()
        assertBottomBar(visible = true)

        tapBottomBar(R.string.nav_settings)
        assertOnSettings()

        tapBottomBar(R.string.nav_levels)
        assertOnLevels()

        tapBottomBar(R.string.nav_settings)
        assertOnSettings()
        tapBottomBar(R.string.nav_game)
        tapBottomBar(R.string.nav_levels)
        assertOnLevels()

        assertEquals(
            listOf(
                Routes.LEVELS, Routes.GAME, Routes.SETTINGS, Routes.LEVELS,
                Routes.SETTINGS, Routes.GAME, Routes.LEVELS,
            ),
            screensSeen,
        )
    }

    @Test
    fun levelsOpensStatsAndBack() {
        composeRule.onNode(clickable(string(R.string.stats_open))).performClick()
        composeRule.waitForIdle()
        assertOnStats()
        assertBottomBar(visible = false)

        // Stats uses an icon back button (content description), unlike the text buttons elsewhere.
        composeRule.onNode(hasContentDescription(string(R.string.back)) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        assertOnLevels()
        assertBottomBar(visible = true)
        assertEquals(listOf(Routes.LEVELS, Routes.STATS, Routes.LEVELS), screensSeen)
    }

    @Test
    fun levelsOpensProFromLockedPackAndBack() {
        val pack = hasContentDescription(string(R.string.levels_pack_large), substring = true)
        composeRule.onNode(hasScrollAction()).performScrollToNode(pack)
        composeRule.onNode(pack).performClick()
        composeRule.waitForIdle()
        assertOnPro()
        assertBottomBar(visible = false)

        composeRule.onNode(clickable(string(R.string.back))).performClick()
        composeRule.waitForIdle()
        assertOnLevels()
        assertEquals(listOf(Routes.LEVELS, Routes.PRO, Routes.LEVELS), screensSeen)
    }

    @Test
    fun settingsOpensHowToPlayAndBack() {
        tapBottomBar(R.string.nav_settings)
        openSettingsRow(R.string.how_to_play_title)
        assertOnHowToPlay()
        assertBottomBar(visible = false)

        composeRule.onNode(clickable(string(R.string.back))).performClick()
        composeRule.waitForIdle()
        assertOnSettings()
        assertBottomBar(visible = true)
        assertEquals(
            listOf(Routes.LEVELS, Routes.SETTINGS, Routes.HOW_TO_PLAY, Routes.SETTINGS),
            screensSeen,
        )
    }

    @Test
    fun settingsOpensProAndBack() {
        tapBottomBar(R.string.nav_settings)
        openSettingsRow(R.string.upgrade_to_pro)
        assertOnPro()
        assertBottomBar(visible = false)

        composeRule.onNode(clickable(string(R.string.back))).performClick()
        composeRule.waitForIdle()
        assertOnSettings()
        assertEquals(listOf(Routes.LEVELS, Routes.SETTINGS, Routes.PRO, Routes.SETTINGS), screensSeen)
    }

    @Test
    fun replayTutorialHandsOffToTheHost() {
        tapBottomBar(R.string.nav_settings)
        assertEquals(0, replayed)
        openSettingsRow(R.string.settings_replay_tutorial)
        assertEquals(1, replayed)
        // The host swaps in the tutorial; the nav host itself stays on Settings and reports nothing new.
        assertEquals(listOf(Routes.LEVELS, Routes.SETTINGS), screensSeen)
    }
}
