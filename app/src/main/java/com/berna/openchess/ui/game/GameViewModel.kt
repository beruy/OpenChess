package com.berna.openchess.ui.game

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.berna.openchess.OpenChessApp
import com.berna.openchess.audio.Sounds
import com.berna.openchess.chess.Game
import com.berna.openchess.chess.Move
import com.berna.openchess.chess.Notation
import com.berna.openchess.chess.Outcome
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.GameMode
import com.berna.openchess.data.SavedGame
import com.berna.openchess.data.Say
import com.berna.openchess.engine.ComputerPlayer
import com.berna.openchess.engine.Evaluator
import com.berna.openchess.engine.Levels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Everything the game screen draws, rebuilt after each change. */
data class GameUi(
    val board: IntArray = IntArray(64),
    val sans: List<String> = emptyList(),
    val lastMove: Int = Move.NONE,
    val checkSquare: Int = -1,
    val outcome: Outcome = Outcome.ONGOING,
    val sideToMove: Int = Piece.WHITE,
    /** Pieces each colour has lost (index = colour). */
    val lost: List<List<Int>> = listOf(emptyList(), emptyList()),
    /** Material balance in pawns, from White's side. */
    val material: Int = 0,
    val opening: String? = null,
    val startMoveNumber: Int = 1,
    val startsWithBlack: Boolean = false,
    val startFen: String = com.berna.openchess.chess.Position.START_FEN
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OpenChessApp
    private val ai = ComputerPlayer(app.book)
    private val helper = ComputerPlayer(null)
    private val engineLock = Mutex()
    private val hintLock = Mutex()

    private var game = Game()
    private var token = 0

    var mode by mutableStateOf(GameMode.COMPUTER)
        private set
    var humanColor by mutableIntStateOf(Piece.WHITE)
        private set
    var level by mutableIntStateOf(3)
        private set
    var flipped by mutableStateOf(false)
        private set
    var ui by mutableStateOf(GameUi())
        private set
    var selected by mutableIntStateOf(-1)
        private set
    var targets by mutableStateOf(emptySet<Int>())
        private set
    var thinking by mutableStateOf(false)
        private set
    var hint by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var pendingPromotion by mutableStateOf<List<Int>?>(null)
        private set
    var animationKey by mutableIntStateOf(0)
        private set
    /** Set when a game has just ended, so the screen can show a result dialog once. */
    var showResult by mutableStateOf(false)
    /** What the last win did for the level ladder, shown in the result dialog. */
    var progressNews by mutableStateOf<String?>(null)
        private set
    /** A game counts once, even if moves are taken back and the win is played again. */
    private var winCounted = false

    init {
        val saved = app.savedGames.load()
        if (saved != null && restore(saved)) {
            refresh()
            maybeStartEngine()
        } else {
            refresh()
        }
    }

    val hasGame: Boolean get() = game.ply > 0 && !game.outcome().isOver

    val levelName: String get() = Levels.get(level).name

    fun playerName(color: Int): String = when {
        mode == GameMode.TWO_PLAYERS -> if (color == Piece.WHITE) "White" else "Black"
        color == humanColor -> "You"
        else -> "Computer · level $level"
    }

    // ------------------------------------------------------------------ new game / restore

    /** "Super queen" for that variant, null for standard chess. */
    val variantName: String? get() = Game.variantOf(ui.startFen)

    fun newGame(newMode: GameMode, color: Int, newLevel: Int, superQueen: Boolean = false) {
        cancelEngine()
        mode = newMode
        humanColor = when (color) {
            0 -> Piece.WHITE
            1 -> Piece.BLACK
            else -> if (Random.nextBoolean()) Piece.WHITE else Piece.BLACK
        }
        level = newLevel.coerceIn(1, 10)
        flipped = newMode == GameMode.COMPUTER && humanColor == Piece.BLACK
        game = Game(if (superQueen) Game.SUPER_QUEEN_FEN else com.berna.openchess.chess.Position.START_FEN)
        winCounted = false
        progressNews = null
        clearSelection()
        hint = null
        showResult = false
        animationKey++
        refresh()
        save()
        maybeStartEngine()
    }

    private fun restore(s: SavedGame): Boolean {
        return try {
            val g = Game(s.startFen)
            for (u in s.moves) {
                val m = Notation.parse(g.position, u)
                if (m == Move.NONE) break
                g.play(m)
            }
            if (s.resignedBy >= 0) g.resign(s.resignedBy)
            game = g
            mode = s.mode
            humanColor = s.humanColor
            level = s.level
            flipped = s.flipped
            true
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    private fun save() {
        app.savedGames.save(
            SavedGame(mode, humanColor, level, game.startFen, game.moves.map { Move.uci(it) }, flipped, game.resignedBy)
        )
    }

    // ------------------------------------------------------------------ input

    private fun isHumanTurn(): Boolean =
        !thinking && !game.outcome().isOver && (mode == GameMode.TWO_PLAYERS || game.sideToMove == humanColor)

    fun canPick(sq: Int): Boolean {
        if (!isHumanTurn()) return false
        val p = game.position.board[sq]
        return p != Piece.EMPTY && Piece.color(p) == game.sideToMove
    }

    fun onTap(sq: Int) {
        if (!isHumanTurn()) return
        if (selected >= 0 && sq in targets) {
            tryMove(selected, sq)
        } else if (canPick(sq) && sq != selected) {
            select(sq)
        } else {
            clearSelection()
        }
    }

    fun onDragStart(sq: Int) {
        if (canPick(sq)) select(sq)
    }

    fun onDrop(from: Int, to: Int) {
        if (!isHumanTurn()) return
        if (from != selected) select(from)
        if (to in targets) tryMove(from, to, dragged = true)
    }

    private fun select(sq: Int) {
        selected = sq
        targets = game.legalMoves().filter { Move.from(it) == sq }.map { Move.to(it) }.toSet()
    }

    private fun clearSelection() {
        selected = -1
        targets = emptySet()
    }

    /** True when the pending promotion came from dragging (no slide animation, sound at once). */
    private var promotionDragged = false

    private fun tryMove(from: Int, to: Int, dragged: Boolean = false) {
        val candidates = game.legalMoves().filter { Move.from(it) == from && Move.to(it) == to }
        when {
            candidates.isEmpty() -> clearSelection()
            candidates.size > 1 -> { pendingPromotion = candidates; promotionDragged = dragged }
            else -> apply(candidates[0], dragged = dragged)
        }
    }

    fun choosePromotion(type: Int) {
        val m = pendingPromotion?.firstOrNull { Move.promo(it) == type }
        pendingPromotion = null
        if (m != null) apply(m, dragged = promotionDragged) else clearSelection()
    }

    fun cancelPromotion() {
        pendingPromotion = null
        clearSelection()
    }

    private fun apply(m: Int, byComputer: Boolean = false, dragged: Boolean = false) {
        val capture = Move.isCapture(m)
        val san = game.play(m)
        token++
        clearSelection()
        hint = null
        animationKey++
        val outcome = game.outcome()
        // A dragged piece is already in place; a tapped or computer move slides first.
        val landing = if (app.settings.state.value.animateMoves && !dragged) 160L else 0L
        app.sounds.play(
            when {
                game.position.inCheck() -> Sounds.Kind.CHECK
                capture -> Sounds.Kind.CAPTURE
                else -> Sounds.Kind.MOVE
            },
            landing
        )
        if (outcome.isOver) app.sounds.play(Sounds.Kind.END, landing + 350)
        if (mode == GameMode.TWO_PLAYERS && app.settings.state.value.autoFlip) {
            flipped = game.sideToMove == Piece.BLACK
        }
        if (outcome.isOver) {
            progressNews = null
            if (mode == GameMode.COMPUTER && outcome.winner == humanColor && !winCounted) {
                winCounted = true
                progressNews = app.settings.recordWin(level).text
            }
            showResult = true
        }
        if (app.settings.state.value.speakMoves) {
            val items = ArrayList<Say>()
            if (byComputer || mode == GameMode.TWO_PLAYERS) items.add(Say.MoveSan(san))
            if (outcome.isOver) items.add(Say.Text(outcome.description))
            if (items.isNotEmpty()) app.narrator.speak(items)
        }
        refresh()
        save()
        maybeStartEngine()
    }

    private fun maybeStartEngine() {
        if (mode != GameMode.COMPUTER || game.outcome().isOver || game.sideToMove == humanColor || thinking) return
        val myToken = token
        val snapshot = game.copy()
        val lvl = Levels.get(level)
        thinking = true
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val m = withContext(Dispatchers.Default) { engineLock.withLock { ai.chooseMove(snapshot, lvl) } }
            val wait = 450 - (System.currentTimeMillis() - started)
            if (wait > 0) delay(wait)
            if (myToken != token) return@launch
            thinking = false
            if (m != Move.NONE) apply(m, byComputer = true)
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
            // Take back the computer's reply and the player's move.
            game.undo()
            while (game.ply > 0 && game.sideToMove != humanColor) game.undo()
        } else {
            game.undo()
            if (app.settings.state.value.autoFlip) flipped = game.sideToMove == Piece.BLACK
        }
        clearSelection()
        hint = null
        showResult = false
        refresh()
        save()
        maybeStartEngine()
    }

    fun resign() {
        if (game.outcome().isOver) return
        cancelEngine()
        val who = if (mode == GameMode.COMPUTER) humanColor else game.sideToMove
        game.resign(who)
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

    fun requestHint() {
        if (!isHumanTurn()) return
        val snapshot = game.copy()
        val myToken = token
        viewModelScope.launch {
            val m = withContext(Dispatchers.Default) { hintLock.withLock { helper.hint(snapshot, 1200) } }
            if (myToken == token && m != Move.NONE) hint = Move.from(m) to Move.to(m)
        }
    }

    fun pgn(): String = game.toPgn(
        white = if (mode == GameMode.COMPUTER && humanColor == Piece.BLACK) "OpenChess level $level" else if (mode == GameMode.COMPUTER) "Player" else "White",
        black = if (mode == GameMode.COMPUTER && humanColor == Piece.WHITE) "OpenChess level $level" else if (mode == GameMode.COMPUTER) "Player" else "Black"
    )

    private fun refresh() {
        val pos = game.position
        val lostWhite = game.capturedPieces(Piece.WHITE)
        val lostBlack = game.capturedPieces(Piece.BLACK)
        var material = 0
        for (p in pos.board) if (p != Piece.EMPTY && Piece.type(p) != Piece.KING) {
            val v = Evaluator.VALUE[Piece.type(p)] / 100
            material += if (Piece.color(p) == Piece.WHITE) v else -v
        }
        val start = com.berna.openchess.chess.Position.fromFen(game.startFen)
        ui = GameUi(
            board = pos.board.copyOf(),
            sans = game.sans.toList(),
            lastMove = game.lastMove(),
            checkSquare = if (pos.inCheck()) pos.kingSq[pos.side] else -1,
            outcome = game.outcome(),
            sideToMove = pos.side,
            lost = listOf(lostWhite, lostBlack),
            material = material,
            opening = if (game.isStandardStart) app.openings.identify(game.sans) else null,
            startMoveNumber = start.fullmove,
            startsWithBlack = start.side == Piece.BLACK,
            startFen = game.startFen
        )
    }

    override fun onCleared() {
        ai.stop()
        helper.stop()
        super.onCleared()
    }
}
