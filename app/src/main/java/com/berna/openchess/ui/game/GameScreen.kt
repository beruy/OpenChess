package com.berna.openchess.ui.game

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.berna.openchess.OpenChessApp
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.GameMode
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.board.BoardArrow
import com.berna.openchess.ui.board.ChessBoard
import com.berna.openchess.ui.components.AudioCheckboxes
import com.berna.openchess.ui.components.CapturedRow
import com.berna.openchess.ui.components.PromotionDialog
import com.berna.openchess.ui.components.ScreenHeader
import com.berna.openchess.ui.components.WhoIsWhoDialog
import com.berna.openchess.ui.components.hasWhoIsWho
import com.berna.openchess.ui.theme.HintBlue

@Composable
fun GameScreen(app: OpenChessApp, vm: GameViewModel, nav: Navigator) {
    val settings by app.settings.state.collectAsState()
    val ui = vm.ui
    val context = LocalContext.current
    var showNewGame by remember { mutableStateOf(false) }
    var confirmResign by remember { mutableStateOf(false) }
    var showWhoIsWho by remember { mutableStateOf(false) }

    val title = (if (vm.mode == GameMode.COMPUTER) "Computer · level ${vm.level} (${vm.levelName})" else "Two players") +
        (vm.variantName?.let { " · $it" } ?: "")

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, onBack = { nav.back() }) {
            if (hasWhoIsWho(settings.piecesId)) {
                IconButton(onClick = { showWhoIsWho = true }) { Icon(Icons.Filled.Info, contentDescription = "Who is who") }
            }
            IconButton(onClick = { vm.flip() }) { Icon(Icons.Filled.SwapVert, contentDescription = "Flip board") }
            IconButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "OpenChess game")
                    putExtra(Intent.EXTRA_TEXT, vm.pgn())
                }
                context.startActivity(Intent.createChooser(send, "Share game (PGN)"))
            }) { Icon(Icons.Filled.Share, contentDescription = "Share PGN") }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val landscape = maxWidth > maxHeight * 1.1f
            val topColor = if (vm.flipped) Piece.WHITE else Piece.BLACK
            val bottomColor = topColor xor 1

            val board: @Composable (Modifier) -> Unit = { m -> GameBoard(vm, settings, m) }
            val controls: @Composable () -> Unit = {
                Controls(
                    canUndo = ui.sans.isNotEmpty(),
                    gameOver = ui.outcome.isOver,
                    onUndo = { vm.undo() },
                    onHint = { vm.requestHint() },
                    onResign = { confirmResign = true },
                    onNew = { showNewGame = true }
                )
            }

            if (landscape) {
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    board(Modifier.fillMaxHeight().padding(bottom = 8.dp))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerBar(vm, settings, topColor)
                        StatusCard(vm)
                        MoveList(ui.sans, ui.startMoveNumber, ui.startsWithBlack, Modifier.weight(1f))
                        PlayerBar(vm, settings, bottomColor)
                        controls()
                        AudioCheckboxes(app, games = true)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerBar(vm, settings, topColor)
                    board(Modifier.fillMaxWidth())
                    PlayerBar(vm, settings, bottomColor)
                    StatusCard(vm)
                    controls()
                    AudioCheckboxes(app, games = true)
                    MoveList(ui.sans, ui.startMoveNumber, ui.startsWithBlack, Modifier.weight(1f))
                }
            }
        }
    }

    vm.pendingPromotion?.let {
        PromotionDialog(settings.pieces, ui.sideToMove, onChoose = { t -> vm.choosePromotion(t) }, onDismiss = { vm.cancelPromotion() })
    }

    if (showWhoIsWho) WhoIsWhoDialog(app) { showWhoIsWho = false }

    if (confirmResign) {
        AlertDialog(
            onDismissRequest = { confirmResign = false },
            title = { Text("Resign this game?") },
            confirmButton = { Button(onClick = { confirmResign = false; vm.resign() }) { Text("Resign") } },
            dismissButton = { TextButton(onClick = { confirmResign = false }) { Text("Keep playing") } }
        )
    }

    if (vm.showResult && ui.outcome.isOver) {
        val o = ui.outcome
        val headline = when {
            o.winner < 0 -> "Draw"
            vm.mode == GameMode.TWO_PLAYERS -> if (o.winner == Piece.WHITE) "White wins" else "Black wins"
            o.winner == vm.humanColor -> "You won!"
            else -> "The computer won"
        }
        AlertDialog(
            onDismissRequest = { vm.showResult = false },
            title = { Text(headline) },
            text = {
                Text(o.description + "." + (if (ui.opening != null) "\nOpening: ${ui.opening}" else "") +
                    (vm.progressNews?.let { "\n\n$it" } ?: ""))
            },
            confirmButton = { Button(onClick = { vm.showResult = false; showNewGame = true }) { Text("New game") } },
            dismissButton = { TextButton(onClick = { vm.showResult = false }) { Text("Look at the board") } }
        )
    }

    if (showNewGame) {
        NewGameDialog(
            initialMode = vm.mode,
            initialLevel = vm.level,
            initialColor = settings.lastColor,
            initialSuperQueen = settings.lastSuperQueen,
            settings = settings,
            onDismiss = { showNewGame = false },
            onStart = { m, color, level, superQueen ->
                app.settings.update { it.copy(lastLevel = level, lastColor = color, lastSuperQueen = superQueen) }
                vm.newGame(m, color, level, superQueen)
                showNewGame = false
            }
        )
    }
}

@Composable
private fun GameBoard(vm: GameViewModel, settings: AppSettings, modifier: Modifier) {
    val ui = vm.ui
    val arrows = vm.hint?.let { listOf(BoardArrow(it.first, it.second, HintBlue)) } ?: emptyList()
    ChessBoard(
        board = ui.board,
        flipped = vm.flipped,
        theme = settings.board,
        showFrame = settings.stockholmFrame,
        pieces = settings.pieces,
        modifier = modifier,
        selected = vm.selected,
        targets = vm.targets,
        lastMove = ui.lastMove,
        checkSquare = ui.checkSquare,
        arrows = arrows,
        showCoordinates = settings.showCoordinates,
        highlightLastMove = settings.highlightLastMove,
        showTargets = settings.showLegalMoves,
        animate = settings.animateMoves,
        animationKey = vm.animationKey,
        canPick = { vm.canPick(it) },
        onTap = { vm.onTap(it) },
        onDragStart = { vm.onDragStart(it) },
        onDrop = { f, t -> vm.onDrop(f, t) }
    )
}

@Composable
private fun PlayerBar(vm: GameViewModel, settings: AppSettings, color: Int) {
    val ui = vm.ui
    val toMove = ui.sideToMove == color && !ui.outcome.isOver
    // Pieces this player has taken are the opponent's losses.
    val taken = ui.lost[color xor 1]
    val advantage = if (color == Piece.WHITE) ui.material else -ui.material
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (toMove) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(14.dp)
                    .background(if (color == Piece.WHITE) Color(0xFFF5F5F5) else Color(0xFF222222), CircleShape)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                vm.playerName(color),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (toMove) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (vm.thinking && toMove && !(vm.mode == GameMode.COMPUTER && color == vm.humanColor)) {
                Spacer(Modifier.width(10.dp))
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            Spacer(Modifier.weight(1f))
            CapturedRow(settings.pieces, color xor 1, taken, advantage)
        }
    }
}

@Composable
private fun StatusCard(vm: GameViewModel) {
    val ui = vm.ui
    val text = when {
        ui.outcome.isOver -> ui.outcome.description
        vm.thinking -> "The computer is thinking…"
        vm.mode == GameMode.COMPUTER -> if (ui.checkSquare >= 0) "Check! Your move" else "Your move"
        else -> (if (ui.sideToMove == Piece.WHITE) "White" else "Black") + " to move" + if (ui.checkSquare >= 0) " — check!" else ""
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (ui.opening != null) {
            Text(ui.opening, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun Controls(
    canUndo: Boolean,
    gameOver: Boolean,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onResign: () -> Unit,
    onNew: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ControlButton(Icons.AutoMirrored.Filled.Undo, "Undo", canUndo, onUndo, Modifier.weight(1f))
        ControlButton(Icons.Filled.Lightbulb, "Hint", !gameOver, onHint, Modifier.weight(1f))
        ControlButton(Icons.Filled.Flag, "Resign", !gameOver, onResign, Modifier.weight(1f))
        ControlButton(Icons.Filled.Add, "New", true, onNew, Modifier.weight(1f))
    }
}

@Composable
private fun ControlButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier, shape = RoundedCornerShape(12.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1)
    }
}

@Composable
fun MoveList(sans: List<String>, startMoveNumber: Int, startsWithBlack: Boolean, modifier: Modifier = Modifier, current: Int = sans.size - 1) {
    // Pair moves into rows: "12. e4 e5".
    val rows = remember(sans, startsWithBlack) {
        val out = ArrayList<Triple<Int, String?, String?>>()
        var i = 0
        var n = startMoveNumber
        if (startsWithBlack && sans.isNotEmpty()) {
            out.add(Triple(n, null, sans[0])); i = 1; n++
        }
        while (i < sans.size) {
            out.add(Triple(n, sans[i], sans.getOrNull(i + 1)))
            i += 2; n++
        }
        out
    }
    val state = rememberLazyListState()
    LaunchedEffect(sans.size) { if (rows.isNotEmpty()) state.animateScrollToItem(rows.size - 1) }
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        if (sans.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                Text("No moves yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(state = state, modifier = Modifier.padding(vertical = 4.dp)) {
                itemsIndexed(rows) { idx, (num, w, b) ->
                    val whiteIndex = if (startsWithBlack) idx * 2 - 1 else idx * 2
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)) {
                        Text("$num.", Modifier.width(44.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        MoveCell(w, whiteIndex == current, Modifier.weight(1f))
                        MoveCell(b, whiteIndex + 1 == current, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoveCell(san: String?, highlighted: Boolean, modifier: Modifier) {
    Box(modifier) {
        if (san != null) {
            Text(
                san,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = if (highlighted) Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp) else Modifier.padding(horizontal = 6.dp)
            )
        }
    }
}
