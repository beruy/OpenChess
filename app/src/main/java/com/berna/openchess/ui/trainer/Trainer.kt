package com.berna.openchess.ui.trainer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.berna.openchess.OpenChessApp
import com.berna.openchess.audio.Narrator
import com.berna.openchess.audio.Sounds
import com.berna.openchess.chess.Game
import com.berna.openchess.chess.Move
import com.berna.openchess.chess.Notation
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.OpeningLine
import com.berna.openchess.data.Say
import com.berna.openchess.data.SpeechScript
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.Screen
import com.berna.openchess.ui.board.BoardArrow
import com.berna.openchess.ui.board.ChessBoard
import com.berna.openchess.ui.components.AudioCheckboxes
import com.berna.openchess.ui.components.ListenButton
import com.berna.openchess.ui.components.PromotionDialog
import com.berna.openchess.ui.components.ScreenHeader
import com.berna.openchess.ui.theme.CorrectGreen
import com.berna.openchess.ui.theme.HintBlue
import com.berna.openchess.ui.theme.WrongRed
import kotlinx.coroutines.delay

private fun strip(s: String) = s.trimEnd('+', '#', '!', '?')

/** Board on the left (landscape) or on top (portrait), panel beside or below it. */
@Composable
private fun TrainerLayout(board: @Composable (Modifier) -> Unit, panel: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight * 1.1f) {
            Row(Modifier.fillMaxSize().padding(12.dp)) {
                board(Modifier.fillMaxHeight())
                Spacer(Modifier.width(16.dp))
                Column(
                    Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = panel
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                board(Modifier.fillMaxWidth())
                panel()
            }
        }
    }
}

// ====================================================================== Study

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyScreen(app: OpenChessApp, lineId: String, nav: Navigator) {
    val line = app.openings.line(lineId) ?: return
    val op = app.openings.openingOf(line) ?: return
    val settings by app.settings.state.collectAsState()

    // Positions after 0..n moves, with the move that led to each.
    val frames = remember(line.id) {
        val g = Game()
        val out = ArrayList<Triple<IntArray, Int, Int>>() // board, last move, check square
        out.add(Triple(g.position.board.copyOf(), Move.NONE, -1))
        val moves = ArrayList<Int>()
        for (san in line.moves) {
            val m = Notation.parse(g.position, san)
            if (m == Move.NONE) break
            moves.add(m)
            g.play(m)
            val pos = g.position
            out.add(Triple(pos.board.copyOf(), m, if (pos.inCheck()) pos.kingSq[pos.side] else -1))
        }
        out to moves
    }
    val (positions, moves) = frames
    var step by remember { mutableIntStateOf(0) }
    var animKey by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }

    /** Speech for the move that led to position [n] (1-based), plus the note after the last move. */
    fun stepText(n: Int): List<Say> = SpeechScript.studyStep(line, n)

    fun goTo(n: Int, manual: Boolean = true) {
        val target = n.coerceIn(0, moves.size)
        if (manual) playing = false
        if (target == step + 1) {
            animKey++
            val m = moves[step]
            app.sounds.play(if (Move.isCapture(m)) Sounds.Kind.CAPTURE else Sounds.Kind.MOVE, if (settings.animateMoves) 160L else 0L)
        }
        val changed = target != step
        step = target
        if (manual && changed && target > 0) app.narrate(stepText(target))
    }

    // Autoplay: step through the line, reading each move and waiting for the voice.
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        if (step >= moves.size) goTo(0, manual = false)
        delay(400)
        while (step < moves.size) {
            goTo(step + 1, manual = false)
            val voice = app.settings.state.value.narration && app.narrator.status.value == Narrator.Status.READY
            if (voice) {
                app.narrator.speakAndWait(stepText(step))
                delay(300)
            } else {
                delay(1300)
            }
        }
        playing = false
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("${op.name} — ${line.name}", onBack = { nav.back() })
        TrainerLayout(
            board = { m ->
                val frame = positions[step]
                ChessBoard(
                    board = frame.first,
                    flipped = op.side == Piece.BLACK,
                    theme = settings.board,
                    showFrame = settings.stockholmFrame,
                    pieces = settings.pieces,
                    modifier = m,
                    lastMove = frame.second,
                    checkSquare = frame.third,
                    arrows = if (step < moves.size) listOf(BoardArrow(Move.from(moves[step]), Move.to(moves[step]), HintBlue)) else emptyList(),
                    showCoordinates = settings.showCoordinates,
                    animate = settings.animateMoves,
                    animationKey = animKey,
                    canPick = { false },
                    onTap = { goTo(step + 1) }
                )
            }
        ) {
            AudioCheckboxes(app, games = false)
            Text(
                "You play ${if (op.side == Piece.WHITE) "White" else "Black"}. Step through the line; the arrow shows the next move.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { playing = !playing }) {
                    Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play the line")
                }
                FilledTonalIconButton(onClick = { goTo(0) }) { Icon(Icons.Filled.SkipPrevious, "Start") }
                FilledTonalIconButton(onClick = { goTo(step - 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back") }
                FilledTonalIconButton(onClick = { goTo(step + 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Forward") }
                FilledTonalIconButton(onClick = { goTo(moves.size) }) { Icon(Icons.Filled.SkipNext, "End") }
                Text("${step} / ${moves.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for ((i, san) in line.moves.withIndex()) {
                    val label = if (i % 2 == 0) "${i / 2 + 1}. $san" else san
                    val current = i == step - 1
                    Text(
                        label,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                        color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .background(
                                if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { goTo(i + 1) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (line.note.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Text(line.note, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ListenButton(app.narrator, "Listen to the line") { SpeechScript.line(line) }
                Button(onClick = { nav.replace(Screen.Drill(listOf(line.id), line.name)) }) { Text("Drill this line") }
            }
            Text(
                if (settings.narration) "Moves are read aloud as you step. Press ▶ to play the whole line."
                else "Press ▶ to play the whole line. Turn on \"Read lessons aloud\" in Settings to hear the moves.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ====================================================================== Drill

private data class LineResult(val line: OpeningLine, val mistakes: Int)

@Composable
fun DrillScreen(app: OpenChessApp, lineIds: List<String>, title: String, nav: Navigator) {
    val lines = remember(lineIds) { lineIds.mapNotNull { app.openings.line(it) } }
    if (lines.isEmpty()) return
    val settings by app.settings.state.collectAsState()

    var lineIndex by remember { mutableIntStateOf(0) }
    var game by remember { mutableStateOf(Game()) }
    var version by remember { mutableIntStateOf(0) }   // bumps when [game] changes
    var played by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    var wrongHere by remember { mutableIntStateOf(0) }
    var showAnswer by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<Pair<String, Color>?>(null) }
    var lineDone by remember { mutableStateOf(false) }
    var selected by remember { mutableIntStateOf(-1) }
    var targets by remember { mutableStateOf(emptySet<Int>()) }
    var promotion by remember { mutableStateOf<List<Int>?>(null) }
    var animKey by remember { mutableIntStateOf(0) }
    val results = remember { mutableStateListOf<LineResult>() }

    val line = lines[lineIndex.coerceAtMost(lines.size - 1)]
    val op = app.openings.openingOf(line)
    val side = op?.side ?: Piece.WHITE
    val finishedAll = results.size == lines.size

    fun expectedMove(): Int = if (played < line.moves.size) Notation.parse(game.position, line.moves[played]) else Move.NONE

    fun finishLine() {
        lineDone = true
        app.progress.record(line.id, mistakes)
        results.add(LineResult(line, mistakes))
        app.sounds.play(Sounds.Kind.END, 500)
        feedback = if (mistakes == 0) "Perfect! Line complete." to CorrectGreen
        else "Line complete with $mistakes mistake${if (mistakes == 1) "" else "s"} — it will come back soon." to WrongRed
        app.narrate(if (mistakes == 0) SpeechScript.PERFECT else SpeechScript.WITH_MISTAKES)
    }

    fun playMove(m: Int, announce: Boolean = false, dragged: Boolean = false) {
        val capture = Move.isCapture(m)
        val san = game.play(m)
        if (announce) app.narrate(listOf(Say.MoveSan(san)))
        played++
        version++
        animKey++
        app.sounds.play(
            when {
                game.position.inCheck() -> Sounds.Kind.CHECK
                capture -> Sounds.Kind.CAPTURE
                else -> Sounds.Kind.MOVE
            },
            if (settings.animateMoves && !dragged) 160L else 0L
        )
        if (played >= line.moves.size) finishLine()
    }

    fun startLine(i: Int) {
        lineIndex = i
        game = Game()
        version++
        played = 0
        mistakes = 0
        wrongHere = 0
        showAnswer = false
        feedback = null
        lineDone = false
        selected = -1
        targets = emptySet()
    }

    fun attempt(m: Int, dragged: Boolean = false) {
        selected = -1
        targets = emptySet()
        val expected = expectedMove()
        if (expected == Move.NONE) return
        val san = Notation.san(game.position, m)
        if (m == expected || strip(san) == strip(line.moves[played])) {
            wrongHere = 0
            showAnswer = false
            feedback = "Correct: $san" to CorrectGreen
            app.narrate(SpeechScript.CORRECT)
            playMove(m, dragged = dragged)
        } else {
            if (wrongHere == 0) mistakes++
            wrongHere++
            if (wrongHere >= 2) showAnswer = true
            feedback = "$san is not the move in this line." + (if (showAnswer) " The arrow shows it." else " Try again.") to WrongRed
            app.narrate(if (showAnswer) SpeechScript.WRONG_SHOWN else SpeechScript.WRONG)
        }
    }

    // The opponent's moves are played automatically.
    LaunchedEffect(lineIndex, version, lineDone) {
        if (!lineDone && played < line.moves.size && game.sideToMove != side) {
            delay(if (played == 0) 500 else 650)
            val m = expectedMove()
            if (m != Move.NONE) playMove(m, announce = true)
        }
    }

    val userTurn = !lineDone && game.sideToMove == side && played < line.moves.size

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Drill: $title", onBack = { nav.back() })
        if (lines.size > 1) {
            LinearProgressIndicator(
                progress = { results.size / lines.size.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
        TrainerLayout(
            board = { mod ->
                @Suppress("UNUSED_VARIABLE") val v = version
                val pos = game.position
                val expected = if (showAnswer && userTurn) expectedMove() else Move.NONE
                ChessBoard(
                    board = pos.board.copyOf(),
                    flipped = side == Piece.BLACK,
                    theme = settings.board,
                    showFrame = settings.stockholmFrame,
                    pieces = settings.pieces,
                    modifier = mod,
                    selected = selected,
                    targets = targets,
                    lastMove = game.lastMove(),
                    checkSquare = if (pos.inCheck()) pos.kingSq[pos.side] else -1,
                    arrows = if (expected != Move.NONE) listOf(BoardArrow(Move.from(expected), Move.to(expected), HintBlue)) else emptyList(),
                    showCoordinates = settings.showCoordinates,
                    highlightLastMove = settings.highlightLastMove,
                    showTargets = settings.showLegalMoves,
                    animate = settings.animateMoves,
                    animationKey = animKey,
                    canPick = { sq -> userTurn && pos.board[sq] != Piece.EMPTY && Piece.color(pos.board[sq]) == side },
                    onTap = { sq ->
                        if (!userTurn) return@ChessBoard
                        if (selected >= 0 && sq in targets) {
                            val c = game.legalMoves().filter { Move.from(it) == selected && Move.to(it) == sq }
                            if (c.size > 1) promotion = c else if (c.size == 1) attempt(c[0])
                        } else if (pos.board[sq] != Piece.EMPTY && Piece.color(pos.board[sq]) == side && sq != selected) {
                            selected = sq
                            targets = game.legalMoves().filter { Move.from(it) == sq }.map { Move.to(it) }.toSet()
                        } else {
                            selected = -1; targets = emptySet()
                        }
                    },
                    onDragStart = { sq ->
                        if (userTurn) {
                            selected = sq
                            targets = game.legalMoves().filter { Move.from(it) == sq }.map { Move.to(it) }.toSet()
                        }
                    },
                    onDrop = { from, to ->
                        if (userTurn) {
                            val c = game.legalMoves().filter { Move.from(it) == from && Move.to(it) == to }
                            if (c.size > 1) promotion = c else if (c.size == 1) attempt(c[0], dragged = true)
                        }
                    }
                )
            }
        ) {
            AudioCheckboxes(app, games = false)
            DrillPanel(
                settings = settings,
                openingName = op?.name ?: "",
                line = line,
                side = side,
                lineNumber = lineIndex + 1,
                lineCount = lines.size,
                played = played,
                userTurn = userTurn,
                feedback = feedback,
                lineDone = lineDone,
                finishedAll = finishedAll,
                results = results,
                onShowAnswer = {
                    if (!showAnswer) { if (wrongHere == 0) mistakes++; wrongHere++; showAnswer = true }
                    if (played < line.moves.size) {
                        app.narrate(listOf(Say.Text(SpeechScript.THE_MOVE_IS), Say.MoveSan(line.moves[played])))
                    }
                },
                onNext = { startLine(lineIndex + 1) },
                onAgain = { results.clear(); startLine(0) },
                onRetryLine = {
                    results.removeAt(results.lastIndex)
                    startLine(lineIndex)
                },
                onStudy = { nav.go(Screen.Study(line.id)) },
                onClose = { nav.back() }
            )
        }
    }

    promotion?.let { cands ->
        PromotionDialog(
            settings.pieces, side,
            onChoose = { t -> promotion = null; cands.firstOrNull { Move.promo(it) == t }?.let { attempt(it) } },
            onDismiss = { promotion = null; selected = -1; targets = emptySet() }
        )
    }
}

@Composable
private fun DrillPanel(
    settings: AppSettings,
    openingName: String,
    line: OpeningLine,
    side: Int,
    lineNumber: Int,
    lineCount: Int,
    played: Int,
    userTurn: Boolean,
    feedback: Pair<String, Color>?,
    lineDone: Boolean,
    finishedAll: Boolean,
    results: List<LineResult>,
    onShowAnswer: () -> Unit,
    onNext: () -> Unit,
    onAgain: () -> Unit,
    onRetryLine: () -> Unit,
    onStudy: () -> Unit,
    onClose: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(openingName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "${line.name}" + if (lineCount > 1) "  ·  line $lineNumber of $lineCount" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            when {
                lineDone -> "Done."
                userTurn -> "Your move as ${if (side == Piece.WHITE) "White" else "Black"}. Play the move from the line."
                else -> "Opponent is replying…"
            },
            style = MaterialTheme.typography.bodyLarge
        )
        // Moves played so far, the rest hidden.
        Text(
            line.moves.take(played).withIndex().joinToString(" ") { (i, s) -> if (i % 2 == 0) "${i / 2 + 1}. $s" else s } +
                if (played < line.moves.size) "  …" else "",
            style = MaterialTheme.typography.bodyMedium
        )
        feedback?.let { (msg, color) ->
            Surface(shape = RoundedCornerShape(12.dp), color = color.copy(alpha = 0.18f)) {
                Text(msg, Modifier.padding(12.dp).fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        if (!lineDone) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onShowAnswer, enabled = userTurn) { Text("Show me") }
                OutlinedButton(onClick = onStudy) { Text("Study the line") }
            }
        } else if (!finishedAll || lineNumber < lineCount) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onNext) { Text("Next line") }
                OutlinedButton(onClick = onRetryLine) { Text("Repeat this line") }
            }
        } else {
            val perfect = results.count { it.mistakes == 0 }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Session complete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$perfect of ${results.size} line${if (results.size == 1) "" else "s"} without a mistake.")
                    for (r in results) {
                        Text(
                            (if (r.mistakes == 0) "✓ " else "✗ ") + r.line.name +
                                if (r.mistakes > 0) " (${r.mistakes})" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAgain) { Text("Drill again") }
                FilledTonalButton(onClick = onClose) { Text("Done") }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
