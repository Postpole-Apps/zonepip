package com.postpole.zonepip.analytics

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.coroutines.cancellation.CancellationException

/** Records uncaught coroutine errors as non-fatals and swallows them. Cancellation is ignored. */
fun safeExceptionHandler(analytics: Analytics): CoroutineExceptionHandler =
    CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) analytics.recordNonFatal(throwable)
    }

/** Background scope that never crashes the app on an uncaught error. */
fun safeScope(analytics: Analytics): CoroutineScope =
    CoroutineScope(SupervisorJob() + Dispatchers.Default + safeExceptionHandler(analytics))

private val LAUNCHED_BEFORE = booleanPreferencesKey("launched_before")

/**
 * Logs `app_open` once, then `first_launch` once per install. A DataStore failure is recorded as
 * a non-fatal and only skips `first_launch`.
 */
suspend fun logLaunch(analytics: Analytics, dataStore: DataStore<Preferences>) {
    analytics.logEvent(AnalyticsEvents.APP_OPEN)
    var first = false
    try {
        dataStore.edit {
            if (it[LAUNCHED_BEFORE] != true) {
                first = true
                it[LAUNCHED_BEFORE] = true
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        analytics.recordNonFatal(e)
        return
    }
    if (first) analytics.logEvent(AnalyticsEvents.FIRST_LAUNCH)
}
