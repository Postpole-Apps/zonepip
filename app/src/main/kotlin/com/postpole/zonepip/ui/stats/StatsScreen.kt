package com.postpole.zonepip.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.R
import com.postpole.zonepip.stats.Achievement
import com.postpole.zonepip.stats.StatsState

@Composable
fun StatsScreen(onBack: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StatsContent(state, onBack)
}

/** "1h 02m", "3m 05s" or "42s". */
internal fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return when {
        h > 0 -> "%dh %02dm".format(h, m)
        m > 0 -> "%dm %02ds".format(m, sec)
        else -> "${sec}s"
    }
}

private fun Achievement.icon(): ImageVector = when (this) {
    Achievement.FIRST_LEVEL -> Icons.Filled.PlayArrow
    Achievement.CLEAR_10 -> Icons.Filled.Check
    Achievement.CLEAR_50 -> Icons.Filled.CheckCircle
    Achievement.CLEAR_100 -> Icons.Filled.Star
    Achievement.NO_HELP -> Icons.Filled.ThumbUp
    Achievement.FIRST_8X8 -> Icons.Filled.Menu
    Achievement.STREAK_7 -> Icons.Filled.Favorite
}

private fun Achievement.nameRes(): Int = when (this) {
    Achievement.FIRST_LEVEL -> R.string.ach_first_level
    Achievement.CLEAR_10 -> R.string.ach_clear_10
    Achievement.CLEAR_50 -> R.string.ach_clear_50
    Achievement.CLEAR_100 -> R.string.ach_clear_100
    Achievement.NO_HELP -> R.string.ach_no_help
    Achievement.FIRST_8X8 -> R.string.ach_first_8x8
    Achievement.STREAK_7 -> R.string.ach_streak_7
}

private fun Achievement.descRes(): Int = when (this) {
    Achievement.FIRST_LEVEL -> R.string.ach_first_level_desc
    Achievement.CLEAR_10 -> R.string.ach_clear_10_desc
    Achievement.CLEAR_50 -> R.string.ach_clear_50_desc
    Achievement.CLEAR_100 -> R.string.ach_clear_100_desc
    Achievement.NO_HELP -> R.string.ach_no_help_desc
    Achievement.FIRST_8X8 -> R.string.ach_first_8x8_desc
    Achievement.STREAK_7 -> R.string.ach_streak_7_desc
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StatsContent(state: StatsState, onBack: () -> Unit) {
    val stats = state.stats
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                if (stats.isEmpty) {
                    Text(
                        stringResource(R.string.stats_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(bottom = 16.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                        Text(stringResource(R.string.stats_levels_cleared, stats.levelsCleared), style = MaterialTheme.typography.titleMedium)
                        stats.totalSeconds?.let { Text(stringResource(R.string.stats_total_time, formatDuration(it))) }
                        stats.hintsUsed?.let { Text(stringResource(R.string.stats_hints_used, it)) }
                        if (stats.bestStreak > 0) {
                            Text(stringResource(R.string.stats_streaks, stats.currentStreak, stats.bestStreak))
                        }
                        stats.perSize.forEach { row ->
                            val parts = buildList {
                                add(stringResource(R.string.stats_size_cleared, row.cleared))
                                row.averageSeconds?.let { add(stringResource(R.string.stats_size_avg, formatDuration(it))) }
                                row.bestSeconds?.let { add(stringResource(R.string.stats_size_best, formatDuration(it))) }
                            }
                            Text(stringResource(R.string.stats_size_row, row.size, parts.joinToString(" · ")))
                        }
                    }
                }
                Text(stringResource(R.string.stats_achievements), style = MaterialTheme.typography.titleMedium)
            }
            items(Achievement.entries.toList(), key = { it.id }) { a ->
                val unlocked = a in state.unlocked
                val name = stringResource(a.nameRes())
                val desc = stringResource(a.descRes())
                val status = stringResource(if (unlocked) R.string.ach_unlocked else R.string.ach_locked)
                ListItem(
                    headlineContent = { Text(name) },
                    supportingContent = { Text(desc) },
                    leadingContent = { Icon(if (unlocked) a.icon() else Icons.Filled.Lock, contentDescription = null) },
                    trailingContent = { Text(status) },
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$name, $status. $desc" },
                )
            }
        }
    }
}
