package com.postpole.zonepip.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.postpole.zonepip.R
import com.postpole.zonepip.data.BoardTheme
import com.postpole.zonepip.ui.pro.ProAccess
import com.postpole.zonepip.ui.pro.ProBadge

/**
 * The theme list of Settings > Board display. Locked themes (Pro is not active) show a Pro badge;
 * tapping one calls [onLocked] (the caller opens the Pro screen) and never [onSelect].
 */
@Composable
internal fun BoardThemeChoices(
    selected: BoardTheme,
    isPro: Boolean,
    onSelect: (BoardTheme) -> Unit,
    onLocked: (BoardTheme) -> Unit,
) {
    Column {
        BoardTheme.entries.forEach { theme ->
            val unlocked = ProAccess.isThemeUnlocked(theme, isPro)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { if (unlocked) onSelect(theme) else onLocked(theme) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = unlocked && theme == selected, onClick = null, enabled = unlocked)
                Text(stringResource(theme.label()))
                if (!unlocked) ProBadge()
            }
        }
    }
}

internal fun BoardTheme.label(): Int = when (this) {
    BoardTheme.CLASSIC -> R.string.board_theme_classic
    BoardTheme.DUSK -> R.string.board_theme_dusk
    BoardTheme.TIDE -> R.string.board_theme_tide
    BoardTheme.GROVE -> R.string.board_theme_grove
}
