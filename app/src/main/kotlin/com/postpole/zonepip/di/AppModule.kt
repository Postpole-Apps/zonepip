package com.postpole.zonepip.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.postpole.zonepip.ads.AdGateway
import com.postpole.zonepip.ads.NoOpAdGateway
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.createAnalytics
import com.postpole.zonepip.review.ReviewPolicy
import com.postpole.zonepip.review.ReviewPrompter
import com.postpole.zonepip.billing.BillingGateway
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.billing.PlayBillingGateway
import com.postpole.zonepip.data.AppDatabase
import com.postpole.zonepip.data.DeviceClock
import com.postpole.zonepip.data.createSafeDataStore
import com.postpole.zonepip.data.ItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "app.db").build()

    @Provides
    fun provideItemDao(db: AppDatabase): ItemDao = db.itemDao()

    @Provides
    @Singleton
    fun provideBillingGateway(@ApplicationContext context: Context): BillingGateway =
        PlayBillingGateway(context)

    @Provides
    @Singleton
    fun provideBillingRepository(
        gateway: BillingGateway,
        dataStore: DataStore<Preferences>,
        analytics: Analytics,
    ): BillingRepository = BillingRepository(
        gateway = gateway,
        dataStore = dataStore,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        analytics = analytics,
    )

    @Provides
    @Singleton
    fun provideAdGateway(): AdGateway = NoOpAdGateway

    @Provides
    @Singleton
    fun provideAnalytics(@ApplicationContext context: Context): Analytics = createAnalytics(context)

    @Provides
    fun provideReviewPrompter(policy: ReviewPolicy): ReviewPrompter = policy

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context, analytics: Analytics): DataStore<Preferences> =
        createSafeDataStore(analytics) { context.preferencesDataStoreFile("settings") }

    @Provides
    fun provideClock(): Clock = DeviceClock
}
