package com.postpole.zonepip.ui

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.postpole.zonepip.ads.AdGateway
import com.postpole.zonepip.ads.AdsRepository
import com.postpole.zonepip.ads.AdsViewModel
import com.postpole.zonepip.analytics.NoOpAnalytics
import com.postpole.zonepip.billing.BillingGateway
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.billing.OwnedPurchase
import com.postpole.zonepip.billing.ProductResult
import com.postpole.zonepip.billing.PurchaseUpdate
import com.postpole.zonepip.data.AppDatabase
import com.postpole.zonepip.data.BackupRepository
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.stats.AchievementTracker
import com.postpole.zonepip.stats.StatsRepository
import com.postpole.zonepip.ui.game.FeedbackViewModel
import com.postpole.zonepip.ui.game.GameScreen
import com.postpole.zonepip.ui.game.GameViewModel
import com.postpole.zonepip.ui.howto.HowToPlayScreen
import com.postpole.zonepip.ui.levels.LevelsScreen
import com.postpole.zonepip.ui.levels.LevelsViewModel
import com.postpole.zonepip.ui.pro.ProScreen
import com.postpole.zonepip.ui.pro.ProViewModel
import com.postpole.zonepip.ui.settings.SettingsScreen
import com.postpole.zonepip.ui.settings.SettingsViewModel
import com.postpole.zonepip.ui.settings.SupportViewModel
import com.postpole.zonepip.ui.stats.StatsScreen
import com.postpole.zonepip.ui.stats.StatsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import java.io.File

private class NoBilling : BillingGateway {
    override val updates = emptyFlow<PurchaseUpdate>()
    override val disconnects = emptyFlow<Unit>()
    override suspend fun connect() = true
    override suspend fun queryProduct() = ProductResult.Failed
    override suspend fun queryPurchases(): List<OwnedPurchase>? = emptyList()
    override fun launchPurchase(activity: Activity) = true
    override suspend fun acknowledge(token: String) = true
}

private class NoAds : AdGateway {
    @Composable
    override fun Banner(unitId: String) = Unit
    override fun showInterstitial(unitId: String) = Unit
}

/**
 * The whole app wired on the JVM: real repositories over temp-file DataStores and an in-memory Room
 * database, with no-op billing, ads and analytics. No Hilt, Firebase or Play Billing.
 */
class TestApp(context: Context, private val folder: File) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun store(name: String): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope) { File(folder, "$name.preferences_pb") }

    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()

    val games = GameRepository(store("game"))
    private val settings = SettingsRepository(store("settings"))
    private val billing = BillingRepository(
        NoBilling(), store("billing"), scope,
        maxConnectAttempts = 1, initialBackoffMs = 1,
        maxAcknowledgeAttempts = 1, acknowledgeBackoffMs = 1,
        log = {}, analytics = NoOpAnalytics,
    )
    private val ads = AdsRepository(billing, NoAds())
    private val stats = StatsRepository(games, AchievementTracker(store("achievements"), NoOpAnalytics))

    fun gameViewModel() = GameViewModel(games, NoOpAnalytics, billing)

    /** The real screens with hand-built view models (one set per destination entry). */
    fun screens() = AppScreens(
        levels = { onOpenGame, onOpenStats, onOpenPro ->
            val vm = remember { LevelsViewModel(games, billing, NoOpAnalytics) }
            val adsVm = remember { AdsViewModel(ads) }
            LevelsScreen(onOpenGame, onOpenStats, onOpenPro, vm, adsVm)
        },
        stats = { onBack ->
            val vm = remember { StatsViewModel(stats) }
            StatsScreen(onBack, vm)
        },
        game = { onOpenPro -> GameScreenWithFakes(onOpenPro) },
        settings = { onBack, onOpenPro, onOpenHowToPlay, onReplayTutorial ->
            val vm = remember { SettingsViewModel(billing, settings, BackupRepository(db), NoOpAnalytics) }
            val support = remember { SupportViewModel(games) }
            SettingsScreen(onBack, onOpenPro, onOpenHowToPlay, onReplayTutorial, vm, support)
        },
        howToPlay = { onBack -> HowToPlayScreen(onBack) },
        pro = { onBack ->
            val vm = remember { ProViewModel(billing) }
            ProScreen(onBack, vm)
        },
    )

    @Composable
    fun GameScreenWithFakes(onOpenPro: () -> Unit = {}) {
        val vm = remember { gameViewModel() }
        val feedback = remember { FeedbackViewModel(settings, billing) }
        val adsVm = remember { AdsViewModel(ads) }
        GameScreen(vm, feedback, adsVm, onOpenPro)
    }

    override fun close() {
        scope.cancel()
        db.close()
    }
}
