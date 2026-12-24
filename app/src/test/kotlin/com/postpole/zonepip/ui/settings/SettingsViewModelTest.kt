package com.postpole.zonepip.ui.settings

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.billing.BillingGateway
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.billing.OwnedPurchase
import com.postpole.zonepip.billing.ProductResult
import com.postpole.zonepip.billing.PurchaseUpdate
import com.postpole.zonepip.data.AppDatabase
import com.postpole.zonepip.data.BackupRepository
import com.postpole.zonepip.data.Item
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.data.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

private class RecordingAnalytics : Analytics {
    val events = mutableListOf<Pair<String, Map<String, Any>>>()
    val nonFatals = mutableListOf<Throwable>()
    override fun logEvent(name: String, params: Map<String, Any>) {
        events += name to params
    }
    override fun setUserProperty(name: String, value: String?) = Unit
    override fun logScreenView(screenName: String) = Unit
    override fun recordNonFatal(throwable: Throwable) {
        nonFatals += throwable
    }
}

private class FakeGateway(var connectResult: Boolean = true) : BillingGateway {
    override val updates: Flow<PurchaseUpdate> = emptyFlow()
    override val disconnects: Flow<Unit> = emptyFlow()
    override suspend fun connect(): Boolean = connectResult
    override suspend fun queryProduct() = ProductResult.Failed
    override suspend fun queryPurchases(): List<OwnedPurchase>? = emptyList()
    override fun launchPurchase(activity: Activity) = true
    override suspend fun acknowledge(token: String) = true
}

/**
 * Provider behind Robolectric's real ContentResolver. [open] decides what openFile returns
 * (null = URI cannot be opened). A read-only descriptor makes writes throw, a write-only one makes reads throw.
 */
class FakeBackupProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = open?.invoke()

    companion object {
        @Volatile var open: (() -> ParcelFileDescriptor?)? = null
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var analytics: RecordingAnalytics
    private lateinit var settings: SettingsRepository
    private val gateway = FakeGateway()
    private val uri: Uri = Uri.parse("content://$AUTHORITY/backup")

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        analytics = RecordingAnalytics()
        Robolectric.setupContentProvider(FakeBackupProvider::class.java, AUTHORITY)
        FakeBackupProvider.open = null
    }

    @After
    fun tearDown() {
        FakeBackupProvider.open = null
        db.close()
        Dispatchers.resetMain()
    }

    private fun TestScope.store(name: String): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
    ) { File(tmp.newFolder(), "$name.preferences_pb") }

    private fun TestScope.viewModel(): SettingsViewModel {
        val billing = BillingRepository(
            gateway, store("billing"),
            CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
            maxConnectAttempts = 1, initialBackoffMs = 1,
            maxAcknowledgeAttempts = 1, acknowledgeBackoffMs = 1,
            log = {}, analytics = analytics,
        )
        settings = SettingsRepository(store("settings"))
        return SettingsViewModel(billing, settings, BackupRepository(db), analytics)
    }

    private fun resolver(fd: (() -> ParcelFileDescriptor)?): ContentResolver {
        FakeBackupProvider.open = fd
        return context.contentResolver
    }

    private fun writableFile() = File(tmp.newFolder(), "out.json")

    private fun readableFile(content: String): File = File(tmp.newFolder(), "in.json").also { it.writeText(content) }

    private fun fd(file: File, mode: Int) = { ParcelFileDescriptor.open(file, mode) }

    private suspend fun seedItems() {
        db.itemDao().insert(Item(title = "a", createdAt = 1))
        db.itemDao().insert(Item(title = "b", createdAt = 2))
    }

    private fun validBackup(count: Int): String {
        val items = (1..count).joinToString(",") { """{"id":$it,"title":"t$it","createdAt":$it}""" }
        return """{"format":"postpole-backup","version":1,"items":[$items]}"""
    }

    private val readWrite = ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE or
        ParcelFileDescriptor.MODE_TRUNCATE

    @Test fun assistToggles_emitOneAssistChangedEachAndPersist() = runTest {
        val vm = viewModel()
        vm.setAutoCross(false)
        vm.setHighlightMistakes(false)
        vm.setShowTimer(false)
        vm.setShowTimer(true)
        assertEquals(
            listOf(
                "assist_changed" to mapOf<String, Any>("option" to "auto_cross", "enabled" to false),
                "assist_changed" to mapOf<String, Any>("option" to "mistakes", "enabled" to false),
                "assist_changed" to mapOf<String, Any>("option" to "timer", "enabled" to false),
                "assist_changed" to mapOf<String, Any>("option" to "timer", "enabled" to true),
            ),
            analytics.events,
        )
        assertEquals(false, settings.autoCross.first())
        assertEquals(false, settings.highlightMistakes.first())
        assertEquals(true, settings.showTimer.first())
    }

    // 1
    @Test fun exportJson_success_emitsExportedAndLogsEvent() = runTest {
        val vm = viewModel()
        seedItems()
        val file = writableFile()
        vm.exportJson(resolver(fd(file, readWrite)), uri)
        assertEquals(SettingsEvent.Exported(2), vm.events.first())
        assertEquals(
            listOf("backup_exported" to mapOf<String, Any>("format" to "json", "item_count" to 2)),
            analytics.events,
        )
        assertTrue(file.readText().contains("postpole-backup"))
        assertTrue(analytics.nonFatals.isEmpty())
    }

    // 2
    @Test fun exportCsv_success_emitsExportedAndDoesNotLogBackupExported() = runTest {
        val vm = viewModel()
        seedItems()
        val file = writableFile()
        vm.exportCsv(resolver(fd(file, readWrite)), uri)
        assertEquals(SettingsEvent.Exported(2), vm.events.first())
        assertTrue(analytics.events.none { it.first == "backup_exported" })
        assertTrue(file.readText().startsWith("id,title,createdAt"))
        assertTrue(analytics.nonFatals.isEmpty())
    }

    // 3
    @Test fun export_nullOutputStream_emitsExportFailedAndRecordsNonFatal() = runTest {
        val vm = viewModel()
        vm.exportJson(resolver(null), uri)
        assertEquals(SettingsEvent.ExportFailed, vm.events.first())
        assertTrue(analytics.nonFatals.single() is BackupException)
        assertTrue(analytics.events.isEmpty())
    }

    @Test fun export_writeThrows_emitsExportFailedAndRecordsNonFatal() = runTest {
        val vm = viewModel()
        val file = writableFile().also { it.writeText("") }
        vm.exportJson(resolver(fd(file, ParcelFileDescriptor.MODE_READ_ONLY)), uri)
        assertEquals(SettingsEvent.ExportFailed, vm.events.first())
        assertTrue(analytics.nonFatals.single() is BackupException)
        assertTrue(analytics.events.isEmpty())
    }

    @Test fun exportCsv_writeThrows_emitsExportFailedAndRecordsNonFatal() = runTest {
        val vm = viewModel()
        val file = writableFile().also { it.writeText("") }
        vm.exportCsv(resolver(fd(file, ParcelFileDescriptor.MODE_READ_ONLY)), uri)
        assertEquals(SettingsEvent.ExportFailed, vm.events.first())
        assertTrue(analytics.nonFatals.single() is BackupException)
    }

    // 4
    @Test fun importJson_success_emitsImportedAndLogsEvent() = runTest {
        val vm = viewModel()
        val file = readableFile(validBackup(3))
        vm.importJson(resolver(fd(file, ParcelFileDescriptor.MODE_READ_ONLY)), uri)
        assertEquals(SettingsEvent.Imported(3), vm.events.first())
        assertEquals(
            listOf("backup_imported" to mapOf<String, Any>("item_count" to 3)),
            analytics.events,
        )
        assertEquals(3, db.itemDao().getAll().size)
        assertTrue(analytics.nonFatals.isEmpty())
    }

    // 5
    @Test fun importJson_invalidFile_emitsImportInvalidWithoutNonFatal() = runTest {
        val vm = viewModel()
        val file = readableFile("not json")
        vm.importJson(resolver(fd(file, ParcelFileDescriptor.MODE_READ_ONLY)), uri)
        assertEquals(SettingsEvent.ImportInvalid, vm.events.first())
        assertTrue(analytics.nonFatals.isEmpty())
        assertTrue(analytics.events.isEmpty())
    }

    // 6
    @Test fun importJson_readThrows_emitsImportFailedAndRecordsNonFatal() = runTest {
        val vm = viewModel()
        val file = readableFile(validBackup(1))
        // An already-closed descriptor makes the read throw an IOException.
        val closed = { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).also { it.close() } }
        vm.importJson(resolver(closed), uri)
        assertEquals(SettingsEvent.ImportFailed, vm.events.first())
        assertTrue(analytics.nonFatals.single() is BackupException)
        assertTrue(analytics.events.isEmpty())
    }

    @Test fun importJson_nullInputStream_emitsImportFailedAndRecordsNonFatal() = runTest {
        val vm = viewModel()
        vm.importJson(resolver(null), uri)
        assertEquals(SettingsEvent.ImportFailed, vm.events.first())
        assertTrue(analytics.nonFatals.single() is BackupException)
        assertTrue(analytics.events.isEmpty())
    }

    // 7
    @Test fun restore_emitsRestoreCheckedWhenBillingSucceeds() = runTest {
        val vm = viewModel()
        gateway.connectResult = true
        vm.restore()
        assertEquals(SettingsEvent.RestoreChecked, vm.events.first())
    }

    @Test fun restore_emitsRestoreFailedWhenBillingFails() = runTest {
        val vm = viewModel()
        gateway.connectResult = false
        vm.restore()
        assertEquals(SettingsEvent.RestoreFailed, vm.events.first())
    }

    // 8
    @Test fun setThemeMode_isPersisted() = runTest {
        val vm = viewModel()
        assertEquals(ThemeMode.SYSTEM, settings.themeMode.first())
        vm.setThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, settings.themeMode.first())
        vm.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, settings.themeMode.first())
    }

    @Test fun setDynamicColor_isPersisted() = runTest {
        val vm = viewModel()
        assertEquals(true, settings.dynamicColor.first())
        vm.setDynamicColor(false)
        assertEquals(false, settings.dynamicColor.first())
        vm.setDynamicColor(true)
        assertEquals(true, settings.dynamicColor.first())
    }

    @Test fun setDefaultCurrency_isPersisted() = runTest {
        val vm = viewModel()
        vm.setDefaultCurrency("INR")
        assertEquals("INR", settings.defaultCurrency.first())
        vm.setDefaultCurrency("eur")
        assertEquals("EUR", settings.defaultCurrency.first())
    }

    private companion object {
        const val AUTHORITY = "com.postpole.zonepip.test"
    }
}
