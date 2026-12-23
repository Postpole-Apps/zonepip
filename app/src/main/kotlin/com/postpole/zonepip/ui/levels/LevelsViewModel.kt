package com.postpole.zonepip.ui.levels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.DailyPuzzle
import kotlinx.coroutines.flow.combine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the Daily card shows. */
data class DailyCardState(val size: Int, val clearedToday: Boolean, val streak: Int, val best: Int)

data class LevelsUiState(
    val entries: List<LevelEntry>,
    val clearedCount: Int,
    val daily: DailyCardState? = null,
) {
    val total: Int get() = entries.size
}

@HiltViewModel
class LevelsViewModel @Inject constructor(
    private val repo: GameRepository,
) : ViewModel() {

    val state: StateFlow<LevelsUiState> = combine(repo.completedLevels, repo.daily.progress) { done, daily ->
        val entries = LevelProgress.entries(Catalog.orderedIds, done)
        val today = repo.daily.today()
        LevelsUiState(
            entries,
            entries.count { it.status == LevelStatus.CLEARED },
            DailyCardState(
                size = DailyPuzzle.sizeFor(today.dayOfWeek),
                clearedToday = daily.isCleared(today),
                streak = daily.currentStreak(today),
                best = daily.best,
            ),
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LevelsUiState(LevelProgress.entries(Catalog.orderedIds, emptySet()), 0),
        )

    /** Makes [id] the current level (if unlocked), then calls [onReady] so the UI can open the game. */
    fun open(id: String, onReady: () -> Unit) {
        viewModelScope.launch {
            val done = repo.completedLevels.first()
            if (LevelProgress.entries(Catalog.orderedIds, done).firstOrNull { it.id == id }?.playable != true) return@launch
            repo.setCurrent(id)
            onReady()
        }
    }

    /** Opens today's daily level (resuming its autosave if there is one). */
    fun openDaily(onReady: () -> Unit) {
        viewModelScope.launch {
            repo.setCurrent(DailyPuzzle.idFor(repo.daily.today()))
            onReady()
        }
    }

    /** Resumes the saved level, or the first uncleared one. */
    fun continueGame(onReady: () -> Unit) {
        viewModelScope.launch {
            val done = repo.completedLevels.first()
            val target = LevelProgress.continueTarget(Catalog.orderedIds, done, repo.current()?.levelId)
            repo.setCurrent(target)
            onReady()
        }
    }
}
