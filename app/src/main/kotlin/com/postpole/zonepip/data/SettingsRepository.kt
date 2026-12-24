package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Currency
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How board regions are told apart. */
enum class RegionStyleMode { COLOURS, COLOURS_PATTERNS, PATTERNS_ONLY }

/** Board colour set and marker shape. [CLASSIC] is the free default; the rest need Pro. */
enum class BoardTheme(val isPro: Boolean) {
    CLASSIC(false),
    DUSK(true),
    TIDE(true),
    GROVE(true),
    ;

    companion object {
        val DEFAULT = CLASSIC
    }
}

/** Currency for [locale] (India -> INR), or USD if the locale has no country/currency. */
fun defaultCurrencyFor(locale: Locale): String =
    try {
        Currency.getInstance(locale).currencyCode
    } catch (_: IllegalArgumentException) {
        "USD"
    } catch (_: NullPointerException) {
        "USD"
    }

/** The settings a backup carries; a null field means "not present" (left unchanged on restore). */
data class SettingsSnapshot(
    val themeMode: ThemeMode? = null,
    val regionStyle: RegionStyleMode? = null,
    val boardTheme: BoardTheme? = null,
    val soundEnabled: Boolean? = null,
    val hapticsEnabled: Boolean? = null,
    val dynamicColor: Boolean? = null,
)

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

    /**
     * The theme the player picked. It is kept even if Pro is revoked (the UI only applies it while
     * Pro is active), so buying again brings it back.
     */
    val boardTheme: Flow<BoardTheme> = dataStore.data.map { prefs ->
        prefs.safe(BOARD_THEME)?.let { name -> BoardTheme.entries.firstOrNull { it.name == name } } ?: BoardTheme.DEFAULT
    }

    /** Whether the first-run tutorial has been finished or skipped (default false). */
    val tutorialDone: Flow<Boolean> = dataStore.data.map { it.safe(TUTORIAL_DONE) ?: false }

    /**
     * Shows ruled-out cells on the board. Default on for new installs; off for installs that had
     * already finished the tutorial before this setting existed (so existing players see no change).
     * [setTutorialDone] pins the default the first time the tutorial is finished, so a new install
     * keeps "on" afterwards.
     */
    val autoCross: Flow<Boolean> = dataStore.data.map { it.safe(AUTO_CROSS) ?: !(it.safe(TUTORIAL_DONE) ?: false) }

    /** Outline clashing markers in red (default on). */
    val highlightMistakes: Flow<Boolean> = dataStore.data.map { it.safe(HIGHLIGHT_MISTAKES) ?: true }

    /** Show the running timer on the game screen (default on). Time is recorded either way. */
    val showTimer: Flow<Boolean> = dataStore.data.map { it.safe(SHOW_TIMER) ?: true }

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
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

    /** Stores the theme. Callers must check Pro first (see ProAccess); this just persists the choice. */
    suspend fun setBoardTheme(theme: BoardTheme) {
        dataStore.edit { it[BOARD_THEME] = theme.name }
    }

    suspend fun setTutorialDone(done: Boolean) {
        dataStore.edit {
            // Pin the auto-cross default before the tutorial flag changes (see [autoCross]).
            if (it.safe(AUTO_CROSS) == null) it[AUTO_CROSS] = !(it.safe(TUTORIAL_DONE) ?: false)
            it[TUTORIAL_DONE] = done
        }
    }

    suspend fun setAutoCross(enabled: Boolean) {
        dataStore.edit { it[AUTO_CROSS] = enabled }
    }

    suspend fun setHighlightMistakes(enabled: Boolean) {
        dataStore.edit { it[HIGHLIGHT_MISTAKES] = enabled }
    }

    suspend fun setShowTimer(enabled: Boolean) {
        dataStore.edit { it[SHOW_TIMER] = enabled }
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

    /** The backed-up settings as currently stored (defaults filled in). */
    suspend fun snapshot() = SettingsSnapshot(
        themeMode = themeMode.first(),
        regionStyle = regionStyle.first(),
        boardTheme = boardTheme.first(),
        soundEnabled = soundEnabled.first(),
        hapticsEnabled = hapticsEnabled.first(),
        dynamicColor = dynamicColor.first(),
    )

    /** Writes the non-null fields of [s] in one edit. Callers decide what a non-Pro device may store. */
    suspend fun restore(s: SettingsSnapshot) {
        dataStore.edit {
            s.themeMode?.let { v -> it[THEME_MODE] = v.name }
            s.regionStyle?.let { v -> it[REGION_STYLE] = v.name }
            s.boardTheme?.let { v -> it[BOARD_THEME] = v.name }
            s.soundEnabled?.let { v -> it[SOUND] = v }
            s.hapticsEnabled?.let { v -> it[HAPTICS] = v }
            s.dynamicColor?.let { v -> it[DYNAMIC_COLOR] = v }
        }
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
        val AUTO_CROSS = booleanPreferencesKey("assist_auto_cross")
        val HIGHLIGHT_MISTAKES = booleanPreferencesKey("assist_highlight_mistakes")
        val SHOW_TIMER = booleanPreferencesKey("assist_show_timer")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REGION_STYLE = stringPreferencesKey("region_style")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
    }
}
