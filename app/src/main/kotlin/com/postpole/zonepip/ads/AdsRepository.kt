package com.postpole.zonepip.ads

import androidx.compose.runtime.Composable
import com.postpole.zonepip.billing.BillingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Ads are shown only to non-Pro users. */
fun shouldShowAds(isPro: Boolean): Boolean = !isPro

/** An interstitial is due on every [every]th cleared level, never for Pro. */
fun interstitialDue(isPro: Boolean, clearedCount: Int, every: Int = AdConfig.INTERSTITIAL_EVERY_LEVELS): Boolean =
    shouldShowAds(isPro) && every > 0 && clearedCount > 0 && clearedCount % every == 0

/** Connects the Pro entitlement to the ads hooks, so buying Pro removes every ad. */
@Singleton
class AdsRepository @Inject constructor(
    private val billing: BillingRepository,
    private val gateway: AdGateway,
) {
    val showAds: Flow<Boolean> = billing.isPro.map(::shouldShowAds)

    private var cleared = 0
    private var lastCounted: String? = null

    /** Call when a level is cleared; [levelKey] makes repeated calls for the same level count once. */
    @Synchronized
    fun onLevelCleared(levelKey: String) {
        if (levelKey == lastCounted) return
        lastCounted = levelKey
        cleared++
        if (interstitialDue(billing.isPro.value, cleared)) {
            gateway.showInterstitial(AdConfig.TEST_INTERSTITIAL_UNIT_ID)
        }
    }

    @Composable
    fun Banner() = gateway.Banner(AdConfig.TEST_BANNER_UNIT_ID)
}
