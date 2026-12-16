package com.postpole.zonepip.ui.tutorial

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.engine.Cell
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class TutorialViewModelTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private class Recording : Analytics {
        val names = mutableListOf<String>()
        override fun logEvent(name: String, params: Map<String, Any>) {
            names += name
        }
        override fun setUserProperty(name: String, value: String?) = Unit
        override fun logScreenView(screenName: String) = Unit
        override fun recordNonFatal(throwable: Throwable) = Unit
    }

    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(tmp.newFolder(), "settings.preferences_pb")
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.setup(): Triple<TutorialViewModel, SettingsRepository, Recording> {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
        ) { file }
        val settings = SettingsRepository(store)
        val analytics = Recording()
        return Triple(TutorialViewModel(settings, analytics), settings, analytics)
    }

    @Test
    fun flagDefaultsToFalse() = runTest {
        val (_, settings, _) = setup()
        assertFalse(settings.tutorialDone.first())
    }

    @Test
    fun skipSetsTheFlagAndLogsSkip() = runTest {
        val (vm, settings, analytics) = setup()
        vm.start()
        vm.skip()
        assertTrue(settings.tutorialDone.first())
        assertEquals(listOf(AnalyticsEvents.TUTORIAL_START, AnalyticsEvents.TUTORIAL_STEP, AnalyticsEvents.TUTORIAL_SKIP), analytics.names)
    }

    @Test
    fun finishingSetsTheFlagAndLogsComplete() = runTest {
        val (vm, settings, analytics) = setup()
        vm.start()
        for (step in TutorialSteps.all) {
            for (action in step.actions) {
                when (action) {
                    is TutorialAction.Place -> vm.onCell(action.cell)
                    is TutorialAction.Note -> vm.onCell(action.cell)
                    TutorialAction.Undo -> vm.onUndo()
                }
            }
        }
        assertTrue(vm.state.value.finished)
        assertTrue(settings.tutorialDone.first())
        assertEquals(1, analytics.names.count { it == AnalyticsEvents.TUTORIAL_COMPLETE })
        assertEquals(TutorialSteps.all.size, analytics.names.count { it == AnalyticsEvents.TUTORIAL_STEP })
    }

    @Test
    fun wrongMoveKeepsStepShowsHintAndLeavesFlagUnset() = runTest {
        val (vm, settings, _) = setup()
        vm.start()
        vm.onCell(Cell(3, 3))
        assertEquals(0, vm.state.value.stepIndex)
        assertEquals(TutorialHint.WRONG_CELL, vm.state.value.hint)
        assertFalse(settings.tutorialDone.first())
    }
}
