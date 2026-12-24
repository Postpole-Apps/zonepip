package com.postpole.zonepip.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.postpole.zonepip.R
import com.postpole.zonepip.ui.game.GameScreen
import com.postpole.zonepip.ui.levels.LevelsScreen
import com.postpole.zonepip.ui.howto.HowToPlayScreen
import com.postpole.zonepip.ui.pro.ProScreen
import com.postpole.zonepip.ui.settings.SettingsScreen
import com.postpole.zonepip.ui.stats.StatsScreen

object Routes {
    const val LEVELS = "levels"
    const val GAME = "game"
    const val SETTINGS = "settings"
    const val PRO = "pro"
    const val HOW_TO_PLAY = "how_to_play"
    const val STATS = "stats"
}

private data class TopLevelDestination(val route: String, val labelRes: Int, val icon: ImageVector)

private val topLevelDestinations = listOf(
    TopLevelDestination(Routes.LEVELS, R.string.nav_levels, Icons.Filled.Menu),
    TopLevelDestination(Routes.GAME, R.string.nav_game, Icons.Filled.PlayArrow),
    TopLevelDestination(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun AppNavHost(onScreen: (String) -> Unit = {}, onReplayTutorial: () -> Unit = {}) {
    val navController = rememberNavController()
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            destination.route?.let(onScreen)
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (topLevelDestinations.any { it.route == currentRoute }) {
                NavigationBar {
                    topLevelDestinations.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(Routes.LEVELS)
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LEVELS,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(Routes.LEVELS) {
                LevelsScreen(
                    onOpenGame = {
                        navController.navigate(Routes.GAME) {
                            popUpTo(Routes.LEVELS)
                            launchSingleTop = true
                        }
                    },
                    onOpenStats = { navController.navigate(Routes.STATS) },
                    onOpenPro = { navController.navigate(Routes.PRO) },
                )
            }
            composable(Routes.STATS) { StatsScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.GAME) { GameScreen() }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenPro = { navController.navigate(Routes.PRO) },
                    onOpenHowToPlay = { navController.navigate(Routes.HOW_TO_PLAY) },
                    onReplayTutorial = onReplayTutorial,
                )
            }
            composable(Routes.HOW_TO_PLAY) {
                HowToPlayScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.PRO) {
                ProScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
