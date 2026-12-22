package com.berna.openchess.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.berna.openchess.OpenChessApp
import com.berna.openchess.chess.Position
import com.berna.openchess.data.GameMode
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.Screen
import com.berna.openchess.ui.board.ChessBoard
import com.berna.openchess.ui.game.GameViewModel
import com.berna.openchess.ui.game.NewGameDialog
import com.berna.openchess.ui.components.WhoIsWhoDialog
import com.berna.openchess.ui.components.hasWhoIsWho

@Composable
fun HomeScreen(app: OpenChessApp, vm: GameViewModel, nav: Navigator) {
    val settings by app.settings.state.collectAsState()
    val progress by app.progress.state.collectAsState()
    var newGameMode by remember { mutableStateOf<GameMode?>(null) }
    var showWhoIsWho by remember { mutableStateOf(false) }
    val startBoard = remember { Position.start().board.copyOf() }
    val inProgress = vm.ui.sans.isNotEmpty() && !vm.ui.outcome.isOver
    val due = remember(progress) {
        app.openings.allLines.count { l -> progress[l.id]?.let { it.learned && it.isDue() } == true }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val menu: @Composable () -> Unit = {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("OpenChess", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(
                    "Play, learn openings and practise them until they stick.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                if (inProgress) {
                    MenuCard(
                        Icons.Filled.PlayArrow, "Continue game",
                        "${vm.playerName(0)} vs ${vm.playerName(1)} · move ${(vm.ui.sans.size + 2) / 2}",
                        highlighted = true
                    ) { nav.go(Screen.Game) }
                }
                MenuCard(Icons.Filled.Computer, "Play the computer", "Ten levels, from newcomer to grandmaster") {
                    newGameMode = GameMode.COMPUTER
                }
                MenuCard(Icons.Filled.People, "Two players", "Pass and play on one device") {
                    newGameMode = GameMode.TWO_PLAYERS
                }
                val tri = remember { app.triGames.load() }
                val triMoves = tri?.moves?.size ?: 0
                MenuCard(
                    Icons.Filled.ViewInAr, "Tri-Level Chess",
                    if (triMoves > 0) "Three-dimensional chess · continue at move ${triMoves / 2 + 1}"
                    else "Three-dimensional chess: three levels and movable attack boards"
                ) { nav.go(Screen.TriGame) }
                MenuCard(
                    Icons.AutoMirrored.Filled.MenuBook, "Openings",
                    if (due > 0) "$due line${if (due == 1) "" else "s"} due for review" else
                        "${app.openings.openings.size} openings, ${app.openings.allLines.size} lines to learn"
                ) { nav.go(Screen.Openings) }
                MenuCard(Icons.Filled.Settings, "Themes and settings", "Boards, piece sets and the Physics themes") {
                    nav.go(Screen.Settings)
                }
                if (hasWhoIsWho(settings.piecesId)) {
                    MenuCard(Icons.Filled.Science, "Who is who", "The scientists on your pieces") { showWhoIsWho = true }
                }
                MenuCard(Icons.Filled.Info, "About", "Credits and licences") { nav.go(Screen.About) }
            }
        }
        val board: @Composable (Modifier) -> Unit = { m ->
            ChessBoard(
                board = startBoard,
                flipped = false,
                theme = settings.board,
                showFrame = settings.stockholmFrame,
                pieces = settings.pieces,
                showCoordinates = settings.showCoordinates,
                interactive = false,
                modifier = m
            )
        }
        if (landscape) {
            Row(
                Modifier.fillMaxSize().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                board(Modifier.fillMaxHeight().padding(8.dp))
                Column(Modifier.weight(1f)) { menu() }
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                board(Modifier.fillMaxWidth(0.82f).padding(top = 16.dp))
                menu()
            }
        }
    }

    if (showWhoIsWho) WhoIsWhoDialog(app) { showWhoIsWho = false }

    newGameMode?.let { mode ->
        NewGameDialog(
            initialMode = mode,
            initialLevel = settings.lastLevel,
            initialColor = settings.lastColor,
            initialSuperQueen = settings.lastSuperQueen,
            settings = settings,
            onDismiss = { newGameMode = null },
            onStart = { m, color, level, superQueen ->
                app.settings.update { it.copy(lastLevel = level, lastColor = color, lastSuperQueen = superQueen) }
                vm.newGame(m, color, level, superQueen)
                newGameMode = null
                nav.go(Screen.Game)
            }
        )
    }
}

@Composable
private fun MenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            Column(Modifier.padding(start = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
