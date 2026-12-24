package com.postpole.zonepip.ui.game

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.postpole.zonepip.analytics.NoOpAnalytics
import com.postpole.zonepip.data.GameRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Pro gating of pack levels in the game screen's view model. */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelProGateTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var file: File
    private val scopes = ArrayList<CoroutineScope>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        file = File(tmp.newFolder(), "game.preferences_pb")
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        Dispatchers.resetMain()
    }

    private fun repo(): GameRepository {
        val scope = CoroutineScope(UnconfinedTestDispatcher())
        scopes += scope
        return GameRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
    }

    private suspend fun GameViewModel.loaded(): GameUiState =
        withContext(Dispatchers.Default) { withTimeout(60_000) { state.first { it != null }!! } }

    @Test
    fun freeUser_resumesPreviewPackLevel_andNextIsOfferedOnlyInsideThePreview() = runTest {
        val repo = repo()
        repo.setCurrent("large-2")
        val second = GameViewModel(repo, NoOpAnalytics, MutableStateFlow(false), System::currentTimeMillis).loaded()
        assertEquals("large-2", second.levelId)
        assertTrue(second.hasNext)

        repo.setCurrent("large-3")
        val last = GameViewModel(repo, NoOpAnalytics, MutableStateFlow(false), System::currentTimeMillis).loaded()
        assertEquals("large-3", last.levelId)
        assertFalse("large-4 is Pro-only", last.hasNext)
    }

    @Test
    fun proUser_opensAnyPackLevel_andNextContinuesPastThePreview() = runTest {
        val repo = repo()
        repo.setCurrent("expert-5")
        val s = GameViewModel(repo, NoOpAnalytics, MutableStateFlow(true), System::currentTimeMillis).loaded()
        assertEquals("expert-5", s.levelId)
        assertTrue(s.hasNext)
    }
}
