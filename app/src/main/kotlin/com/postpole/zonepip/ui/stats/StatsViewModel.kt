package com.postpole.zonepip.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.stats.Stats
import com.postpole.zonepip.stats.StatsCalculator
import com.postpole.zonepip.stats.StatsRepository
import com.postpole.zonepip.stats.StatsState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repo: StatsRepository,
) : ViewModel() {

    val state: StateFlow<StatsState> = repo.state.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        StatsState(StatsCalculator.compute(emptyList()), emptySet()),
    )

    init {
        viewModelScope.launch { repo.reportAchievements() }
    }
}
