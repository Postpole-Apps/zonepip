package com.postpole.zonepip.ui.pro

import com.postpole.zonepip.data.BoardTheme
import com.postpole.zonepip.engine.Pack

/**
 * Pure gating rules for Pro extras. The entitlement itself is the existing `BillingRepository.isPro`;
 * nothing here stores state, so when Pro is revoked everything re-locks at once and no progress or
 * saved choice is deleted.
 */
object ProAccess {
    /** Free users may play the first [Pack.FREE_PREVIEW] levels of every pack. */
    fun isLevelUnlocked(levelId: String, isPro: Boolean): Boolean {
        val (_, index) = Pack.parse(levelId) ?: return true
        return isPro || index < Pack.FREE_PREVIEW
    }

    fun isThemeUnlocked(theme: BoardTheme, isPro: Boolean): Boolean = isPro || !theme.isPro

    /** The theme to draw: the saved choice while it is unlocked, otherwise the free default. */
    fun effectiveTheme(chosen: BoardTheme, isPro: Boolean): BoardTheme =
        if (isThemeUnlocked(chosen, isPro)) chosen else BoardTheme.DEFAULT

    /** Analytics id for the `pro_feature_tap` event. */
    fun featureId(theme: BoardTheme): String = "theme_${theme.name.lowercase()}"

    fun featureId(pack: Pack): String = "pack_${pack.idPrefix}"
}
