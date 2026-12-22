package com.berna.openchess.ui.tri

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.berna.openchess.OpenChessApp
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.GameMode
import com.berna.openchess.engine.Levels
import com.berna.openchess.tri.TriLayout
import com.berna.openchess.tri.TriRules
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.components.AudioCheckboxes
import com.berna.openchess.ui.components.CapturedRow
import com.berna.openchess.ui.components.LevelPicker
import com.berna.openchess.ui.components.PromotionDialog
import com.berna.openchess.ui.components.ScreenHeader
import kotlin.math.roundToInt

@Composable
fun TriGameScreen(app: OpenChessApp, nav: Navigator) {
    val vm: TriGameViewModel = viewModel()
    val settings by app.settings.state.collectAsState()
    val ui = vm.ui
    var showNewGame by remember { mutableStateOf(ui.texts.isEmpty() && !ui.outcome.isOver) }
    var showRules by remember { mutableStateOf(false) }
    var confirmResign by remember { mutableStateOf(false) }
    var main3d by remember { mutableStateOf(app.triGames.main3d) }
    val show3d = true

    val marks = TriMarks(
        selected = vm.selected,
        targets = vm.targets,
        selectedBoard = vm.selectedBoard,
        boardTargets = vm.boardTargets,
        lastFrom = ui.lastFrom,
        lastTo = ui.lastTo,
        lastPinFrom = ui.lastPinFrom,
        lastPinTo = ui.lastPinTo,
        checkCell = ui.checkCell,
        movableBoards = ui.movableBoards
    )
    val title = "Tri-Level Chess · " + vm.rules.short +
        if (vm.mode == GameMode.COMPUTER) " · level ${vm.level}" else " · two players"

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title, onBack = { nav.back() }) {
            IconButton(onClick = { showRules = true }) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "How to play")
            }
            IconButton(onClick = { main3d = !main3d; app.triGames.main3d = main3d }) {
                Icon(
                    if (main3d) Icons.Filled.Layers else Icons.Filled.ViewInAr,
                    contentDescription = if (main3d) "Flat levels in the middle" else "3D view in the middle"
                )
            }
            IconButton(onClick = { vm.flip() }) { Icon(Icons.Filled.SwapVert, contentDescription = "Flip the boards") }
        }

        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
            val density = LocalDensity.current
            val fullWidth = maxWidth
            val w = with(density) { maxWidth.toPx() }
            val h = with(density) { maxHeight.toPx() }
            val side = with(density) { 330.dp.toPx() }
            val strip = with(density) { 104.dp.toPx() }
            val wideL = TriLayout(true, false)
            val tallL = TriLayout(false, false)
            // Wide staircase across the whole width, with the status and the 3D view in its
            // empty corners; or the stacked levels with a column beside them. Biggest squares win.
            val stairUnit = minOf(w / wideL.width, (h - strip) / wideL.height)
            val tallUnit = minOf((w - side) / tallL.width, h / tallL.height)
            val minUnit = with(density) { 28.dp.toPx() }
            val board: @Composable (Modifier, Boolean) -> Unit = { m, wide ->
                TriLevelsBoard(
                    position = ui.position,
                    marks = marks,
                    theme = settings.board,
                    pieces = settings.pieces,
                    flipped = vm.flipped,
                    wide = wide,
                    showCoordinates = settings.showCoordinates,
                    modifier = m,
                    onCell = vm::onCellTap,
                    onHandle = vm::onHandleTap,
                    onPin = vm::onPinTap
                )
            }
            val view3d: @Composable (Modifier, Boolean) -> Unit = { m, sideways ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = m
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Tri3DView(ui.position, marks, settings.board, settings.pieces, vm.flipped, Modifier.fillMaxSize().padding(6.dp), sideways)
                        Text(
                            "Drag to turn",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                        )
                    }
                }
            }
            val info: @Composable (Modifier) -> Unit = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusCard(vm)
                    CapturedLine(vm, settings)
                    if (show3d) view3d(Modifier.fillMaxWidth().aspectRatio(1.15f), false)
                    MoveList(ui.texts, Modifier.weight(1f).fillMaxWidth())
                    Buttons(vm, onNew = { showNewGame = true }, onResign = { confirmResign = true })
                    AudioCheckboxes(app, games = true)
                }
            }

            // The 3D view, playable: tap a piece, then a square; drag to turn.
            val play3d: @Composable (Modifier) -> Unit = { m ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = m
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Tri3DView(
                            ui.position, marks, settings.board, settings.pieces, vm.flipped,
                            Modifier.fillMaxSize().padding(6.dp),
                            onCell = vm::onCellTap, onPin = vm::onPinTap
                        )
                        Text(
                            "Drag to turn · tap a piece, then a square" +
                                if (vm.rules.movableBoards) " · pick up attack boards by their handles on the levels" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                        )
                    }
                }
            }
            val statusOverlay: @Composable () -> Unit = {
                Column(Modifier.padding(10.dp).widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusCard(vm)
                    CapturedLine(vm, settings)
                }
            }
            val bottomBar: @Composable (Modifier) -> Unit = { m ->
                if (fullWidth >= 700.dp) {
                    Row(m, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoveList(ui.texts, Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Buttons(vm, onNew = { showNewGame = true }, onResign = { confirmResign = true })
                            AudioCheckboxes(app, games = true)
                        }
                    }
                } else {
                    Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Buttons(vm, onNew = { showNewGame = true }, onResign = { confirmResign = true })
                        MoveList(ui.texts, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            if (main3d) {
                if (w > h) {
                    // Landscape: 3D on the left, the stacked levels on the right.
                    Row(Modifier.fillMaxSize().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                play3d(Modifier.fillMaxSize())
                                statusOverlay()
                            }
                            bottomBar(Modifier.fillMaxWidth().height(112.dp))
                        }
                        board(Modifier.fillMaxHeight().aspectRatio(tallL.width / tallL.height), false)
                    }
                } else {
                    // Portrait: 3D on top, the levels as a staircase below.
                    Column(Modifier.fillMaxSize().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            play3d(Modifier.fillMaxSize())
                            statusOverlay()
                        }
                        board(Modifier.fillMaxWidth().aspectRatio(wideL.width / wideL.height), true)
                        bottomBar(Modifier.fillMaxWidth().height(if (fullWidth >= 700.dp) 112.dp else 150.dp))
                    }
                }
            } else if (maxOf(stairUnit, tallUnit) < minUnit) {
                // Small phone: the levels at full width, everything else below, scrolling.
                val l = if (w > h) wideL else tallL
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    board(Modifier.fillMaxWidth().aspectRatio(l.width / l.height), w > h)
                    StatusCard(vm)
                    CapturedLine(vm, settings)
                    Buttons(vm, onNew = { showNewGame = true }, onResign = { confirmResign = true })
                    if (show3d) view3d(Modifier.fillMaxWidth().aspectRatio(1.15f), false)
                    MoveList(ui.texts, Modifier.fillMaxWidth().heightIn(max = 260.dp))
                    AudioCheckboxes(app, games = true)
                }
            } else if (stairUnit >= tallUnit) {
                val unitDp = with(density) { stairUnit.toDp() }
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().height(unitDp * wideL.height)) {
                        board(Modifier.fillMaxSize(), true)
                        // Centre the staircase horizontally, as the board itself does.
                        val left = (fullWidth - unitDp * wideL.width) / 2
                        val tl = wideL.freeTopLeft()
                        Column(
                            Modifier
                                .padding(start = left + unitDp * (tl.x + 0.1f), top = unitDp * (tl.y + 0.1f))
                                .width(unitDp * (tl.w - 0.2f))
                                .height(unitDp * (tl.h - 0.2f)),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusCard(vm)
                            CapturedLine(vm, settings)
                        }
                        if (show3d) {
                            val br = wideL.freeBottomRight()
                            view3d(
                                Modifier
                                    .padding(start = left + unitDp * (br.x + 0.1f), top = unitDp * (br.y + 0.05f))
                                    .width(unitDp * (br.w - 0.2f))
                                    .height(unitDp * (br.h - 0.1f)),
                                true
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().weight(1f).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        MoveList(ui.texts, Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.width(360.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Buttons(vm, onNew = { showNewGame = true }, onResign = { confirmResign = true })
                            AudioCheckboxes(app, games = true)
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    board(Modifier.weight(1f).fillMaxHeight(), false)
                    info(Modifier.width(318.dp).fillMaxHeight().padding(bottom = 8.dp))
                }
            }
        }
    }

    vm.pendingPromotion?.let {
        PromotionDialog(settings.pieces, vm.sideToMove, onChoose = { t -> vm.choosePromotion(t) }, onDismiss = { vm.cancelPromotion() })
    }

    if (showNewGame) {
        TriNewGameDialog(
            initialRules = app.triGames.lastRules,
            initialLevel = app.triGames.lastLevel,
            initialColor = app.triGames.lastColor,
            settings = settings,
            onDismiss = { showNewGame = false },
            onStart = { mode, rules, color, level ->
                app.triGames.lastRules = rules
                app.triGames.lastLevel = level
                app.triGames.lastColor = color
                vm.newGame(mode, rules, color, level)
                showNewGame = false
            }
        )
    }

    if (showRules) TriRulesDialog(vm.rules) { showRules = false }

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
            vm.mode == GameMode.COMPUTER && o.winner == vm.humanColor -> "You won!"
            vm.mode == GameMode.COMPUTER -> "The computer won"
            else -> if (o.winner == Piece.WHITE) "White wins" else "Black wins"
        }
        AlertDialog(
            onDismissRequest = { vm.showResult = false },
            title = { Text(headline) },
            text = { Text(o.description + "." + (vm.progressNews?.let { "\n\n$it" } ?: "")) },
            confirmButton = { Button(onClick = { vm.showResult = false; showNewGame = true }) { Text("New game") } },
            dismissButton = { TextButton(onClick = { vm.showResult = false }) { Text("Look at the boards") } }
        )
    }
}

@Composable
private fun StatusCard(vm: TriGameViewModel) {
    val ui = vm.ui
    val text = when {
        ui.outcome.isOver -> ui.outcome.description
        vm.thinking -> "The computer is thinking…"
        else -> {
            val who = if (vm.sideToMove == Piece.WHITE) "White" else "Black"
            val turn = if (vm.mode == GameMode.COMPUTER && vm.sideToMove == vm.humanColor) "Your move ($who)" else "$who to move"
            if (ui.checkCell >= 0) "$turn · check!" else turn
        }
    }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (vm.thinking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                }
                Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                "Move ${vm.moveNumber} · ${vm.playerName(Piece.WHITE)} vs ${vm.playerName(Piece.BLACK)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            vm.notice?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun CapturedLine(vm: TriGameViewModel, settings: AppSettings) {
    val ui = vm.ui
    Column {
        // Pieces White has taken are Black's lost pieces, and the other way round.
        CapturedRow(settings.pieces, Piece.BLACK, ui.lost[Piece.BLACK], if (ui.material > 0) ui.material else 0)
        CapturedRow(settings.pieces, Piece.WHITE, ui.lost[Piece.WHITE], if (ui.material < 0) -ui.material else 0)
    }
}

@Composable
private fun MoveList(texts: List<String>, modifier: Modifier) {
    val state = rememberLazyListState()
    val rows = (texts.size + 1) / 2
    LaunchedEffect(texts.size) { if (rows > 0) state.animateScrollToItem(rows - 1) }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
    ) {
        if (texts.isEmpty()) {
            Text(
                "Moves appear here. Squares are named by file, rank and level, for example b3N.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        } else {
            LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp)) {
                itemsIndexed(List(rows) { it }) { i, _ ->
                    Row {
                        Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(34.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(texts[2 * i], fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f))
                        Text(texts.getOrElse(2 * i + 1) { "" }, fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Buttons(vm: TriGameViewModel, onNew: () -> Unit, onResign: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        FilledTonalButton(onClick = onNew, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("New")
        }
        FilledTonalButton(onClick = { vm.undo() }, enabled = vm.ui.texts.isNotEmpty(), modifier = Modifier.weight(1f)) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Undo")
        }
        FilledTonalButton(onClick = onResign, enabled = !vm.ui.outcome.isOver, modifier = Modifier.weight(1f)) {
            Icon(Icons.Filled.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Resign")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriNewGameDialog(
    initialRules: TriRules,
    initialLevel: Int,
    initialColor: Int,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onStart: (mode: GameMode, rules: TriRules, color: Int, level: Int) -> Unit
) {
    var mode by remember { mutableStateOf(GameMode.COMPUTER) }
    var rules by remember { mutableStateOf(initialRules) }
    var color by remember { mutableIntStateOf(initialColor.coerceIn(0, 2)) }
    var level by remember { mutableIntStateOf(initialLevel.coerceIn(1, settings.maxLevel)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Tri-Level game") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == GameMode.COMPUTER, onClick = { mode = GameMode.COMPUTER }, label = { Text("Computer") })
                    FilterChip(selected = mode == GameMode.TWO_PLAYERS, onClick = { mode = GameMode.TWO_PLAYERS }, label = { Text("Two players") })
                }
                Text("Rules", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (r in TriRules.values()) FilterChip(selected = rules == r, onClick = { rules = r }, label = { Text(r.title) })
                }
                Text(
                    if (rules == TriRules.FEDERATION)
                        "Attack boards move from pin to pin, carrying at most one piece. Castling and en passant are allowed."
                    else
                        "The attack boards stay where they are. No castling and no en passant: a good way to learn the levels.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (mode == GameMode.COMPUTER) {
                    Text("Your colour", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("White", "Random", "Black").forEachIndexed { i, label ->
                            val value = when (i) { 0 -> 0; 1 -> 2; else -> 1 }
                            FilterChip(selected = color == value, onClick = { color = value }, label = { Text(label) })
                        }
                    }
                    LevelPicker(level, { level = it }, settings)
                }
            }
        },
        confirmButton = { Button(onClick = { onStart(mode, rules, color, level) }) { Text("Start") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun TriRulesDialog(rules: TriRules, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How to play Tri-Level Chess") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((head, body) in TRI_RULES_TEXT) {
                    if (head == "Federation rules" && rules == TriRules.SIMPLE) {
                        Text("You are playing the simple rules: everything below this point is switched off.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(head, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private val TRI_RULES_TEXT = listOf(
    "The board" to
        "Three 4×4 main boards are stacked: White's level (W) at the bottom, the Neutral level (N) in the middle " +
        "and Black's level (B) at the top. Four small 2×2 attack boards stand on pins at the corners of the main " +
        "boards. Seen from above, all squares form files z, a, b, c, d, e and ranks 0 to 9, and the levels overlap: " +
        "b4 exists on W and on N, for example. A square is named by file, rank and level: b3N, or z0QL1 on an attack board.",
    "Moving pieces" to
        "Pieces move as in ordinary chess, judged from above, and may finish on any level that has the target " +
        "square. A move straight up or down is not allowed. Any piece in a column, on any level, blocks rooks, " +
        "bishops and queens from passing through it; knights jump. A slide stops where squares are missing.",
    "Pawns" to
        "Pawns move forward one square, or two on their first move if the square in between is empty on every level. " +
        "White promotes on ranks 8 and 9, Black on ranks 1 and 0.",
    "Check" to
        "A piece attacks a whole column, so a king is in check whatever level the attacker stands on. " +
        "Checkmate wins; stalemate, threefold repetition, the fifty-move rule and bare kings are draws.",
    "Federation rules" to
        "Instead of moving a piece, you may move an attack board that is empty or carries just one piece. " +
        "An empty board belongs to its first owner; a board with one piece belongs to that piece's owner. " +
        "It moves one or two pins along its side (QL1 to QL3, say) or straight across (QL4 to KL4). A loaded board " +
        "may only go forward or across; an empty one may also go back. A pawn carried onto its promotion rank becomes a queen. " +
        "To pick a board up, tap the handle next to it, then tap a highlighted empty pin.",
    "Castling and en passant" to
        "King side: king and rook swap places on their attack board. Queen side, once the queen has left: " +
        "the king goes to the queen's square and the rook to the king's. Neither may have moved, and the king may not be in check. " +
        "En passant works as usual, and the capturing pawn may land on any level of the square it passes.",
    "Where the rules come from" to
        "The game appears in the Star Trek series. The layout follows Franz Joseph's Star Fleet Technical Manual; " +
        "the rules follow Andrew Bartmess's Federation Standard rules, with Jens Meder's tournament rules where " +
        "Bartmess leaves a question open. OpenChess is not affiliated with Star Trek or its owners."
)
