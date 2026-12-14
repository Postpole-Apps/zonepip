package com.postpole.zonepip.ads

import androidx.compose.runtime.Composable

/**
 * The hook where an ads SDK plugs in. The template ships [NoOpAdGateway], so no ad is ever
 * requested or shown until a real implementation is bound in `AppModule`.
 */
interface AdGateway {
    /** Renders a banner for [unitId]; the default implementation draws nothing. */
    @Composable
    fun Banner(unitId: String)

    /** Shows an interstitial for [unitId] if one is ready. */
    fun showInterstitial(unitId: String)
}

object NoOpAdGateway : AdGateway {
    @Composable
    override fun Banner(unitId: String) = Unit

    override fun showInterstitial(unitId: String) = Unit
}
