package com.postpole.zonepip.ads

/**
 * Google's public sample ("test") ad unit IDs. Real unit IDs must replace these before release;
 * until then no live ad can ever be served or billed.
 */
object AdConfig {
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978516"
    const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    /** Show an interstitial after every Nth cleared level (never for Pro). */
    const val INTERSTITIAL_EVERY_LEVELS = 3
}
