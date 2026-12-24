package com.postpole.zonepip.ui.game

import android.view.SoundEffectConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.R
import com.postpole.zonepip.ads.AdsViewModel
import com.postpole.zonepip.data.BoardTheme
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Hint

private val INK = Color(0xFF212121)
private val CONFLICT = Color(0xFFD32F2F)
private val HINT = Color(0xFF1565C0)

@Composable
fun GameScreen(
    viewModel: GameViewModel = hiltViewModel(),
    feedback: FeedbackViewModel = hiltViewModel(),
    ads: AdsViewModel = hiltViewModel(),
    onOpenPro: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sound by feedback.soundEnabled.collectAsStateWithLifecycle()
    val haptics by feedback.hapticsEnabled.collectAsStateWithLifecycle()
    val regionStyle by feedback.regionStyle.collectAsStateWithLifecycle()
    val boardTheme by feedback.boardTheme.collectAsStateWithLifecycle()
    val showTimer by feedback.showTimer.collectAsStateWithLifecycle()
    val showAds by ads.showAds.collectAsStateWithLifecycle()
    val solvedLevel = state?.takeIf { it.solved }?.title
    LaunchedEffect(solvedLevel) { solvedLevel?.let(ads::onLevelCleared) }
    GameContent(
        state = state,
        soundEnabled = sound,
        hapticsEnabled = haptics,
        regionStyle = regionStyle,
        boardTheme = boardTheme,
        showTimer = showTimer,
        banner = if (showAds) ({ ads.Banner() }) else null,
        onTap = viewModel::tap,
        onLongPress = viewModel::longPress,
        onUndo = viewModel::undo,
        onRestart = viewModel::restart,
        onHint = viewModel::showHint,
        onNext = viewModel::nextLevel,
        onNudgeSeePro = {
            viewModel.onNudgeSeePro()
            onOpenPro()
        },
        onNudgeDismiss = viewModel::onNudgeDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameContent(
    state: GameUiState?,
    onTap: (Cell) -> Unit,
    onLongPress: (Cell) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
    onNext: () -> Unit,
    soundEnabled: Boolean = false,
    hapticsEnabled: Boolean = true,
    regionStyle: RegionStyleMode = RegionStyleMode.COLOURS_PATTERNS,
    boardTheme: BoardTheme = BoardTheme.DEFAULT,
    showTimer: Boolean = true,
    banner: (@Composable () -> Unit)? = null,
    onNudgeSeePro: () -> Unit = {},
    onNudgeDismiss: () -> Unit = {},
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text(state?.title ?: stringResource(R.string.nav_game)) }) },
        bottomBar = { banner?.invoke() },
    ) { padding ->
        if (state == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.game_loading))
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showTimer) GameTimer(state.startedAtMs, state.endedAtMs)
            Board(state, regionStyle, onTap, onLongPress, soundEnabled, hapticsEnabled, theme = boardTheme)
            ActionButtons(state, onUndo, onRestart, onHint)
            val message = when {
                state.solved -> null
                state.hint is Hint.Place -> R.string.game_hint_place
                state.hint is Hint.Remove -> R.string.game_hint_remove
                state.conflictCells.isNotEmpty() -> R.string.game_conflict
                else -> R.string.game_instructions
            }
            if (message != null) {
                Text(stringResource(message), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            if (state.solved) {
                ClearedCard(
                    hasNext = state.hasNext,
                    daily = state.daily,
                    onNext = onNext,
                    showProNudge = state.showProNudge,
                    onNudgeSeePro = onNudgeSeePro,
                    onNudgeDismiss = onNudgeDismiss,
                )
            }
        }
    }
}

/** Elapsed play time, ticking once a second until the level is cleared. */
@Composable
private fun GameTimer(startedAtMs: Long, endedAtMs: Long?) {
    val now by produceState(System.currentTimeMillis(), startedAtMs, endedAtMs) {
        while (endedAtMs == null) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val seconds = (((endedAtMs ?: now) - startedAtMs) / 1000).coerceAtLeast(0)
    Text(
        stringResource(R.string.game_timer, seconds / 60, seconds % 60),
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun ActionButtons(state: GameUiState, onUndo: () -> Unit, onRestart: () -> Unit, onHint: () -> Unit) {
    val buttons = listOf<@Composable (Modifier) -> Unit>(
        { m ->
            OutlinedButton(onClick = onUndo, enabled = state.canUndo && !state.solved, modifier = m) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Text(stringResource(R.string.game_undo))
            }
        },
        { m ->
            OutlinedButton(onClick = onRestart, enabled = !state.solved, modifier = m) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text(stringResource(R.string.game_restart))
            }
        },
        { m ->
            OutlinedButton(onClick = onHint, enabled = !state.solved, modifier = m) {
                Icon(Icons.Filled.Info, contentDescription = null)
                Text(stringResource(R.string.game_hint))
            }
        },
    )
    // At large font scales three buttons side by side would clip their labels: stack them instead.
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons.forEach { it(Modifier.fillMaxWidth()) }
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons.forEach { it(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun ClearedCard(
    hasNext: Boolean,
    daily: DailyStreaks?,
    onNext: () -> Unit,
    showProNudge: Boolean,
    onNudgeSeePro: () -> Unit,
    onNudgeDismiss: () -> Unit,
) {
    // Live region: TalkBack announces the card ("Level cleared!" + message) when it appears.
    Card(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(if (daily != null) R.string.daily_cleared_title else R.string.game_cleared_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(stringResource(R.string.game_cleared_message))
            if (daily != null) {
                Text(stringResource(R.string.daily_cleared_streaks, daily.current, daily.best))
            } else if (hasNext) {
                Button(onClick = onNext) { Text(stringResource(R.string.game_next_level)) }
            } else {
                Text(stringResource(R.string.game_all_cleared))
            }
            if (showProNudge) {
                Text(stringResource(R.string.pro_nudge_message), style = MaterialTheme.typography.bodyMedium)
                // Stacked so neither label clips at large font scales.
                Column {
                    TextButton(onClick = onNudgeSeePro) { Text(stringResource(R.string.pro_nudge_see_pro)) }
                    TextButton(onClick = onNudgeDismiss) { Text(stringResource(R.string.pro_nudge_not_now)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Board(
    state: GameUiState,
    regionStyle: RegionStyleMode,
    onTap: (Cell) -> Unit,
    onLongPress: (Cell) -> Unit,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    blockedCells: Set<Cell> = state.blockedCells,
    theme: BoardTheme = BoardTheme.DEFAULT,
) {
    val themeLook = remember(theme) { theme.look() }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val boardCd = stringResource(R.string.game_board_cd, state.title, state.size)
    val labels = CellLabels(
        template = stringResource(R.string.game_cell_cd),
        empty = stringResource(R.string.game_cell_empty),
        note = stringResource(R.string.game_cell_note),
        marker = stringResource(R.string.game_cell_marker),
        blocked = stringResource(R.string.game_cell_blocked),
        conflict = stringResource(R.string.game_cell_conflict),
    )
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface

    // "Row N complete" is announced through a live region when a row newly gets its one clash-free marker.
    val complete = completeRows(state.size, state.cells) { r, c -> Cell(r, c) in state.conflictCells }
    var previous by remember(state.levelId) { mutableStateOf(complete) }
    var announcement by remember(state.levelId) { mutableStateOf("") }
    val context = LocalContext.current
    LaunchedEffect(complete) {
        val added = (complete - previous).minOrNull()
        previous = complete
        if (added != null && !state.solved) announcement = context.getString(R.string.game_row_complete, added + 1)
    }
    if (announcement.isNotEmpty()) {
        Text(
            announcement,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }

    // Cells are at least 48dp up to 9x9 and never below 36dp beyond that; a board wider than the
    // screen scrolls horizontally instead of shrinking its cells.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = maxOf((maxWidth / state.size), minCellDp(state.size).dp)
        val boardWidth = cell * state.size
        val scroll = rememberScrollState()
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll, enabled = boardWidth > maxWidth),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.size(boardWidth).semantics { contentDescription = boardCd }) {
                for (r in 0 until state.size) {
                    Row {
                        for (c in 0 until state.size) {
                            val pos = Cell(r, c)
                            val cellState = state.stateAt(pos)
                            val conflict = pos in state.conflictCells
                            val region = state.regionAt(pos)
                            val desc = cellDescription(labels, r, c, region, cellState, blocked = pos in blockedCells, conflict = conflict)
                            // Edges where the neighbour belongs to a different region get a thick border.
                            val top = r == 0 || state.regionAt(Cell(r - 1, c)) != region
                            val bottom = r == state.size - 1 || state.regionAt(Cell(r + 1, c)) != region
                            val left = c == 0 || state.regionAt(Cell(r, c - 1)) != region
                            val right = c == state.size - 1 || state.regionAt(Cell(r, c + 1)) != region
                            val hinted = state.hint?.cell == pos
                            Box(
                                Modifier
                                    .size(cell)
                                    .semantics { contentDescription = desc }
                                    .combinedClickable(
                                        onClick = {
                                            if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
                                            onTap(pos)
                                        },
                                        onLongClick = {
                                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
                                            onLongPress(pos)
                                        },
                                    )
                                    .drawBehind {
                                        val look = CellLook(regionStyle, region, surface, onSurface, themeLook)
                                        drawCell(look, cellState, conflict, hinted, top, bottom, left, right)
                                        if (pos in blockedCells) drawRect(look.ink.copy(alpha = 0.3f))
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Colours and texture for one cell under the chosen [RegionStyleMode]. */
private class CellLook(mode: RegionStyleMode, region: Int, surface: Color, onSurface: Color, theme: ThemeLook) {
    private val style = BoardPalette.styleFor(region)
    val marker: MarkerShape = theme.marker
    val fill: Color = if (mode == RegionStyleMode.PATTERNS_ONLY) surface else theme.color(region)
    val ink: Color = if (mode == RegionStyleMode.PATTERNS_ONLY) onSurface else INK
    val markerCore: Color = if (mode == RegionStyleMode.PATTERNS_ONLY) surface else Color.White
    val pattern: Pattern? = style.pattern.takeIf { mode != RegionStyleMode.COLOURS }
    val patternAlpha: Float = if (mode == RegionStyleMode.PATTERNS_ONLY) 0.7f else 0.18f
}

private fun DrawScope.drawCell(
    look: CellLook,
    cellState: CellState,
    conflict: Boolean,
    hinted: Boolean,
    top: Boolean,
    bottom: Boolean,
    left: Boolean,
    right: Boolean,
) {
    val w = size.width
    val h = size.height
    val ink = look.ink
    drawRect(look.fill)
    look.pattern?.let { drawPattern(it, look.ink.copy(alpha = look.patternAlpha), w, h) }

    val thin = 1.dp.toPx()
    val thick = 3.dp.toPx()
    fun edge(isRegionEdge: Boolean) = if (isRegionEdge) thick else thin
    drawLine(ink, Offset(0f, 0f), Offset(w, 0f), edge(top))
    drawLine(ink, Offset(0f, h), Offset(w, h), edge(bottom))
    drawLine(ink, Offset(0f, 0f), Offset(0f, h), edge(left))
    drawLine(ink, Offset(w, 0f), Offset(w, h), edge(right))

    when (cellState) {
        CellState.EMPTY -> Unit
        CellState.NOTE -> {
            val m = w * 0.3f
            val sw = 2.dp.toPx()
            drawLine(ink, Offset(m, m), Offset(w - m, h - m), sw)
            drawLine(ink, Offset(w - m, m), Offset(m, h - m), sw)
        }
        CellState.MARKER -> {
            fillMarker(look.marker, ink, w / 2, h / 2, w * 0.3f)
            fillMarker(look.marker, look.markerCore, w / 2, h / 2, w * 0.1f)
        }
    }
    if (conflict) {
        val sw = 3.dp.toPx()
        drawRect(CONFLICT, topLeft = Offset(sw / 2, sw / 2), size = Size(w - sw, h - sw), style = Stroke(sw))
    }
    if (hinted) {
        val sw = 4.dp.toPx()
        drawRect(HINT, topLeft = Offset(sw / 2, sw / 2), size = Size(w - sw, h - sw), style = Stroke(sw))
    }
}

/** Fills a marker of [shape] centred on ([cx], [cy]); [r] is the circle radius, other shapes cover a similar area. */
private fun DrawScope.fillMarker(shape: MarkerShape, color: Color, cx: Float, cy: Float, r: Float) {
    when (shape) {
        MarkerShape.CIRCLE -> drawCircle(color, radius = r, center = Offset(cx, cy))
        MarkerShape.SQUARE -> {
            val half = r * 0.88f
            drawRect(color, topLeft = Offset(cx - half, cy - half), size = Size(half * 2, half * 2))
        }
        MarkerShape.DIAMOND -> {
            val d = r * 1.2f
            val path = Path().apply {
                moveTo(cx, cy - d)
                lineTo(cx + d, cy)
                lineTo(cx, cy + d)
                lineTo(cx - d, cy)
                close()
            }
            drawPath(path, color)
        }
        MarkerShape.TRIANGLE -> {
            val d = r * 1.25f
            val path = Path().apply {
                moveTo(cx, cy - d)
                lineTo(cx + d, cy + d * 0.8f)
                lineTo(cx - d, cy + d * 0.8f)
                close()
            }
            drawPath(path, color)
        }
    }
}

/** Texture per region so regions stay distinguishable without relying on colour alone. */
private fun DrawScope.drawPattern(pattern: Pattern, ink: Color, w: Float, h: Float) {
    if (pattern.kind == PatternKind.NONE) return
    val sw = 1.dp.toPx()
    val gap = (w / pattern.density).coerceAtLeast(4f)
    fun horizontal() {
        var y = gap
        while (y < h) { drawLine(ink, Offset(0f, y), Offset(w, y), sw); y += gap }
    }
    fun vertical() {
        var x = gap
        while (x < w) { drawLine(ink, Offset(x, 0f), Offset(x, h), sw); x += gap }
    }
    fun diagonal() {
        var d = gap
        while (d < w + h) { drawLine(ink, Offset(d, 0f), Offset(d - h, h), sw); d += gap }
    }
    fun antiDiagonal() {
        var d = gap
        while (d < w + h) { drawLine(ink, Offset(d - h, 0f), Offset(d, h), sw); d += gap }
    }
    when (pattern.kind) {
        PatternKind.NONE -> Unit
        PatternKind.HORIZONTAL -> horizontal()
        PatternKind.VERTICAL -> vertical()
        PatternKind.DIAGONAL -> diagonal()
        PatternKind.ANTI_DIAGONAL -> antiDiagonal()
        PatternKind.DOTS -> {
            var y = gap / 2
            while (y < h) {
                var x = gap / 2
                while (x < w) { drawCircle(ink, radius = sw * 1.2f, center = Offset(x, y)); x += gap }
                y += gap
            }
        }
        PatternKind.GRID -> { horizontal(); vertical() }
        PatternKind.CROSSHATCH -> { diagonal(); antiDiagonal() }
        PatternKind.RINGS -> {
            var r = gap
            val maxR = maxOf(w, h) / 2
            while (r < maxR) {
                drawCircle(ink, radius = r, center = Offset(w / 2, h / 2), style = Stroke(sw))
                r += gap
            }
        }
    }
}
