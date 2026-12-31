package com.postpole.zonepip.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.stats.LevelResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class BackupV3Test {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var games: GameRepository
    private lateinit var settings: SettingsRepository
    private lateinit var repo: BackupRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        games = GameRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "g.preferences_pb") })
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "s.preferences_pb") })
        repo = BackupRepository(db, games, settings)
    }

    @After
    fun tearDown() {
        db.close()
        scope.cancel()
    }

    private suspend fun import(text: String, isPro: Boolean = false) =
        repo.importJson(ByteArrayInputStream(text.toByteArray()), isPro)

    private fun file(version: Int, extra: String = "") =
        """{"format":"postpole-backup","version":$version,"exportedAt":1,"items":[]$extra}"""

    private fun rejected(text: String) {
        assertThrows(InvalidBackupException::class.java) { runBlocking { import(text) } }
    }

    @Test
    fun v1AndV2Files_stillImportAndLeaveOtherDataUntouched() = runBlocking {
        games.markCompleted("tutorial-1", LevelResult("tutorial-1", 5, 10L, 0, 0))
        games.daily.markCleared(LocalDate.of(2026, 1, 1))
        settings.setThemeMode(ThemeMode.DARK)

        import(file(1))
        import(file(2, ""","completedLevels":["tutorial-2"]"""))

        assertEquals(setOf("tutorial-1", "tutorial-2"), games.completedLevels.first())
        assertEquals(1, games.storedResults().size)
        assertEquals(1, games.daily.current().clearedDates.size)
        assertEquals(ThemeMode.DARK, settings.themeMode.first())
    }

    @Test
    fun v2File_ignoresV3FieldsIfPresent() = runBlocking {
        import(file(2, ""","settings":{"themeMode":"DARK"}"""))
        assertEquals(ThemeMode.SYSTEM, settings.themeMode.first())
    }

    @Test
    fun newerVersion_isRejected() {
        rejected(file(BackupRepository.FORMAT_VERSION + 1))
    }

    @Test
    fun mergeKeepsLowerTime() = runBlocking {
        games.markCompleted("tutorial-1", LevelResult("tutorial-1", 5, 50L, 1, 1))
        games.markCompleted("tutorial-2", LevelResult("tutorial-2", 5, 20L, 0, 0))
        import(
            file(
                3,
                ""","levelResults":[
                {"levelId":"tutorial-1","size":5,"seconds":30,"hints":0,"undos":0},
                {"levelId":"tutorial-2","size":5,"seconds":99,"hints":3,"undos":3}]""",
            ),
        )
        val byId = games.storedResults().associateBy { it.levelId }
        assertEquals(30L, byId.getValue("tutorial-1").seconds)
        assertEquals(20L, byId.getValue("tutorial-2").seconds)
    }

    @Test
    fun streakIsRecomputedFromDates_andBestIsTheLarger() = runBlocking {
        games.daily.markCleared(LocalDate.of(2026, 5, 1))
        import(
            file(
                3,
                ""","daily":{"clearedDates":["2026-05-02","2026-05-03","2026-05-04"],
                "streak":99,"bestStreak":2,"lastCleared":"2026-05-04"}""",
            ),
        )
        val p = games.daily.current()
        assertEquals(4, p.clearedDates.size)
        assertEquals(4, p.streak)
        assertEquals(4, p.best)
        assertEquals(LocalDate.of(2026, 5, 4), p.lastCleared)
    }

    @Test
    fun backedUpBestStreak_isKeptWhenLarger() = runBlocking {
        import(file(3, ""","daily":{"clearedDates":["2026-05-02"],"streak":1,"bestStreak":30}"""))
        assertEquals(1, games.daily.current().streak)
        assertEquals(30, games.daily.current().best)
    }

    @Test
    fun proBoardTheme_fallsBackToDefaultWhenNotPro() = runBlocking {
        val json = file(3, ""","settings":{"boardTheme":"TIDE","themeMode":"LIGHT"}""")
        import(json, isPro = false)
        assertEquals(BoardTheme.DEFAULT, settings.boardTheme.first())
        assertEquals(ThemeMode.LIGHT, settings.themeMode.first())
        import(json, isPro = true)
        assertEquals(BoardTheme.TIDE, settings.boardTheme.first())
    }

    @Test
    fun unknownEnumValuesAndLevelIds_areDropped() = runBlocking {
        settings.setThemeMode(ThemeMode.DARK)
        import(
            file(
                3,
                ""","levelResults":[{"levelId":"nope","seconds":1},{"levelId":"tutorial-1","seconds":2}],
                "settings":{"themeMode":"PURPLE","regionStyle":"WAT","soundEnabled":false}""",
            ),
        )
        assertEquals(listOf("tutorial-1"), games.storedResults().map { it.levelId })
        assertEquals(ThemeMode.DARK, settings.themeMode.first())
        assertEquals(RegionStyleMode.COLOURS_PATTERNS, settings.regionStyle.first())
        assertEquals(false, settings.soundEnabled.first())
    }

    @Test
    fun oversizeArrays_areRejected() {
        val results = (0..BackupRepository.MAX_RESULTS).joinToString(",") { """{"levelId":"tutorial-1","seconds":1}""" }
        rejected(file(3, ""","levelResults":[$results]"""))
        val dates = (0..BackupRepository.MAX_DATES).joinToString(",") { "\"2026-01-01\"" }
        rejected(file(3, ""","daily":{"clearedDates":[$dates],"streak":0,"bestStreak":0}"""))
    }

    @Test
    fun invalidFields_failTheWholeImportAndWriteNothing() = runBlocking {
        db.itemDao().insert(Item(title = "keep", createdAt = 1))
        games.markCompleted("tutorial-1")
        settings.setThemeMode(ThemeMode.DARK)
        val bad = file(
            3,
            ""","completedLevels":["tutorial-2"],
            "levelResults":[{"levelId":"tutorial-2","seconds":-5}],
            "settings":{"themeMode":"LIGHT"}""",
        )
        rejected(bad)
        rejected(file(3, ""","completedLevels":["tutorial-2"],"daily":{"clearedDates":["not-a-date"],"streak":1,"bestStreak":1}"""))
        rejected(file(3, ""","completedLevels":["tutorial-2"],"settings":{"soundEnabled":"yes"}"""))

        assertEquals(listOf("keep"), db.itemDao().getAll().map { it.title })
        assertEquals(setOf("tutorial-1"), games.completedLevels.first())
        assertEquals(emptyList<LevelResult>(), games.storedResults())
        assertEquals(ThemeMode.DARK, settings.themeMode.first())
    }
}
