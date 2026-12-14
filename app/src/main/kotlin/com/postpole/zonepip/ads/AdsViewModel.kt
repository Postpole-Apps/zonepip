package com.postpole.zonepip.ads

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AdsViewModel @Inject constructor(private val ads: AdsRepository) : ViewModel() {
    /** Starts false so Pro users never see an ad slot flash before the entitlement loads. */
    val showAds: StateFlow<Boolean> = ads.showAds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun onLevelCleared(levelKey: String) = ads.onLevelCleared(levelKey)

    @Composable
    fun Banner() = ads.Banner()
}
