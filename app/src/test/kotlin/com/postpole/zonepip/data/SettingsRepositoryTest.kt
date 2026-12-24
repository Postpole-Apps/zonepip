package com.postpole.zonepip.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale

class SettingsRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var originalLocale: Locale
    private lateinit var file: File

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
        file = File(tmp.newFolder(), "settings.preferences_pb")
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun TestScope.newStore() = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
    ) { file }

    @Test
    fun lowercaseAndPaddedCodesAreNormalised() = runTest {
        val repo = SettingsRepository(newStore())
        assertTrue(repo.setDefaultCurrency("eur"))
        assertEquals("EUR", repo.defaultCurrency.first())
        assertTrue(repo.setDefaultCurrency(" INR "))
        assertEquals("INR", repo.defaultCurrency.first())
        assertTrue(repo.setDefaultCurrency("inr"))
        assertEquals("INR", repo.defaultCurrency.first())
    }

    @Test
    fun soundAndHapticsDefaultOnAndPersistChanges() = runTest {
        val repo = SettingsRepository(newStore())
        assertTrue(repo.soundEnabled.first())
        assertTrue(repo.hapticsEnabled.first())
        repo.setSoundEnabled(false)
        assertFalse(repo.soundEnabled.first())
        assertTrue(repo.hapticsEnabled.first())
        repo.setHapticsEnabled(false)
        assertFalse(repo.hapticsEnabled.first())
        repo.setSoundEnabled(true)
        assertTrue(repo.soundEnabled.first())
    }

    @Test
    fun assistDefaultsForNewInstall() = runTest {
        val repo = SettingsRepository(newStore())
        assertTrue(repo.autoCross.first())
        assertTrue(repo.highlightMistakes.first())
        assertTrue(repo.showTimer.first())
    }

    @Test
    fun existingPlayerWhoFinishedTutorialGetsAutoCrossOff() = runTest {
        val store = newStore()
        // State written by an older version: tutorial finished, no assist keys.
        store.edit { it[booleanPreferencesKey("tutorial_done")] = true }
        val repo = SettingsRepository(store)
        assertFalse(repo.autoCross.first())
        assertTrue(repo.highlightMistakes.first())
        assertTrue(repo.showTimer.first())
        // Replaying the tutorial must not flip it on.
        repo.setTutorialDone(true)
        assertFalse(repo.autoCross.first())
    }

    @Test
    fun newInstallKeepsAutoCrossOnAfterFinishingTutorial() = runTest {
        val repo = SettingsRepository(newStore())
        assertTrue(repo.autoCross.first())
        repo.setTutorialDone(true)
        assertTrue(repo.autoCross.first())
    }

    @Test
    fun assistSwitchesPersistIndependently() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val first = SettingsRepository(openStore(scope))
        first.setAutoCross(false)
        first.setHighlightMistakes(false)
        first.setShowTimer(false)
        scope.cancel()

        val scope2 = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val second = SettingsRepository(openStore(scope2))
        assertFalse(second.autoCross.first())
        assertFalse(second.highlightMistakes.first())
        assertFalse(second.showTimer.first())
        second.setShowTimer(true)
        assertTrue(second.showTimer.first())
        assertFalse(second.autoCross.first())
        assertFalse(second.highlightMistakes.first())
        scope2.cancel()
    }

    @Test
    fun regionStyleDefaultsToColoursPlusPatternsAndPersistsEachStyle() = runTest {
        val repo = SettingsRepository(newStore())
        assertEquals(RegionStyleMode.COLOURS_PATTERNS, repo.regionStyle.first())
        RegionStyleMode.entries.forEach { mode ->
            repo.setRegionStyle(mode)
            assertEquals(mode, repo.regionStyle.first())
        }
    }

    @Test
    fun invalidCodesAreRejectedAndPreviousValueKept() = runTest {
        val repo = SettingsRepository(newStore())
        assertTrue(repo.setDefaultCurrency("GBP"))
        for (bad in listOf("XXXX", "", "12", "US")) {
            assertFalse("rejected: $bad", repo.setDefaultCurrency(bad))
            assertEquals("GBP", repo.defaultCurrency.first())
        }
    }

    @Test
    fun corruptedStoredValueFallsBackToLocaleDefault() = runTest {
        val store = newStore()
        val key = stringPreferencesKey("default_currency")
        store.edit { it[key] = "???" }
        val repo = SettingsRepository(store)
        assertEquals("USD", repo.defaultCurrency.first())
        store.edit { it[key] = "" }
        assertEquals("USD", repo.defaultCurrency.first())
    }

    @Test
    fun unsetValueEmitsLocaleDefault() = runTest {
        Locale.setDefault(Locale.JAPAN)
        assertEquals("JPY", SettingsRepository(newStore()).defaultCurrency.first())
    }

    /** Opens a fresh DataStore over the same file in its own scope; cancelling the scope simulates a process restart. */
    private fun openStore(scope: CoroutineScope) = PreferenceDataStoreFactory.create(scope = scope) { file }

    @Test
    fun firstLaunchDefaults() = runTest {
        val repo = SettingsRepository(newStore())
        assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
        assertTrue(repo.dynamicColor.first())
        assertEquals("USD", repo.defaultCurrency.first())
    }

    @Test
    fun settingsSurviveRestart() = runTest {
        val firstScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val first = SettingsRepository(openStore(firstScope))
        first.setThemeMode(ThemeMode.DARK)
        first.setDynamicColor(false)
        assertTrue(first.setDefaultCurrency("INR"))
        firstScope.cancel()

        val secondScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val second = SettingsRepository(openStore(secondScope))
        assertEquals(ThemeMode.DARK, second.themeMode.first())
        assertFalse(second.dynamicColor.first())
        assertEquals("INR", second.defaultCurrency.first())
        secondScope.cancel()
    }

    @Test
    fun unknownThemeValueFallsBackToSystem() = runTest {
        val store = newStore()
        store.edit { it[stringPreferencesKey("theme_mode")] = "NEON" }
        assertEquals(ThemeMode.SYSTEM, SettingsRepository(store).themeMode.first())
    }

    @Test
    fun wrongTypeStoredValuesFallBackToDefaults() = runTest {
        val store = newStore()
        store.edit {
            it[intPreferencesKey("theme_mode")] = 7
            it[intPreferencesKey("dynamic_color")] = 3
            it[intPreferencesKey("default_currency")] = 9
        }
        val repo = SettingsRepository(store)
        assertEquals(ThemeMode.SYSTEM, repo.themeMode.first())
        assertTrue(repo.dynamicColor.first())
        assertEquals("USD", repo.defaultCurrency.first())
    }

    @Test
    fun defaultCurrencyForLocales() {
        assertEquals("INR", defaultCurrencyFor(Locale("en", "IN")))
        assertEquals("USD", defaultCurrencyFor(Locale("en")))
        assertEquals("USD", defaultCurrencyFor(Locale.ROOT))
        assertEquals("USD", defaultCurrencyFor(Locale.US))
        assertEquals("JPY", defaultCurrencyFor(Locale.JAPAN))
    }
}
