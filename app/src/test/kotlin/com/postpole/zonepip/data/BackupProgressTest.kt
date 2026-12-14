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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class BackupProgressTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var games: GameRepository
    private lateinit var repo: BackupRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        games = GameRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.newFolder(), "g.preferences_pb") })
        repo = BackupRepository(db, games)
    }

    @After
    fun tearDown() {
        db.close()
        scope.cancel()
    }

    private fun export() = ByteArrayOutputStream().also { out -> runBlocking { repo.exportJson(out, now = 1) } }.toString(Charsets.UTF_8)

    private suspend fun import(text: String) = repo.importJson(ByteArrayInputStream(text.toByteArray()))

    @Test
    fun progressRoundTrips() = runBlocking {
        games.markCompleted("tutorial-1")
        games.markCompleted("tutorial-2")
        val json = export()
        games.restoreCompleted(emptySet())

        import(json)

        assertEquals(setOf("tutorial-1", "tutorial-2"), games.completedLevels.first())
    }

    @Test
    fun v1Backup_leavesProgressUntouched() = runBlocking {
        games.markCompleted("tutorial-1")
        import("""{"format":"postpole-backup","version":1,"items":[]}""")
        assertEquals(setOf("tutorial-1"), games.completedLevels.first())
    }

    @Test
    fun unknownLevelIdsAreDropped() = runBlocking {
        import("""{"format":"postpole-backup","version":2,"items":[],"completedLevels":["tutorial-1","bogus"]}""")
        assertEquals(setOf("tutorial-1"), games.completedLevels.first())
    }
}
