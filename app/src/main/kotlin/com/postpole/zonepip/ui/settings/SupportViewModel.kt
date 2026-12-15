package com.postpole.zonepip.ui.settings

import androidx.lifecycle.ViewModel
import com.postpole.zonepip.data.GameRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Gives the feedback row the level the player is currently on. */
@HiltViewModel
class SupportViewModel @Inject constructor(private val games: GameRepository) : ViewModel() {
    suspend fun currentLevelId(): String? = games.current()?.levelId
}
