package com.berna.openchess.chess

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Termination {
    NONE, CHECKMATE, STALEMATE, FIFTY_MOVES, THREEFOLD, INSUFFICIENT, RESIGNATION;

    val isDraw: Boolean get() = this == STALEMATE || this == FIFTY_MOVES || this == THREEFOLD || this == INSUFFICIENT
}

/** How a game stands. [winner] is Piece.WHITE / Piece.BLACK, or -1 for none (draw or ongoing). */
data class Outcome(val termination: Termination, val winner: Int = -1) {
    val isOver: Boolean get() = termination != Termination.NONE

    val pgnResult: String
        get() = when {
            !isOver -> "*"
            winner == Piece.WHITE -> "1-0"
            winner == Piece.BLACK -> "0-1"
            else -> "1/2-1/2"
        }

    val description: String
        get() = when (termination) {
            Termination.NONE -> ""
            Termination.CHECKMATE -> (if (winner == Piece.WHITE) "White" else "Black") + " wins by checkmate"
            Termination.RESIGNATION -> (if (winner == Piece.WHITE) "White" else "Black") + " wins by resignation"
            Termination.STALEMATE -> "Draw by stalemate"
            Termination.FIFTY_MOVES -> "Draw by the fifty-move rule"
            Termination.THREEFOLD -> "Draw by threefold repetition"
            Termination.INSUFFICIENT -> "Draw: insufficient material"
        }

    companion object {
        val ONGOING = Outcome(Termination.NONE)
    }
}

/** A game: start position, moves played, and the rules that end it. */
class Game(val startFen: String = Position.START_FEN) {
    val position: Position = Position.fromFen(startFen)
    private val _moves = ArrayList<Int>()
    private val _sans = ArrayList<String>()
    private val _hashes = ArrayList<Long>().apply { add(position.hash) }
    var resignedBy: Int = -1
        private set

    val moves: List<Int> get() = _moves
    val sans: List<String> get() = _sans

    /** Position hash after each ply; index 0 is the start position. */
    val hashes: List<Long> get() = _hashes

    val sideToMove: Int get() = position.side
    val ply: Int get() = _moves.size
    val isStandardStart: Boolean get() = startFen.split(" ").take(4) == Position.START_FEN.split(" ").take(4)

    fun legalMoves(): IntArray = if (outcome().isOver) IntArray(0) else position.legalMoves()

    /** Plays a legal move and returns its SAN. */
    fun play(m: Int): String {
        val san = Notation.san(position, m)
        position.makeMove(m)
        _moves.add(m)
        _sans.add(san)
        _hashes.add(position.hash)
        return san
    }

    fun playSan(san: String): Boolean {
        val m = Notation.parse(position, san)
        if (m == Move.NONE) return false
        play(m)
        return true
    }

    fun undo(): Boolean {
        if (_moves.isEmpty()) return false
        position.unmakeMove()
        _moves.removeAt(_moves.size - 1)
        _sans.removeAt(_sans.size - 1)
        _hashes.removeAt(_hashes.size - 1)
        resignedBy = -1
        return true
    }

    fun resign(color: Int) {
        resignedBy = color
    }

    fun lastMove(): Int = if (_moves.isEmpty()) Move.NONE else _moves.last()

    fun repetitionCount(): Int {
        val h = position.hash
        var count = 0
        val last = _hashes.size - 1
        val stop = maxOf(0, last - position.halfmove)
        var i = last
        while (i >= stop) {
            if (_hashes[i] == h) count++
            i -= 2
        }
        return count
    }

    fun outcome(): Outcome {
        if (resignedBy >= 0) return Outcome(Termination.RESIGNATION, resignedBy xor 1)
        val legal = position.legalMoves()
        if (legal.isEmpty()) {
            return if (position.inCheck()) Outcome(Termination.CHECKMATE, position.side xor 1)
            else Outcome(Termination.STALEMATE)
        }
        if (isInsufficientMaterial(position)) return Outcome(Termination.INSUFFICIENT)
        if (position.halfmove >= 100) return Outcome(Termination.FIFTY_MOVES)
        if (repetitionCount() >= 3) return Outcome(Termination.THREEFOLD)
        return Outcome.ONGOING
    }

    fun copy(): Game {
        val g = Game(startFen)
        for (m in _moves) g.play(m)
        g.resignedBy = resignedBy
        return g
    }

    /** Material captured so far, by colour of the captured pieces (piece types). */
    fun capturedPieces(color: Int): List<Int> {
        val start = Position.fromFen(startFen)
        val counts = IntArray(8)
        for (p in start.board) if (p != Piece.EMPTY && Piece.color(p) == color) counts[Piece.type(p)]++
        for (p in position.board) if (p != Piece.EMPTY && Piece.color(p) == color) counts[Piece.type(p)]--
        // Promotions make "negative captures" of the promoted type; turn them into missing pawns.
        val out = ArrayList<Int>()
        for (t in listOf(Piece.AMAZON, Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT, Piece.PAWN)) {
            repeat(counts[t].coerceAtLeast(0)) { out.add(t) }
        }
        return out
    }

    fun toPgn(white: String, black: String, event: String = "Casual game"): String {
        val o = outcome()
        val date = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append("[Event \"$event\"]\n")
        sb.append("[Site \"OpenChess\"]\n")
        sb.append("[Date \"$date\"]\n")
        sb.append("[White \"$white\"]\n")
        sb.append("[Black \"$black\"]\n")
        sb.append("[Result \"${o.pgnResult}\"]\n")
        variantOf(startFen)?.let { sb.append("[Variant \"${it}\"]\n") }
        if (!isStandardStart) {
            sb.append("[SetUp \"1\"]\n")
            sb.append("[FEN \"$startFen\"]\n")
        }
        sb.append('\n')
        sb.append(moveText()).append(' ').append(o.pgnResult).append('\n')
        return sb.toString()
    }

    /** "1. e4 e5 2. Nf3 ..." with line breaks near 80 columns. */
    fun moveText(): String {
        val start = Position.fromFen(startFen)
        var moveNo = start.fullmove
        var white = start.side == Piece.WHITE
        val tokens = ArrayList<String>()
        for ((i, san) in _sans.withIndex()) {
            if (white) tokens.add("$moveNo. $san")
            else if (i == 0) tokens.add("$moveNo... $san")
            else tokens.add(san)
            if (!white) moveNo++
            white = !white
        }
        val sb = StringBuilder()
        var col = 0
        for (t in tokens) {
            if (col > 0 && col + t.length + 1 > 80) { sb.append('\n'); col = 0 }
            if (col > 0) { sb.append(' '); col++ }
            sb.append(t); col += t.length
        }
        return sb.toString()
    }

    companion object {
        /** Start position of the super queen game: each queen is replaced by a super queen. */
        const val SUPER_QUEEN_FEN = "rnbakbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBAKBNR w KQkq - 0 1"

        fun variantOf(fen: String): String? =
            if (fen.split(" ").first() == SUPER_QUEEN_FEN.split(" ").first()) "Super queen" else null

        fun isInsufficientMaterial(pos: Position): Boolean {
            var minors = 0
            var bishopsLight = 0
            var bishopsDark = 0
            var knights = 0
            for (sq in 0 until 64) {
                val p = pos.board[sq]
                when (Piece.type(p)) {
                    Piece.EMPTY, Piece.KING -> {}
                    Piece.PAWN, Piece.ROOK, Piece.QUEEN, Piece.AMAZON -> return false
                    Piece.KNIGHT -> { minors++; knights++ }
                    Piece.BISHOP -> { minors++; if (Square.isLight(sq)) bishopsLight++ else bishopsDark++ }
                }
            }
            if (minors <= 1) return true
            // Only bishops, all on squares of one colour.
            return knights == 0 && (bishopsLight == 0 || bishopsDark == 0)
        }

        /** Reads the move text of a PGN (headers, comments and variations are skipped). */
        fun fromPgn(pgn: String): Game? {
            val fen = Regex("\\[FEN \"([^\"]+)\"]").find(pgn)?.groupValues?.get(1)
            val game = try { Game(fen ?: Position.START_FEN) } catch (e: IllegalArgumentException) { return null }
            var body = pgn.lines().filterNot { it.trimStart().startsWith("[") }.joinToString(" ")
            body = body.replace(Regex("\\{[^}]*\\}"), " ").replace(Regex(";[^\\n]*"), " ")
            while (body.contains('(')) {
                val stripped = body.replace(Regex("\\([^()]*\\)"), " ")
                if (stripped == body) break
                body = stripped
            }
            for (raw in body.split(Regex("\\s+"))) {
                var tok = raw.trim()
                if (tok.isEmpty() || tok.startsWith("$")) continue
                if (tok == "1-0" || tok == "0-1" || tok == "1/2-1/2" || tok == "*") break
                tok = tok.replace(Regex("^\\d+\\.+"), "")
                if (tok.isEmpty()) continue
                if (!game.playSan(tok)) return if (game.ply > 0) game else null
            }
            return game
        }
    }
}
