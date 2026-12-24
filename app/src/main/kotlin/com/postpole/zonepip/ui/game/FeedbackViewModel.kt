package com.postpole.zonepip.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.data.BoardTheme
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.ui.pro.ProAccess
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Exposes the sound, haptics, region style and board theme preferences to the game board. */
@HiltViewModel
class FeedbackViewModel @Inject constructor(settings: SettingsRepository, billing: BillingRepository) : ViewModel() {
    val regionStyle: StateFlow<RegionStyleMode> = settings.regionStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RegionStyleMode.COLOURS_PATTERNS)
    val soundEnabled: StateFlow<Boolean> = settings.soundEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val hapticsEnabled: StateFlow<Boolean> = settings.hapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val showTimer: StateFlow<Boolean> = settings.showTimer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** The saved theme while Pro is active; the free default otherwise (a revoked Pro re-locks themes). */
    val boardTheme: StateFlow<BoardTheme> = combine(settings.boardTheme, billing.isPro, ProAccess::effectiveTheme)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BoardTheme.DEFAULT)
}
