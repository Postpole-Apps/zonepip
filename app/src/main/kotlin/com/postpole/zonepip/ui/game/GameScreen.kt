package com.postpole.zonepip.ui.game

import android.view.SoundEffectConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import com.postpole.zonepip.ads.AdsViewModel
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.R
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.Hint

private val REGION_COLORS = listOf(
    Color(0xFFFFCDD2), Color(0xFFBBDEFB), Color(0xFFC8E6C9), Color(0xFFFFF9C4), Color(0xFFE1BEE7),
    Color(0xFFFFE0B2), Color(0xFFB2EBF2), Color(0xFFD7CCC8), Color(0xFFF8BBD0), Color(0xFFDCEDC8),
)
private val INK = Color(0xFF212121)
private val CONFLICT = Color(0xFFD32F2F)
private val HINT = Color(0xFF1565C0)

@Composable
fun GameScreen(
    viewModel: GameViewModel = hiltViewModel(),
    feedback: FeedbackViewModel = hiltViewModel(),
    ads: AdsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sound by feedback.soundEnabled.collectAsStateWithLifecycle()
    val haptics by feedback.hapticsEnabled.collectAsStateWithLifecycle()
    val showAds by ads.showAds.collectAsStateWithLifecycle()
    val solvedLevel = state?.takeIf { it.solved }?.title
    LaunchedEffect(solvedLevel) { solvedLevel?.let(ads::onLevelCleared) }
    GameContent(
        state = state,
        soundEnabled = sound,
        hapticsEnabled = haptics,
        banner = if (showAds) ({ ads.Banner() }) else null,
        onTap = viewModel::tap,
        onLongPress = viewModel::longPress,
        onUndo = viewModel::undo,
        onRestart = viewModel::restart,
        onHint = viewModel::showHint,
        onNext = viewModel::nextLevel,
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
    banner: (@Composable () -> Unit)? = null,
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
            Board(state, onTap, onLongPress, soundEnabled, hapticsEnabled)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onUndo, enabled = state.canUndo && !state.solved, modifier = Modifier.weight(1f)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    Text(stringResource(R.string.game_undo))
                }
                OutlinedButton(onClick = onRestart, enabled = !state.solved, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Text(stringResource(R.string.game_restart))
                }
                OutlinedButton(onClick = onHint, enabled = !state.solved, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Info, contentDescription = null)
                    Text(stringResource(R.string.game_hint))
                }
            }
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
            if (state.solved) ClearedCard(hasNext = state.hasNext, onNext = onNext)
        }
    }
}

@Composable
private fun ClearedCard(hasNext: Boolean, onNext: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.game_cleared_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.game_cleared_message))
            if (hasNext) {
                Button(onClick = onNext) { Text(stringResource(R.string.game_next_level)) }
            } else {
                Text(stringResource(R.string.game_all_cleared))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Board(
    state: GameUiState,
    onTap: (Cell) -> Unit,
    onLongPress: (Cell) -> Unit,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val boardCd = stringResource(R.string.game_board_cd, state.title, state.size)
    val emptyText = stringResource(R.string.game_cell_empty)
    val noteText = stringResource(R.string.game_cell_note)
    val markerText = stringResource(R.string.game_cell_marker)
    val conflictText = stringResource(R.string.game_cell_conflict)
    Column(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = boardCd }) {
        for (r in 0 until state.size) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until state.size) {
                    val cell = Cell(r, c)
                    val cellState = state.stateAt(cell)
                    val conflict = cell in state.conflictCells
                    val region = state.regionAt(cell)
                    val desc = stringResource(
                        R.string.game_cell_cd, r + 1, c + 1, region + 1,
                        when (cellState) {
                            CellState.EMPTY -> emptyText
                            CellState.NOTE -> noteText
                            CellState.MARKER -> markerText
                        } + if (conflict) conflictText else "",
                    )
                    // Edges where the neighbour belongs to a different region get a thick border.
                    val top = r == 0 || state.regionAt(Cell(r - 1, c)) != region
                    val bottom = r == state.size - 1 || state.regionAt(Cell(r + 1, c)) != region
                    val left = c == 0 || state.regionAt(Cell(r, c - 1)) != region
                    val right = c == state.size - 1 || state.regionAt(Cell(r, c + 1)) != region
                    val hinted = state.hint?.cell == cell
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .semantics { contentDescription = desc }
                            .combinedClickable(
                                onClick = {
                                    if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
                                    onTap(cell)
                                },
                                onLongClick = {
                                    if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (soundEnabled) view.playSoundEffect(SoundEffectConstants.CLICK)
                                    onLongPress(cell)
                                },
                            )
                            .drawBehind {
                                drawCell(region, cellState, conflict, hinted, top, bottom, left, right)
                            },
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCell(
    region: Int,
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
    drawRect(REGION_COLORS[region % REGION_COLORS.size])
    drawPattern(region, w, h)

    val thin = 1.dp.toPx()
    val thick = 3.dp.toPx()
    fun edge(isRegionEdge: Boolean) = if (isRegionEdge) thick else thin
    drawLine(INK, Offset(0f, 0f), Offset(w, 0f), edge(top))
    drawLine(INK, Offset(0f, h), Offset(w, h), edge(bottom))
    drawLine(INK, Offset(0f, 0f), Offset(0f, h), edge(left))
    drawLine(INK, Offset(w, 0f), Offset(w, h), edge(right))

    when (cellState) {
        CellState.EMPTY -> Unit
        CellState.NOTE -> {
            val m = w * 0.3f
            val sw = 2.dp.toPx()
            drawLine(INK, Offset(m, m), Offset(w - m, h - m), sw)
            drawLine(INK, Offset(w - m, m), Offset(m, h - m), sw)
        }
        CellState.MARKER -> {
            drawCircle(INK, radius = w * 0.3f)
            drawCircle(Color.White, radius = w * 0.1f)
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

/** A light texture per region so regions stay distinguishable without relying on colour alone. */
private fun DrawScope.drawPattern(region: Int, w: Float, h: Float) {
    val ink = INK.copy(alpha = 0.18f)
    val sw = 1.dp.toPx()
    val gap = (w / 5f).coerceAtLeast(4f)
    when (region % 5) {
        0 -> Unit
        1 -> { // horizontal lines
            var y = gap
            while (y < h) { drawLine(ink, Offset(0f, y), Offset(w, y), sw); y += gap }
        }
        2 -> { // vertical lines
            var x = gap
            while (x < w) { drawLine(ink, Offset(x, 0f), Offset(x, h), sw); x += gap }
        }
        3 -> { // diagonal lines
            var d = gap
            while (d < w + h) { drawLine(ink, Offset(d, 0f), Offset(d - h, h), sw); d += gap }
        }
        4 -> { // dots
            var y = gap / 2
            while (y < h) {
                var x = gap / 2
                while (x < w) { drawCircle(ink, radius = sw * 1.2f, center = Offset(x, y)); x += gap }
                y += gap
            }
        }
    }
}
