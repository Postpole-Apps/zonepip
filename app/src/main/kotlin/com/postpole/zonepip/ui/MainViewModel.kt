package com.postpole.zonepip.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.data.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ThemeState(val mode: ThemeMode = ThemeMode.SYSTEM, val dynamicColor: Boolean = true)

/** Activity-level state: theme for [com.postpole.zonepip.ui.theme.ZonepipTheme] and screen-view logging. */
@HiltViewModel
class MainViewModel @Inject constructor(
    settings: SettingsRepository,
    private val analytics: Analytics,
) : ViewModel() {

    val theme: StateFlow<ThemeState> = combine(settings.themeMode, settings.dynamicColor, ::ThemeState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeState())

    private val replay = MutableStateFlow(false)

    /** True while the tutorial should show: first launch (flag unset) or a replay; null while loading. */
    val showTutorial: StateFlow<Boolean?> = combine(settings.tutorialDone, replay) { done, r -> !done || r }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun replayTutorial() {
        replay.value = true
    }

    fun tutorialExited() {
        replay.value = false
    }

    fun onScreen(route: String) {
        analytics.logScreenView(route)
        if (route == Routes.PRO) analytics.logEvent(AnalyticsEvents.PRO_SCREEN_VIEW)
        if (route == Routes.STATS) analytics.logEvent(AnalyticsEvents.STATS_VIEW)
    }
}
