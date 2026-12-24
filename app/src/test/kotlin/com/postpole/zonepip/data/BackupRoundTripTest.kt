package com.postpole.zonepip.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.postpole.zonepip.stats.LevelResult
import org.json.JSONObject
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.Modifier

/**
 * Export -> import round trip between two separate stores (a populated "source" and a clean
 * "target"), comparing every Item field. The backup format only carries Room data, so settings
 * (DataStore) must be neither exported nor touched by an import.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRoundTripTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var source: AppDatabase
    private lateinit var target: AppDatabase
    private lateinit var sourceRepo: BackupRepository
    private lateinit var targetRepo: BackupRepository
    private lateinit var settingsScope: CoroutineScope

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        source = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        target = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        sourceRepo = BackupRepository(source)
        targetRepo = BackupRepository(target)
        settingsScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        source.close()
        target.close()
        settingsScope.cancel()
    }

    private fun newSettings(name: String): SettingsRepository =
        SettingsRepository(
            PreferenceDataStoreFactory.create(scope = settingsScope) { File(tmp.newFolder(), "$name.preferences_pb") },
        )

    private fun export(repo: BackupRepository = sourceRepo): String =
        ByteArrayOutputStream().also { out -> runBlocking { repo.exportJson(out, now = 1_700_000_000_000L) } }
            .toString(Charsets.UTF_8)

    private suspend fun import(repo: BackupRepository, text: String) =
        repo.importJson(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))

    private suspend fun populate() {
        val dao = source.itemDao()
        dao.insertAll(
            listOf(
                Item(id = 1, title = "plain", createdAt = 10),
                Item(id = 7, title = "unicode ₹ 日本語 😀 \"quoted\" \\ back\nnewline\ttab", createdAt = 0),
                Item(id = 42, title = "", createdAt = Long.MAX_VALUE),
                Item(id = Long.MAX_VALUE, title = "  padded  ", createdAt = -5),
            ),
        )
    }

    @Test
    fun populatedDatabase_roundTripsEveryItemAndField() = runBlocking {
        populate()
        val expected = source.itemDao().getAll()

        val count = import(targetRepo, export())

        assertEquals(expected.size, count)
        assertEquals(expected, target.itemDao().getAll())
    }

    @Test
    fun everyItemFieldIsWrittenToTheBackup() = runBlocking {
        populate()
        val itemFields = Item::class.java.declaredFields
            .filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }
            .map { it.name }
            .toSet()
        val items = JSONObject(export()).getJSONArray("items")

        assertEquals(4, items.length())
        for (i in 0 until items.length()) {
            assertEquals(itemFields, items.getJSONObject(i).keys().asSequence().toSet())
        }
    }

    @Test
    fun settingsAreIndependentOfBackup_importLeavesThemUntouched() = runBlocking {
        populate()
        val sourceSettings = newSettings("source")
        sourceSettings.setThemeMode(ThemeMode.DARK)
        sourceSettings.setDynamicColor(false)
        sourceSettings.setDefaultCurrency("INR")

        val targetSettings = newSettings("target")
        targetSettings.setThemeMode(ThemeMode.LIGHT)
        targetSettings.setDynamicColor(true)
        targetSettings.setDefaultCurrency("EUR")

        val json = export()
        assertTrue("backup must not carry settings", !json.contains("theme") && !json.contains("currency"))
        import(targetRepo, json)

        assertEquals(ThemeMode.LIGHT, targetSettings.themeMode.first())
        assertEquals(true, targetSettings.dynamicColor.first())
        assertEquals("EUR", targetSettings.defaultCurrency.first())
        // Source settings are unaffected by exporting.
        assertEquals(ThemeMode.DARK, sourceSettings.themeMode.first())
        assertEquals(false, sourceSettings.dynamicColor.first())
        assertEquals("INR", sourceSettings.defaultCurrency.first())
        assertEquals(source.itemDao().getAll(), target.itemDao().getAll())
    }

    @Test
    fun allProgressAndSettings_roundTripIntoFreshStore() = runBlocking {
        populate()
        val srcGames = GameRepository(PreferenceDataStoreFactory.create(scope = settingsScope) { File(tmp.newFolder(), "sg.preferences_pb") })
        val srcSettings = newSettings("srcs")
        srcGames.markCompleted("tutorial-1", LevelResult("tutorial-1", 5, 42L, 1, 2))
        srcGames.markCompleted("tutorial-2", LevelResult("tutorial-2", 5, 30L, 0, 0))
        srcGames.daily.markCleared(LocalDate.of(2026, 3, 1))
        srcGames.daily.markCleared(LocalDate.of(2026, 3, 2))
        srcGames.daily.markCleared(LocalDate.of(2026, 3, 3))
        srcGames.daily.markCleared(LocalDate.of(2026, 3, 10))
        srcSettings.setThemeMode(ThemeMode.DARK)
        srcSettings.setRegionStyle(RegionStyleMode.PATTERNS_ONLY)
        srcSettings.setBoardTheme(BoardTheme.DUSK)
        srcSettings.setSoundEnabled(false)
        srcSettings.setHapticsEnabled(false)
        srcSettings.setDynamicColor(false)
        val json = ByteArrayOutputStream().also { runBlocking { BackupRepository(source, srcGames, srcSettings).exportJson(it, now = 1) } }
            .toString(Charsets.UTF_8)

        val dstGames = GameRepository(PreferenceDataStoreFactory.create(scope = settingsScope) { File(tmp.newFolder(), "dg.preferences_pb") })
        val dstSettings = newSettings("dsts")
        val dst = BackupRepository(target, dstGames, dstSettings)
        dst.importJson(ByteArrayInputStream(json.toByteArray()), isPro = true)

        assertEquals(srcGames.storedResults(), dstGames.storedResults())
        assertEquals(srcGames.completedLevels.first(), dstGames.completedLevels.first())
        assertEquals(srcGames.daily.current(), dstGames.daily.current())
        assertEquals(srcSettings.snapshot(), dstSettings.snapshot())
        assertEquals(source.itemDao().getAll(), target.itemDao().getAll())
    }

    @Test
    fun reExportAfterImport_isIdentical() = runBlocking {
        populate()
        val first = export()
        import(targetRepo, first)
        assertEquals(first, export(targetRepo))
    }

    @Test
    fun emptyBackup_clearsExistingDataAndRestoresNothing() = runBlocking {
        val emptyJson = export() // source is empty
        target.itemDao().insert(Item(title = "to be replaced", createdAt = 1))

        assertEquals(0, import(targetRepo, emptyJson))
        assertEquals(emptyList<Item>(), target.itemDao().getAll())
    }

    @Test
    fun emptyBackup_intoCleanStore() = runBlocking {
        assertEquals(0, import(targetRepo, export()))
        assertEquals(emptyList<Item>(), target.itemDao().getAll())
    }

    @Test
    fun currentFormatVersionBackup_importsAndMatchesExporterOutput() = runBlocking {
        val handWritten = """
            {"format":"${BackupRepository.FORMAT_NAME}","version":${BackupRepository.FORMAT_VERSION},
             "exportedAt":123,"items":[
               {"id":3,"title":"c","createdAt":300},
               {"id":1,"title":"a","createdAt":100}]}
        """.trimIndent()

        assertEquals(2, import(targetRepo, handWritten))
        assertEquals(
            listOf(Item(1, "a", 100), Item(3, "c", 300)),
            target.itemDao().getAll(),
        )

        val exported = JSONObject(export(targetRepo))
        assertEquals(BackupRepository.FORMAT_NAME, exported.getString("format"))
        assertEquals(BackupRepository.FORMAT_VERSION, exported.getInt("version"))
    }
}
