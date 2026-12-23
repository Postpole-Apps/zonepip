package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Currency
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How board regions are told apart. */
enum class RegionStyleMode { COLOURS, COLOURS_PATTERNS, PATTERNS_ONLY }

/** Currency for [locale] (India -> INR), or USD if the locale has no country/currency. */
fun defaultCurrencyFor(locale: Locale): String =
    try {
        Currency.getInstance(locale).currencyCode
    } catch (_: IllegalArgumentException) {
        "USD"
    } catch (_: NullPointerException) {
        "USD"
    }

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    /** Whether to use Material You dynamic colours (Android 12+). */
    val dynamicColor: Flow<Boolean> = dataStore.data.map { it.safe(DYNAMIC_COLOR) ?: true }

    /** Tap sounds on the game board (default on). */
    val soundEnabled: Flow<Boolean> = dataStore.data.map { it.safe(SOUND) ?: true }

    /** Haptic feedback on the game board (default on). */
    val hapticsEnabled: Flow<Boolean> = dataStore.data.map { it.safe(HAPTICS) ?: true }

    /** Region style on the board (default colours + patterns). */
    val regionStyle: Flow<RegionStyleMode> = dataStore.data.map { prefs ->
        prefs.safe(REGION_STYLE)?.let { name -> RegionStyleMode.entries.firstOrNull { it.name == name } }
            ?: RegionStyleMode.COLOURS_PATTERNS
    }

    /** Whether the first-run tutorial has been finished or skipped (default false). */
    val tutorialDone: Flow<Boolean> = dataStore.data.map { it.safe(TUTORIAL_DONE) ?: false }

    val themeMode: Flow<ThemeMode> =dataStore.data.map { prefs ->
        prefs.safe(THEME_MODE)?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.SYSTEM
    }

    /** User's choice, or the device-locale currency until they pick one. */
    val defaultCurrency: Flow<String> = dataStore.data.map { prefs ->
        prefs.safe(DEFAULT_CURRENCY)?.takeIf { isValidCurrency(it) } ?: defaultCurrencyFor(Locale.getDefault())
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[SOUND] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[HAPTICS] = enabled }
    }

    suspend fun setRegionStyle(mode: RegionStyleMode) {
        dataStore.edit { it[REGION_STYLE] = mode.name }
    }

    suspend fun setTutorialDone(done: Boolean) {
        dataStore.edit { it[TUTORIAL_DONE] = done }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    /** Stores [code] (trimmed, upper-cased) if it is a valid ISO 4217 code. Returns true when stored. */
    suspend fun setDefaultCurrency(code: String): Boolean {
        val normalized = code.trim().uppercase(Locale.ROOT)
        if (!isValidCurrency(normalized)) return false
        dataStore.edit { it[DEFAULT_CURRENCY] = normalized }
        return true
    }

    /** Reads [key], treating a value stored under a different type (corrupt/renamed key) as unset. */
    private inline fun <reified T : Any> Preferences.safe(key: Preferences.Key<T>): T? =
        asMap()[key] as? T

    private fun isValidCurrency(code: String): Boolean =
        try {
            Currency.getInstance(code)
            true
        } catch (_: IllegalArgumentException) {
            false
        }

    private companion object {
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val TUTORIAL_DONE = booleanPreferencesKey("tutorial_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REGION_STYLE = stringPreferencesKey("region_style")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
    }
}
