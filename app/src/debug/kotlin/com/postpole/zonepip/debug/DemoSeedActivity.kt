package com.postpole.zonepip.debug

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.postpole.zonepip.MainActivity
import com.postpole.zonepip.data.DeviceClock
import com.postpole.zonepip.data.GameRepository
import com.postpole.zonepip.data.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Debug-only launcher: seeds the demo state when started with `zonepip_demo=screenshots`, then opens
 * the normal [MainActivity]. Without the extra it just opens the app.
 */
@AndroidEntryPoint
class DemoSeedActivity : ComponentActivity() {
    @Inject lateinit var game: GameRepository

    @Inject lateinit var settings: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val requested = DemoSeed.isRequested(intent.getStringExtra(DemoSeed.EXTRA))
        lifecycleScope.launch {
            if (requested) DemoSeed.apply(game, settings, LocalDate.now(DeviceClock))
            startActivity(Intent(this@DemoSeedActivity, MainActivity::class.java))
            finish()
        }
    }
}
