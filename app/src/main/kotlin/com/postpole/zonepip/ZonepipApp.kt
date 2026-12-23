package com.postpole.zonepip

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.logLaunch
import com.postpole.zonepip.analytics.safeScope
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.stats.StatsRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ZonepipApp : Application() {
    @Inject lateinit var billing: BillingRepository
    @Inject lateinit var analytics: Analytics
    @Inject lateinit var dataStore: DataStore<Preferences>

    @Inject lateinit var stats: StatsRepository

    override fun onCreate() {
        super.onCreate()
        billing.start()
        launchLog()
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) = billing.onForeground()
            },
        )
    }

    private fun launchLog() {
        safeScope(analytics).launch { logLaunch(analytics, dataStore) }
        // Catch achievements unlocked by play since the last launch (each id is emitted once).
        safeScope(analytics).launch { stats.reportAchievements() }
    }
}
