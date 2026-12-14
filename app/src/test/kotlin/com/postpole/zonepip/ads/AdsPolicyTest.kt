package com.postpole.zonepip.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdsPolicyTest {
    @Test fun proRemovesAds() {
        assertTrue(shouldShowAds(isPro = false))
        assertFalse(shouldShowAds(isPro = true))
    }

    @Test fun interstitialDueEveryNthClearedLevel() {
        val due = (1..9).filter { interstitialDue(isPro = false, clearedCount = it, every = 3) }
        assertEquals(listOf(3, 6, 9), due)
    }

    @Test fun interstitialNeverDueForPro() {
        assertTrue((0..30).none { interstitialDue(isPro = true, clearedCount = it, every = 3) })
    }

    @Test fun interstitialIgnoresZeroAndInvalidFrequency() {
        assertFalse(interstitialDue(isPro = false, clearedCount = 0, every = 3))
        assertFalse(interstitialDue(isPro = false, clearedCount = 3, every = 0))
    }

    @Test fun onlyGoogleTestIdsAreConfigured() {
        val publisher = "ca-app-pub-3940256099942544"
        listOf(AdConfig.TEST_APP_ID, AdConfig.TEST_BANNER_UNIT_ID, AdConfig.TEST_INTERSTITIAL_UNIT_ID)
            .forEach { assertTrue(it, it.startsWith(publisher)) }
    }
}
