package com.postpole.zonepip.ui.levels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.postpole.zonepip.R
import com.postpole.zonepip.ads.AdsViewModel
import com.postpole.zonepip.engine.Pack
import com.postpole.zonepip.ui.pro.ProBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelsScreen(
    onOpenGame: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenPro: () -> Unit = {},
    viewModel: LevelsViewModel = hiltViewModel(),
    ads: AdsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showAds by ads.showAds.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_levels)) },
                actions = { TextButton(onClick = onOpenStats) { Text(stringResource(R.string.stats_open)) } },
            )
        },
        bottomBar = { if (showAds) ads.Banner() },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.levels_progress, state.clearedCount, state.total),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            state.daily?.let { DailyCard(it) { viewModel.openDaily(onOpenGame) } }
            Button(
                onClick = { viewModel.continueGame(onOpenGame) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.levels_continue)) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier.fillMaxSize().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.entries, key = { it.id }) { entry ->
                    LevelCell(entry) { viewModel.open(entry.id, onOpenGame, onOpenPro) }
                }
                state.packs.forEach { section ->
                    item(key = "pack-${section.pack.name}", span = { GridItemSpan(maxLineSpan) }) {
                        PackHeader(section) { viewModel.onPackLockedTap(section.pack, onOpenPro) }
                    }
                    items(section.entries, key = { it.id }) { entry ->
                        LevelCell(entry) { viewModel.open(entry.id, onOpenGame, onOpenPro) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyCard(daily: DailyCardState, onClick: () -> Unit) {
    val status = stringResource(if (daily.clearedToday) R.string.daily_status_cleared else R.string.daily_status_open)
    val streaks = stringResource(R.string.daily_streaks, daily.streak, daily.best)
    val title = stringResource(R.string.daily_title)
    val size = stringResource(R.string.daily_size, daily.size)
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $size, $status. $streaks" },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text("$size · $status", style = MaterialTheme.typography.bodyMedium)
            Text(streaks, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Pack title and description; while Pro is not active it carries a Pro badge and opens the Pro screen. */
@Composable
internal fun PackHeader(section: PackSection, onLockedClick: () -> Unit) {
    val name = stringResource(if (section.pack == Pack.LARGE) R.string.levels_pack_large else R.string.levels_pack_expert)
    val desc = stringResource(if (section.pack == Pack.LARGE) R.string.levels_pack_large_desc else R.string.levels_pack_expert_desc)
    val preview = stringResource(R.string.levels_pack_preview, Pack.FREE_PREVIEW)
    val pro = stringResource(R.string.pro_badge)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .then(if (section.locked) Modifier.clickable(onClick = onLockedClick) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = if (section.locked) "$name, $pro. $desc. $preview" else "$name. $desc"
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (section.locked) ProBadge()
        }
        Text(if (section.locked) "$desc · $preview" else desc, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun LevelCell(entry: LevelEntry, onClick: () -> Unit) {
    val statusText = stringResource(
        when {
            entry.proLocked -> R.string.levels_status_pro
            entry.status == LevelStatus.CLEARED -> R.string.levels_status_cleared
            entry.status == LevelStatus.CURRENT -> R.string.levels_status_current
            else -> R.string.levels_status_locked
        },
    )
    val description = stringResource(R.string.levels_cell_cd, entry.number, statusText)
    val colors = MaterialTheme.colorScheme
    val dimmed = entry.status == LevelStatus.LOCKED || entry.proLocked
    val container = when {
        entry.proLocked -> colors.surfaceVariant
        entry.status == LevelStatus.CLEARED -> colors.primaryContainer
        entry.status == LevelStatus.CURRENT -> colors.surface
        else -> colors.surfaceVariant
    }
    val content = if (dimmed) colors.onSurfaceVariant.copy(alpha = 0.6f) else colors.onSurface
    val border = if (entry.status == LevelStatus.CURRENT) BorderStroke(2.dp, colors.primary) else null
    Surface(
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.medium,
        border = border,
        modifier = Modifier
            .aspectRatio(1f)
            .semantics { contentDescription = description }
            // Pro-locked levels stay tappable: the tap opens the Pro screen (the view model never starts them).
            .then(if (entry.playable || entry.proLocked) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(contentAlignment = Alignment.Center) {
            val label = when {
                entry.proLocked -> "${entry.number} 🔒"
                entry.status == LevelStatus.CLEARED -> "${entry.number} ✓"
                entry.status == LevelStatus.LOCKED -> "${entry.number} 🔒"
                else -> entry.number.toString()
            }
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
