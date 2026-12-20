package com.berna.openchess.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.berna.openchess.OpenChessApp
import com.berna.openchess.ui.game.GameScreen
import com.berna.openchess.ui.game.GameViewModel
import com.berna.openchess.ui.screens.AboutScreen
import com.berna.openchess.ui.screens.HomeScreen
import com.berna.openchess.ui.screens.OpeningDetailScreen
import com.berna.openchess.ui.screens.OpeningsScreen
import com.berna.openchess.ui.screens.SettingsScreen
import com.berna.openchess.ui.trainer.DrillScreen
import com.berna.openchess.ui.trainer.StudyScreen
import com.berna.openchess.ui.tri.TriGameScreen

sealed interface Screen {
    data object Home : Screen
    data object Game : Screen
    data object TriGame : Screen
    data object Openings : Screen
    data class OpeningDetail(val openingId: String) : Screen
    data class Study(val lineId: String) : Screen
    data class Drill(val lineIds: List<String>, val title: String) : Screen
    data object Settings : Screen
    data object About : Screen
}

class Navigator(private val stack: MutableList<Screen>) {
    fun go(s: Screen) {
        stack.add(s)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    /** Replaces the current screen (used to go from a study page straight to a drill). */
    fun replace(s: Screen) {
        stack[stack.lastIndex] = s
    }
}

@Composable
fun AppRoot(app: OpenChessApp) {
    val stack = remember { mutableStateListOf<Screen>(Screen.Home) }
    val nav = remember { Navigator(stack) }
    val current = stack.last()
    val gameVm: GameViewModel = viewModel()
    val settings by app.settings.state.collectAsState()

    LaunchedEffect(settings.sound) { app.sounds.enabled = settings.sound }
    LaunchedEffect(settings.speechRate) { app.narrator.rate = settings.speechRate }
    // Leaving a screen stops whatever it was reading aloud.
    LaunchedEffect(current) { app.narrator.stop() }
    BackHandler(enabled = stack.size > 1) { nav.back() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            key(stack.size, current) {
            when (current) {
                Screen.Home -> HomeScreen(app, gameVm, nav)
                Screen.Game -> GameScreen(app, gameVm, nav)
                Screen.TriGame -> TriGameScreen(app, nav)
                Screen.Openings -> OpeningsScreen(app, nav)
                is Screen.OpeningDetail -> OpeningDetailScreen(app, current.openingId, nav)
                is Screen.Study -> StudyScreen(app, current.lineId, nav)
                is Screen.Drill -> DrillScreen(app, current.lineIds, current.title, nav)
                Screen.Settings -> SettingsScreen(app, nav)
                Screen.About -> AboutScreen(nav)
            }
            }
        }
    }
}
