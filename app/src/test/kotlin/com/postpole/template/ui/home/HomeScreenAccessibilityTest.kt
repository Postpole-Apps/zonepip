package com.postpole.template.ui.home

import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.postpole.template.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeScreenAccessibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) =
        ApplicationProvider.getApplicationContext<Context>().getString(id)

    private fun show() = composeRule.setContent {
        HomeContent(items = emptyList(), onOpenSettings = {}, onOpenPro = {}, onAddItem = {})
    }

    @Test
    fun addAction_hasContentDescription() {
        show()
        composeRule.onNodeWithContentDescription(string(R.string.add_item)).assertExists()
    }

    @Test
    fun addAction_touchBoundsAtLeast48dp() {
        show()
        composeRule.onNodeWithContentDescription(string(R.string.add_item))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun topBarActions_touchBoundsAtLeast48dp() {
        show()
        listOf(R.string.nav_pro, R.string.nav_settings).forEach {
            composeRule.onNodeWithText(string(it)).assertHeightIsAtLeast(48.dp)
        }
    }
}
