package com.postpole.zonepip.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.postpole.zonepip.analytics.Analytics
import com.postpole.zonepip.analytics.AnalyticsEvents
import com.postpole.zonepip.analytics.AnalyticsParams
import com.postpole.zonepip.billing.BillingRepository
import com.postpole.zonepip.data.DailyProgress
import com.postpole.zonepip.nudge.ProNudgeRepository
import com.postpole.zonepip.ui.pro.ProAccess
import kotlinx.coroutines.withTimeoutOrNull
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.engine.DailyPuzzle
import com.postpole.zonepip.stats.LevelResult
import java.time.LocalDate
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.CatalogLevel
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Conflict
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Hint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import com.postpole.zonepip.data.SettingsRepository
import com.postpole.zonepip.engine.touching
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Current and best daily streak, in days. */
data class DailyStreaks(val current: Int, val best: Int)

/** Everything the board UI needs for one frame. */
data class GameUiState(
    val levelId: String,
    val title: String,
    val size: Int,
    /** Region id per cell, row-major. */
    val regions: List<Int>,
    /** Cell state per cell, row-major. */
    val cells: List<CellState>,
    /** Markers that break a rule right now. */
    val conflictCells: Set<Cell>,
    val canUndo: Boolean,
    val solved: Boolean,
    val hint: Hint?,
    val hasNext: Boolean,
    /** Set for the daily level: the streaks to show (updated when it is cleared). */
    val daily: DailyStreaks? = null,
    /** Cells shown as ruled out; always empty while auto-cross is off. */
    val blockedCells: Set<Cell> = emptySet(),
    /** When the level was opened (ms), for the on-screen timer. */
    val startedAtMs: Long = 0L,
    /** When the level was cleared (ms), or null while it is being played. */
    val endedAtMs: Long? = null,
    /** True while the cleared card carries a Pro nudge. */
    val showProNudge: Boolean = false,
) {
    fun stateAt(cell: Cell): CellState = cells[cell.row * size + cell.col]
    fun regionAt(cell: Cell): Int = regions[cell.row * size + cell.col]
}

/** Presentation-only assist switches that shape [GameUiState]; they never change engine state. */
data class AssistSettings(
    val autoCross: Boolean = true,
    val highlightMistakes: Boolean = true,
)

@HiltViewModel
class GameViewModel internal constructor(
    private val repo: GameRepository,
    private val analytics: Analytics,
    /** The Pro entitlement; pack levels beyond the free preview only open while it is true. */
    private val isPro: StateFlow<Boolean>,
    /** Clock for play time; replaced in tests. */
    private val nowMs: () -> Long,
    assistSettings: Flow<AssistSettings> = flowOf(AssistSettings()),
    /** Null in tests that don't exercise Pro nudges. */
    private val nudges: ProNudgeRepository? = null,
) : ViewModel() {

    @Inject
    constructor(
        repo: GameRepository,
        analytics: Analytics,
        billing: BillingRepository,
        settings: SettingsRepository,
        nudges: ProNudgeRepository,
    ) : this(
        repo, analytics, billing.isPro, System::currentTimeMillis,
        combine(settings.autoCross, settings.highlightMistakes, ::AssistSettings),
        nudges,
    )

    internal constructor(repo: GameRepository, analytics: Analytics, billing: BillingRepository) :
        this(repo, analytics, billing.isPro, System::currentTimeMillis)

    internal constructor(repo: GameRepository, analytics: Analytics, assist: Flow<AssistSettings>) :
        this(repo, analytics, MutableStateFlow(false), System::currentTimeMillis, assist)

    internal constructor(repo: GameRepository, analytics: Analytics, nowMs: () -> Long) :
        this(repo, analytics, MutableStateFlow(false), nowMs)

    internal constructor(repo: GameRepository, analytics: Analytics) :
        this(repo, analytics, MutableStateFlow(false), System::currentTimeMillis)


    private val _state = MutableStateFlow<GameUiState?>(null)

    /** Null while the level is loading. */
    val state: StateFlow<GameUiState?> = _state

    private var board: GameBoard? = null
    private var current: CatalogLevel? = null
    private var hint: Hint? = null

    /** Date of the open daily level, null for catalog levels. */
    private var dailyDate: LocalDate? = null
    private var streaks: DailyStreaks? = null

    // Per-level play stats for analytics; reset whenever a level is opened.
    private var startedAtMs = 0L
    private var hintsUsed = 0
    private var undoCount = 0
    private var cleared = false
    private var endedAtMs: Long? = null

    /** Whether the card of the level just cleared carries the nudge. Hidden at once if Pro arrives. */
    private var nudgeOnCard = false

    /** Latest assist switches; a change re-publishes the open board immediately. */
    private var assist = AssistSettings()

    init {
        viewModelScope.launch { isPro.collect { publish() } }
        viewModelScope.launch {
            assistSettings.collect {
                assist = it
                publish()
            }
        }
        viewModelScope.launch {
            val saved = repo.current()
            val savedDaily = saved?.levelId?.let(DailyPuzzle::dateOf)
            if (savedDaily != null && savedDaily == repo.daily.today()) {
                // Today's daily game: resume its autosave. A daily from an earlier date is dropped.
                openDaily(savedDaily, saved.board, announce = false)
                return@launch
            }
            val done = repo.completedLevels.first()
            // A saved Pro-only level resumes only while Pro is active (see awaitPro); otherwise start from the free sequence.
            val savedId = saved?.levelId?.takeIf {
                it in Catalog.allIds && (ProAccess.isLevelUnlocked(it, isPro = false) || awaitPro())
            }
            val id = savedId
                ?: Catalog.orderedIds.firstOrNull { it !in done }
                ?: Catalog.orderedIds.first()
            val resumed = id == saved?.levelId
            open(id, if (resumed) saved.board else null, announce = !resumed)
        }
    }

    /**
     * True once Pro is active. The entitlement is read from disk shortly after the app starts, so
     * wait briefly before deciding a player has no Pro (only reached when resuming a Pro-only level).
     */
    private suspend fun awaitPro(): Boolean = withTimeoutOrNull(PRO_WAIT_MS) { isPro.first { it } } ?: false

    private suspend fun openDaily(date: LocalDate, encodedBoard: String?, announce: Boolean) {
        val daily = withContext(Dispatchers.Default) { DailyPuzzle.generate(date) }
        val level = CatalogLevel(daily.id, "Daily", null, daily.level)
        dailyDate = date
        begin(level, encodedBoard)
        if (announce) {
            analytics.logEvent(
                AnalyticsEvents.DAILY_START,
                mapOf(AnalyticsParams.LEVEL_ID to level.id, AnalyticsParams.SIZE to level.level.size),
            )
        }
    }

    /** [announce] is false when resuming an autosaved game, so `level_start` isn't logged twice. */
    private suspend fun open(id: String, encodedBoard: String?, announce: Boolean) {
        if (!ProAccess.isLevelUnlocked(id, isPro.value)) return
        val level = withContext(Dispatchers.Default) { Catalog.byId(id) } ?: return
        dailyDate = null
        begin(level, encodedBoard)
        if (announce) {
            analytics.logEvent(
                AnalyticsEvents.LEVEL_START,
                mapOf(
                    AnalyticsParams.LEVEL_ID to level.id,
                    AnalyticsParams.SIZE to level.level.size,
                    AnalyticsParams.BAND to (level.difficulty?.name?.lowercase() ?: "tutorial"),
                ),
            )
        }
    }

    private suspend fun begin(level: CatalogLevel, encodedBoard: String?) {
        val restored = encodedBoard?.let { GameBoard.decode(level.level, it) }?.takeUnless { it.isSolved() }
        current = level
        board = restored ?: GameBoard(level.level)
        hint = null
        startedAtMs = nowMs()
        hintsUsed = 0
        undoCount = 0
        cleared = false
        endedAtMs = null
        nudgeOnCard = false
        streaks = dailyDate?.let { streaksFor(repo.daily.current(), it) }
        repo.setCurrent(level.id)
        publish()
    }

    private fun streaksFor(p: DailyProgress, today: LocalDate) = DailyStreaks(p.currentStreak(today), p.best)

    private fun secondsPlayed(): Long = ((nowMs() - startedAtMs) / 1000).coerceAtLeast(0)

    internal fun onClearedForTest() = onCleared()

    /** Leaving the screen with an uncleared level counts as abandoning it. */
    override fun onCleared() {
        val level = current
        if (level != null && !cleared && _state.value?.solved != true) {
            analytics.logEvent(
                AnalyticsEvents.LEVEL_ABANDON,
                mapOf(AnalyticsParams.LEVEL_ID to level.id, AnalyticsParams.SECONDS to secondsPlayed()),
            )
        }
    }

    /** Tap: cycles empty, "not here" note, marker, empty. */
    fun tap(cell: Cell) = act { it.cycle(cell) }

    /** Long press: place a marker directly, or clear it if one is already there. */
    fun longPress(cell: Cell) = act {
        if (it.stateAt(cell) == CellState.MARKER) it.clear(cell) else it.place(cell)
    }

    fun undo() = act {
        val undone = it.undo()
        if (undone) undoCount++
        undone
    }

    fun restart() {
        if (_state.value?.solved == true) return
        val level = current ?: return
        act {
            it.restart()
            true
        }
        analytics.logEvent(AnalyticsEvents.LEVEL_RESTART, mapOf(AnalyticsParams.LEVEL_ID to level.id))
    }

    /** Shows a hint on the board; the next action removes it. */
    fun showHint() {
        val b = board ?: return
        if (_state.value?.solved == true) return
        hint = b.hint()
        publish()
        val level = current ?: return
        if (hint != null) {
            hintsUsed++
            analytics.logEvent(AnalyticsEvents.HINT_USED, mapOf(AnalyticsParams.LEVEL_ID to level.id))
        }
    }

    /** "See Pro" on the nudge. The caller navigates to the Pro screen. */
    fun onNudgeSeePro() = closeNudge(ACTION_SEE_PRO)

    /** "Not now" on the nudge: no further nudge for 14 days. */
    fun onNudgeDismiss() {
        if (!closeNudge(ACTION_DISMISS)) return
        val n = nudges ?: return
        viewModelScope.launch { n.onDismissed() }
    }

    private fun closeNudge(action: String): Boolean {
        if (!nudgeOnCard) return false
        nudgeOnCard = false
        analytics.logEvent(AnalyticsEvents.PRO_NUDGE_TAP, mapOf(AnalyticsParams.ACTION to action))
        publish()
        return true
    }

    /** Called once per clear, after the clear is saved: decides, records and shows the nudge. */
    private suspend fun maybeNudge(level: CatalogLevel, daily: Boolean) {
        val n = nudges ?: return
        val tutorial = !daily && Catalog.tutorial.any { it.id == level.id }
        val total = repo.completedLevels.first().size
        if (n.onLevelCleared(isPro.value, tutorial, total) && current?.id == level.id) {
            nudgeOnCard = true
            analytics.logEvent(AnalyticsEvents.PRO_NUDGE_SHOWN)
            publish()
        }
    }

    fun nextLevel() {
        val id = nextPlayableId() ?: return
        viewModelScope.launch { open(id, null, announce = true) }
    }

    /** The level after the current one, unless it is Pro-only and Pro is not active. */
    private fun nextPlayableId(): String? =
        current?.id?.let(Catalog::nextId)?.takeIf { ProAccess.isLevelUnlocked(it, isPro.value) }

    private fun act(action: (GameBoard) -> Boolean) {
        val b = board ?: return
        if (_state.value?.solved == true) return
        action(b)
        hint = null
        if (b.isSolved() && endedAtMs == null) endedAtMs = nowMs()
        publish()
        val level = current ?: return
        val date = dailyDate
        if (b.isSolved()) {
            cleared = true
            if (date == null) {
                analytics.logEvent(
                    AnalyticsEvents.LEVEL_COMPLETE,
                    mapOf(
                        AnalyticsParams.LEVEL_ID to level.id,
                        AnalyticsParams.SECONDS to secondsPlayed(),
                        AnalyticsParams.HINTS_USED to hintsUsed,
                        AnalyticsParams.UNDO_COUNT to undoCount,
                    ),
                )
            }
        }
        val seconds = secondsPlayed()
        val hints = hintsUsed
        val undos = undoCount
        viewModelScope.launch {
            if (b.isSolved()) {
                if (date == null) {
                    repo.markCompleted(level.id, LevelResult(level.id, b.level.size, seconds, hints, undos))
                    maybeNudge(level, daily = false)
                } else {
                    val progress = repo.daily.markCleared(date)
                    repo.clearBoard()
                    val s = streaksFor(progress, date)
                    streaks = s
                    publish()
                    analytics.logEvent(
                        AnalyticsEvents.DAILY_COMPLETE,
                        mapOf(
                            AnalyticsParams.LEVEL_ID to level.id,
                            AnalyticsParams.SECONDS to secondsPlayed(),
                            AnalyticsParams.STREAK to s.current,
                        ),
                    )
                    maybeNudge(level, daily = true)
                }
            } else {
                repo.saveBoard(level.id, b.encode())
            }
        }
    }

    private fun publish() {
        val b = board ?: return
        val level = current ?: return
        val n = b.level.size
        val conflicts = b.conflicts().flatMap {
            when (it) {
                is Conflict.Row -> it.cells
                is Conflict.Column -> it.cells
                is Conflict.Region -> it.cells
                is Conflict.Touch -> listOf(it.a, it.b)
            }
        }.toSet()
        _state.value = GameUiState(
            levelId = level.id,
            title = level.title,
            size = n,
            regions = (0 until n * n).map { b.level.regionOf(it / n, it % n) },
            cells = (0 until n * n).map { b.stateAt(Cell(it / n, it % n)) },
            conflictCells = if (assist.highlightMistakes) conflicts else emptySet(),
            canUndo = b.canUndo,
            solved = b.isSolved(),
            hint = hint,
            hasNext = dailyDate == null && nextPlayableId() != null,
            daily = streaks,
            blockedCells = if (assist.autoCross) ruledOut(b) else emptySet(),
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            showProNudge = nudgeOnCard && b.isSolved() && !isPro.value,
        )
    }

    /** Empty cells that share a row, column or region with a marker, or touch one (diagonals too). */
    private fun ruledOut(b: GameBoard): Set<Cell> {
        val markers = b.markers()
        if (markers.isEmpty()) return emptySet()
        val n = b.level.size
        return buildSet {
            for (r in 0 until n) for (c in 0 until n) {
                val cell = Cell(r, c)
                if (cell in markers) continue
                if (markers.any {
                        it.row == r || it.col == c || b.level.regionOf(it) == b.level.regionOf(cell) || touching(it, cell)
                    }
                ) {
                    add(cell)
                }
            }
        }
    }

    private companion object {
        const val PRO_WAIT_MS = 2_000L
        const val ACTION_SEE_PRO = "see_pro"
        const val ACTION_DISMISS = "dismiss"
    }
}
