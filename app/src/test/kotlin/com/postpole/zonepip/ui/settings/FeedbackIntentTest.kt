package com.postpole.zonepip.ui.settings

import android.content.Intent
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedbackIntentTest {
    @Test
    fun buildsEmailWithSubjectVersionAndLevel() {
        val intent = buildFeedbackIntent("help@example.com", "Zonepip feedback", "1.2.3", "easy-4")!!
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto", intent.data?.scheme)
        assertArrayEquals(arrayOf("help@example.com"), intent.getStringArrayExtra(Intent.EXTRA_EMAIL))
        assertEquals("Zonepip feedback", intent.getStringExtra(Intent.EXTRA_SUBJECT))
        val body = intent.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(body.contains("1.2.3"))
        assertTrue(body.contains("easy-4"))
    }

    @Test
    fun unknownLevelIsShownAsDash() {
        val body = buildFeedbackIntent("a@b.c", "s", "1.0", null)!!.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue(body.contains("Level: -"))
    }

    @Test
    fun blankEmailGivesNoIntent() {
        assertNull(buildFeedbackIntent("", "s", "1.0", "x"))
        assertNull(buildFeedbackIntent("   ", "s", "1.0", "x"))
    }
}
