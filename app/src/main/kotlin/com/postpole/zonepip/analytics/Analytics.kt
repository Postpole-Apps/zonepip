package com.postpole.zonepip.analytics

/** Event and parameter names. Values mirror Firebase's standard names where one exists. */
object AnalyticsEvents {
    const val APP_OPEN = "app_open"
    const val FIRST_LAUNCH = "first_launch"
    const val SCREEN_VIEW = "screen_view"
    const val PRO_SCREEN_VIEW = "pro_screen_view"
    const val PURCHASE_STARTED = "purchase_started"
    const val PURCHASE = "purchase"
    const val PURCHASE_RESTORED = "purchase_restored"
    const val BACKUP_EXPORTED = "backup_exported"
    const val BACKUP_IMPORTED = "backup_imported"
    const val LEVEL_START = "level_start"
    const val LEVEL_COMPLETE = "level_complete"
    const val LEVEL_ABANDON = "level_abandon"
    const val LEVEL_RESTART = "level_restart"
    const val HINT_USED = "hint_used"
    const val TUTORIAL_START = "tutorial_start"
    const val TUTORIAL_STEP = "tutorial_step"
    const val TUTORIAL_COMPLETE = "tutorial_complete"
    const val TUTORIAL_SKIP = "tutorial_skip"
    const val DAILY_START = "daily_start"
    const val DAILY_COMPLETE = "daily_complete"
    const val STATS_VIEW = "stats_view"
    const val ACHIEVEMENT_UNLOCKED = "achievement_unlocked"
    const val PRO_FEATURE_TAP = "pro_feature_tap"
    const val ASSIST_CHANGED = "assist_changed"
    const val PRO_NUDGE_SHOWN = "pro_nudge_shown"
    const val PRO_NUDGE_TAP = "pro_nudge_tap"
}

object AnalyticsParams {
    const val SCREEN_NAME = "screen_name"
    const val VALUE = "value"
    const val CURRENCY = "currency"
    const val ITEM_ID = "item_id"
    const val ITEM_COUNT = "item_count"
    const val FORMAT = "format"
    const val LEVEL_ID = "level_id"
    const val SIZE = "size"
    const val BAND = "band"
    const val SECONDS = "seconds"
    const val HINTS_USED = "hints_used"
    const val UNDO_COUNT = "undo_count"
    const val STEP_INDEX = "index"
    const val STREAK = "streak"
    const val FEATURE_ID = "feature_id"
    const val OPTION = "option"
    const val ENABLED = "enabled"
    const val ACTION = "action"
}

/**
 * App-facing analytics + crash reporting seam. Backed by Firebase when the app has a
 * google-services.json, otherwise [NoOpAnalytics]. Never put personal data in params.
 */
interface Analytics {
    /** Values may be String, Long, Int, Double or Boolean. */
    fun logEvent(name: String, params: Map<String, Any> = emptyMap())

    fun setUserProperty(name: String, value: String?)

    fun logScreenView(screenName: String)

    /** Records a handled exception (Crashlytics non-fatal). */
    fun recordNonFatal(throwable: Throwable)
}

/** Used when Firebase isn't configured: every call is safe and does nothing. */
object NoOpAnalytics : Analytics {
    override fun logEvent(name: String, params: Map<String, Any>) = Unit
    override fun setUserProperty(name: String, value: String?) = Unit
    override fun logScreenView(screenName: String) = Unit
    override fun recordNonFatal(throwable: Throwable) = Unit
}
