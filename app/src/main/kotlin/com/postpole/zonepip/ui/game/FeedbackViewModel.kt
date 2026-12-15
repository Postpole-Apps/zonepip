package com.postpole.zonepip.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Exposes the sound and haptics preferences to the game board. */
@HiltViewModel
class FeedbackViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val regionStyle: StateFlow<RegionStyleMode> = settings.regionStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RegionStyleMode.COLOURS_PATTERNS)
    val soundEnabled: StateFlow<Boolean> = settings.soundEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val hapticsEnabled: StateFlow<Boolean> = settings.hapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
}
