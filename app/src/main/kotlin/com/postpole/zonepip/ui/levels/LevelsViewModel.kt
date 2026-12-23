package com.postpole.zonepip.ui.levels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.analytics.AnalyticsParams
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.DailyPuzzle
import com.postpole.zonepip.engine.Pack
import com.postpole.zonepip.ui.pro.ProAccess
import kotlinx.coroutines.flow.combine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the Daily card shows. */
data class DailyCardState(val size: Int, val clearedToday: Boolean, val streak: Int, val best: Int)

/** A Pro pack on the levels screen. [locked] means Pro is not active (the first levels stay playable). */
data class PackSection(val pack: Pack, val entries: List<LevelEntry>, val locked: Boolean)

data class LevelsUiState(
    val entries: List<LevelEntry>,
    val clearedCount: Int,
    val daily: DailyCardState? = null,
    val packs: List<PackSection> = emptyList(),
) {
    val total: Int get() = entries.size
}

@HiltViewModel
class LevelsViewModel @Inject constructor(
    private val repo: GameRepository,
    private val billing: BillingRepository,
    private val analytics: Analytics,
) : ViewModel() {

    val state: StateFlow<LevelsUiState> = combine(repo.completedLevels, repo.daily.progress, billing.isPro) { done, daily, isPro ->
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
            packSections(done, isPro),
        )
    }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            LevelsUiState(LevelProgress.entries(Catalog.orderedIds, emptySet()), 0, packs = packSections(emptySet(), false)),
        )

    /**
     * Makes [id] the current level (if unlocked), then calls [onReady] so the UI can open the game.
     * A Pro-only pack level without Pro never starts: it calls [onLocked] instead (the UI opens the Pro screen).
     */
    fun open(id: String, onReady: () -> Unit, onLocked: () -> Unit = {}) {
        viewModelScope.launch {
            val pack = Pack.parse(id)?.first
            if (!ProAccess.isLevelUnlocked(id, billing.isPro.value)) {
                if (pack != null) logProTap(ProAccess.featureId(pack))
                onLocked()
                return@launch
            }
            val done = repo.completedLevels.first()
            val ordered = pack?.let(Catalog::packIds) ?: Catalog.orderedIds
            if (LevelProgress.entries(ordered, done).firstOrNull { it.id == id }?.playable != true) return@launch
            repo.setCurrent(id)
            onReady()
        }
    }

    /** The user tapped a locked pack header: record it and let the UI open the Pro screen. */
    fun onPackLockedTap(pack: Pack, onLocked: () -> Unit) {
        logProTap(ProAccess.featureId(pack))
        onLocked()
    }

    private fun logProTap(featureId: String) {
        analytics.logEvent(AnalyticsEvents.PRO_FEATURE_TAP, mapOf(AnalyticsParams.FEATURE_ID to featureId))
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
            val saved = repo.current()?.levelId
            val target = saved?.takeIf { Pack.parse(it) != null && ProAccess.isLevelUnlocked(it, billing.isPro.value) }
                ?: LevelProgress.continueTarget(Catalog.orderedIds, done, saved)
            repo.setCurrent(target)
            onReady()
        }
    }

    private companion object {
        fun packSections(done: Set<String>, isPro: Boolean): List<PackSection> = Pack.entries.map { pack ->
            PackSection(pack, LevelProgress.packEntries(Catalog.packIds(pack), done, isPro), locked = !isPro)
        }
    }
}
