package com.berna.openchess.ui.tri

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.berna.openchess.OpenChessApp
import com.berna.openchess.audio.Sounds
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.GameMode
import com.berna.openchess.data.SavedTriGame
import com.berna.openchess.engine.Levels
import com.berna.openchess.tri.TriComputer
import com.berna.openchess.tri.TriGame
import com.berna.openchess.tri.TriMove
import com.berna.openchess.tri.TriOutcome
import com.berna.openchess.tri.TriPosition
import com.berna.openchess.tri.TriRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Everything the Tri-Level screen draws, rebuilt after each change. */
data class TriUi(
    /** A copy of the position, for drawing only. */
    val position: TriPosition = TriPosition.start(TriRules.FEDERATION),
    val texts: List<String> = emptyList(),
    /** Cells of the last piece move (-1 if none). */
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    /** Pins of the last attack-board move (-1 if none). */
    val lastPinFrom: Int = -1,
    val lastPinTo: Int = -1,
    val checkCell: Int = -1,
    val outcome: TriOutcome = TriOutcome.ONGOING,
    val lost: List<List<Int>> = listOf(emptyList(), emptyList()),
    val material: Int = 0,
    /** Attack boards the player to move may pick up. */
    val movableBoards: Set<Int> = emptySet()
)

class TriGameViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OpenChessApp
    private val ai = TriComputer()
    private val engineLock = Mutex()

    private var game = TriGame(TriRules.FEDERATION)
    private var legal: List<Int> = emptyList()
    private var token = 0

    var rules by mutableStateOf(TriRules.FEDERATION)
        private set
    var mode by mutableStateOf(GameMode.COMPUTER)
        private set
    var humanColor by mutableIntStateOf(Piece.WHITE)
        private set
    var level by mutableIntStateOf(3)
        private set
    var flipped by mutableStateOf(false)
        private set
    var ui by mutableStateOf(TriUi())
        private set
    var selected by mutableIntStateOf(-1)
        private set
    var targets by mutableStateOf(emptySet<Int>())
        private set
    var selectedBoard by mutableIntStateOf(-1)
        private set
    var boardTargets by mutableStateOf(emptySet<Int>())
        private set
    var pendingPromotion by mutableStateOf<List<Int>?>(null)
        private set
    var thinking by mutableStateOf(false)
        private set
    var showResult by mutableStateOf(false)
    /** What the last win did for the level ladder, shown in the result dialog. */
    var progressNews by mutableStateOf<String?>(null)
        private set
    /** A game counts once, even if moves are taken back and the win is played again. */
    private var winCounted = false
    /** A short line under the board, such as why a tap did nothing. */
    var notice by mutableStateOf<String?>(null)
        private set

    init {
        val saved = app.triGames.load()
        if (saved != null) {
            restore(saved)
        }
        refresh()
        maybeStartEngine()
    }

    val hasGame: Boolean get() = game.ply > 0 && !game.outcome().isOver
    val moveNumber: Int get() = game.ply / 2 + 1
    val sideToMove: Int get() = game.position.side

    fun playerName(color: Int): String = when {
        mode == GameMode.TWO_PLAYERS -> if (color == Piece.WHITE) "White" else "Black"
        color == humanColor -> "You"
        else -> "Computer · level $level"
    }

    // ------------------------------------------------------------------ new game / restore

    fun newGame(newMode: GameMode, newRules: TriRules, color: Int, newLevel: Int) {
        cancelEngine()
        mode = newMode
        rules = newRules
        humanColor = when (color) {
            0 -> Piece.WHITE
            1 -> Piece.BLACK
            else -> if (Random.nextBoolean()) Piece.WHITE else Piece.BLACK
        }
        level = newLevel.coerceIn(1, 10)
        flipped = newMode == GameMode.COMPUTER && humanColor == Piece.BLACK
        game = TriGame(newRules)
        winCounted = false
        progressNews = null
        clearSelection()
        showResult = false
        notice = null
        refresh()
        save()
        maybeStartEngine()
    }

    private fun restore(s: SavedTriGame) {
        game = TriGame.replay(s.rules, s.moves, s.resignedBy)
        rules = s.rules
        mode = s.mode
        humanColor = s.humanColor
        level = s.level
        flipped = s.flipped
    }

    private fun save() {
        app.triGames.save(SavedTriGame(rules, mode, humanColor, level, game.moves.toList(), flipped, game.resignedBy))
    }

    // ------------------------------------------------------------------ input

    private fun isHumanTurn(): Boolean =
        !thinking && !ui.outcome.isOver && (mode == GameMode.TWO_PLAYERS || game.position.side == humanColor)

    fun onCellTap(cell: Int) {
        if (!isHumanTurn()) return
        notice = null
        val p = game.position.board[cell]
        when {
            selected >= 0 && cell in targets -> tryMove(selected, cell)
            p != 0 && (p shr 3 and 1) == game.position.side && cell != selected -> select(cell)
            else -> clearSelection()
        }
    }

    fun onHandleTap(board: Int) {
        if (!isHumanTurn()) return
        notice = null
        if (selectedBoard == board) {
            clearSelection()
            return
        }
        val moves = legal.filter { TriMove.isBoardMove(it) && TriMove.from(it) == board }
        clearSelection()
        if (moves.isEmpty()) {
            notice = boardNotice(board)
            return
        }
        selectedBoard = board
        boardTargets = moves.map { TriMove.to(it) }.toSet()
    }

    private fun boardNotice(board: Int): String {
        val pos = game.position
        val cargo = pos.boardCargo(board)
        return when {
            cargo == -2 -> "An attack board can only move with one piece or none on it."
            pos.boardController(board) != pos.side -> "This attack board belongs to the other player now."
            else -> "This attack board has nowhere to go: every pin it could reach is taken, or the move would leave your king in check."
        }
    }

    fun onPinTap(pin: Int) {
        if (!isHumanTurn()) return
        if (selectedBoard >= 0 && pin in boardTargets) {
            val m = legal.firstOrNull { TriMove.isBoardMove(it) && TriMove.from(it) == selectedBoard && TriMove.to(it) == pin }
            if (m != null) apply(m)
        } else {
            clearSelection()
        }
    }

    private fun select(cell: Int) {
        clearSelection()
        selected = cell
        targets = legal.filter { !TriMove.isBoardMove(it) && TriMove.from(it) == cell }.map { TriMove.to(it) }.toSet()
    }

    private fun clearSelection() {
        selected = -1
        targets = emptySet()
        selectedBoard = -1
        boardTargets = emptySet()
    }

    private fun tryMove(from: Int, to: Int) {
        val candidates = legal.filter { !TriMove.isBoardMove(it) && TriMove.from(it) == from && TriMove.to(it) == to }
        when {
            candidates.isEmpty() -> clearSelection()
            candidates.size > 1 -> pendingPromotion = candidates
            else -> apply(candidates[0])
        }
    }

    fun choosePromotion(type: Int) {
        val m = pendingPromotion?.firstOrNull { TriMove.promo(it) == type }
        pendingPromotion = null
        if (m != null) apply(m) else clearSelection()
    }

    fun cancelPromotion() {
        pendingPromotion = null
        clearSelection()
    }

    private fun apply(m: Int) {
        val capture = game.position.isCapture(m)
        if (!game.play(m)) return
        token++
        clearSelection()
        val outcome = game.outcome()
        app.sounds.play(
            when {
                game.position.inCheck() -> Sounds.Kind.CHECK
                capture -> Sounds.Kind.CAPTURE
                else -> Sounds.Kind.MOVE
            }
        )
        if (outcome.isOver) {
            app.sounds.play(Sounds.Kind.END, 350)
            progressNews = null
            if (mode == GameMode.COMPUTER && outcome.winner == humanColor && !winCounted) {
                winCounted = true
                progressNews = app.settings.recordWin(level).text
            }
            showResult = true
        }
        if (mode == GameMode.TWO_PLAYERS && app.settings.state.value.autoFlip) {
            flipped = game.position.side == Piece.BLACK
        }
        refresh()
        save()
        maybeStartEngine()
    }

    private fun maybeStartEngine() {
        if (mode != GameMode.COMPUTER || ui.outcome.isOver || game.position.side == humanColor || thinking) return
        val myToken = token
        val snapshot = TriGame.replay(rules, game.moves.toList())
        val lvl = Levels.get(level)
        thinking = true
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val m = withContext(Dispatchers.Default) { engineLock.withLock { ai.chooseMove(snapshot, lvl) } }
            val wait = 500 - (System.currentTimeMillis() - started)
            if (wait > 0) delay(wait)
            if (myToken != token) return@launch
            thinking = false
            if (m != TriMove.NONE) apply(m)
        }
    }

    private fun cancelEngine() {
        ai.stop()
        token++
        thinking = false
    }

    // ------------------------------------------------------------------ actions

    fun undo() {
        if (game.ply == 0) return
        cancelEngine()
        if (mode == GameMode.COMPUTER) {
            game.undo()
            while (game.ply > 0 && game.position.side != humanColor) game.undo()
        } else {
            game.undo()
            if (app.settings.state.value.autoFlip) flipped = game.position.side == Piece.BLACK
        }
        clearSelection()
        showResult = false
        notice = null
        refresh()
        save()
        maybeStartEngine()
    }

    fun resign() {
        if (game.outcome().isOver) return
        cancelEngine()
        game.resign(if (mode == GameMode.COMPUTER) humanColor else game.position.side)
        app.sounds.play(Sounds.Kind.END)
        clearSelection()
        showResult = true
        refresh()
        save()
    }

    fun flip() {
        flipped = !flipped
        save()
    }

    private fun refresh() {
        val pos = game.position
        val outcome = game.outcome()
        legal = if (outcome.isOver) emptyList() else pos.legalMoves()
        val last = game.moves.lastOrNull()
        var lastFrom = -1
        var lastTo = -1
        var pinFrom = -1
        var pinTo = -1
        if (last != null) {
            if (TriMove.isBoardMove(last)) {
                // The board now stands on the target pin; find where it came from.
                pos.undoMove()
                pinFrom = pos.abPin[TriMove.from(last)]
                pos.makeUnchecked(last)
                pinTo = TriMove.to(last)
            } else {
                lastFrom = TriMove.from(last)
                lastTo = TriMove.to(last)
            }
        }
        ui = TriUi(
            position = pos.copy(),
            texts = game.moveTexts.toList(),
            lastFrom = lastFrom,
            lastTo = lastTo,
            lastPinFrom = pinFrom,
            lastPinTo = pinTo,
            checkCell = if (pos.inCheck()) pos.kingCell[pos.side] else -1,
            outcome = outcome,
            lost = game.lostPieces(),
            material = game.materialBalance(),
            movableBoards = legal.filter { TriMove.isBoardMove(it) }.map { TriMove.from(it) }.toSet()
        )
    }

    override fun onCleared() {
        ai.stop()
        super.onCleared()
    }
}
