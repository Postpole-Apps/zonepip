package com.postpole.zonepip.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.R
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.Hint
import com.postpole.zonepip.ui.game.Board

/**
 * Shows [tutorial] while [showTutorial] is true and [main] once it is false. While the flag is
 * still loading (null) nothing is shown, so the level grid never flashes before the tutorial.
 */
@Composable
fun TutorialGate(
    showTutorial: Boolean?,
    tutorial: @Composable () -> Unit,
    main: @Composable () -> Unit,
) {
    when (showTutorial) {
        null -> Unit
        true -> tutorial()
        false -> main()
    }
}

/** Stateful tutorial: back press asks once, then acts like Skip. [onExit] runs after skip or finish. */
@Composable
fun TutorialScreen(onExit: () -> Unit, viewModel: TutorialViewModel = hiltViewModel()) {
    // Start once per showing; rotation keeps the saved flag so progress is not reset.
    var started by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        if (!started) {
            started = true
            viewModel.start()
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val skip = {
        viewModel.skip()
        onExit()
    }
    BackHandler { confirmExit = true }
    TutorialContent(
        state = state,
        onCell = viewModel::onCell,
        onUndo = viewModel::onUndo,
        onSkip = skip,
        onFinish = onExit,
    )
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.tutorial_exit_title)) },
            text = { Text(stringResource(R.string.tutorial_exit_message)) },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; skip() }) {
                    Text(stringResource(R.string.tutorial_exit_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialContent(
    state: TutorialUiState,
    onCell: (Cell) -> Unit,
    onUndo: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    regionStyle: RegionStyleMode = RegionStyleMode.COLOURS_PATTERNS,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tutorial_title)) },
                actions = { TextButton(onClick = onSkip) { Text(stringResource(R.string.tutorial_skip)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (state.finished) {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.tutorial_done_title), style = MaterialTheme.typography.titleLarge)
                        state.previousResult?.let { Text(stringResource(it)) }
                        Text(stringResource(R.string.tutorial_done_message))
                        Button(onClick = onFinish) { Text(stringResource(R.string.tutorial_start_playing)) }
                    }
                }
                return@Column
            }
            Text(
                stringResource(R.string.tutorial_step_counter, state.stepIndex + 1, state.stepCount),
                style = MaterialTheme.typography.labelLarge,
            )
            state.previousResult?.let {
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Text(
                stringResource(state.instruction),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Board(
                state = state.board.copy(hint = state.target?.let { Hint.Place(it) }),
                regionStyle = regionStyle,
                onTap = onCell,
                onLongPress = onCell,
                soundEnabled = false,
                hapticsEnabled = false,
                blockedCells = state.blocked,
            )
            Text(
                stringResource(R.string.tutorial_progress, state.rowsDone, state.columnsDone, state.board.size, state.regionsDone),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            state.hint?.let {
                Text(
                    stringResource(it.text()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
            if (state.expectsUndo) {
                Button(onClick = onUndo) { Text(stringResource(R.string.undo)) }
            } else {
                OutlinedButton(onClick = onUndo) { Text(stringResource(R.string.undo)) }
            }
        }
    }
}

private fun TutorialHint.text(): Int = when (this) {
    TutorialHint.WRONG_CELL -> R.string.tutorial_hint_wrong
    TutorialHint.BLOCKED_CELL -> R.string.tutorial_hint_blocked
    TutorialHint.USE_UNDO -> R.string.tutorial_hint_use_undo
    TutorialHint.TAP_CELL -> R.string.tutorial_hint_tap_cell
}
