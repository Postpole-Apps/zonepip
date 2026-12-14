package com.postpole.zonepip.analytics

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.cancellation.CancellationException

private class FakeAnalytics : Analytics {
    val events = mutableListOf<String>()
    val nonFatals = mutableListOf<Throwable>()
    override fun logEvent(name: String, params: Map<String, Any>) { events += name }
    override fun setUserProperty(name: String, value: String?) = Unit
    override fun logScreenView(screenName: String) = Unit
    override fun recordNonFatal(throwable: Throwable) { nonFatals += throwable }
}

private class FakeStore(private val failure: Throwable? = null) : DataStore<Preferences> {
    private var prefs: Preferences = emptyPreferences()
    override val data: Flow<Preferences> get() = flowOf(prefs)
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        failure?.let { throw it }
        prefs = transform(prefs)
        return prefs
    }
}

class SafeScopeTest {
    @Test
    fun handler_reportsNormalExceptionOnce() {
        val analytics = FakeAnalytics()
        val boom = IOException("disk full")
        safeExceptionHandler(analytics).handleException(EmptyCoroutineContext, boom)
        assertEquals(listOf<Throwable>(boom), analytics.nonFatals)
    }

    @Test
    fun handler_ignoresCancellation() {
        val analytics = FakeAnalytics()
        safeExceptionHandler(analytics).handleException(EmptyCoroutineContext, CancellationException("x"))
        assertTrue(analytics.nonFatals.isEmpty())
    }

    @Test
    fun logLaunch_happyPath_firstLaunchOncePerInstall() = runTest {
        val analytics = FakeAnalytics()
        val store = FakeStore()
        logLaunch(analytics, store)
        logLaunch(analytics, store)
        assertEquals(listOf("app_open", "first_launch", "app_open"), analytics.events)
        assertTrue(analytics.nonFatals.isEmpty())
    }

    @Test
    fun logLaunch_dataStoreFailure_doesNotPropagateAndStillLogsAppOpen() = runTest {
        val analytics = FakeAnalytics()
        logLaunch(analytics, FakeStore(IOException("corrupt")))
        assertEquals(listOf("app_open"), analytics.events)
        assertEquals(1, analytics.nonFatals.size)
    }

    @Test
    fun logLaunch_cancellationIsRethrownNotReported() = runTest {
        val analytics = FakeAnalytics()
        val result = runCatching { logLaunch(analytics, FakeStore(CancellationException("c"))) }
        assertTrue(result.exceptionOrNull() is CancellationException)
        assertTrue(analytics.nonFatals.isEmpty())
    }
}
