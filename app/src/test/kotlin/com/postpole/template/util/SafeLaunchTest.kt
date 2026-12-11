package com.postpole.template.util

import android.content.ActivityNotFoundException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SafeLaunchTest {
    @Test
    fun successfulLaunchReturnsSuccess() {
        var launched = false
        val result = launchSafely { launched = true }
        assertTrue(result.isSuccess)
        assertTrue(launched)
    }

    @Test
    fun activityNotFoundBecomesFailure() {
        val result = launchSafely { throw ActivityNotFoundException("none") }
        assertTrue(result.exceptionOrNull() is ActivityNotFoundException)
    }

    @Test
    fun securityExceptionBecomesFailure() {
        val result = launchSafely { throw SecurityException("blocked") }
        assertTrue(result.exceptionOrNull() is SecurityException)
    }

    @Test
    fun otherExceptionsAreNotSwallowed() {
        try {
            launchSafely { throw IllegalStateException("bug") }
            fail("expected exception")
        } catch (e: IllegalStateException) {
            assertEquals("bug", e.message)
        }
    }
}
