package com.berna.openchess.tri

import com.berna.openchess.chess.Piece

enum class TriEnd { NONE, CHECKMATE, STALEMATE, REPETITION, FIFTY_MOVES, MATERIAL, RESIGNATION }

data class TriOutcome(val end: TriEnd, val winner: Int = -1) {
    val isOver: Boolean get() = end != TriEnd.NONE

    val description: String
        get() {
            val who = if (winner == Piece.WHITE) "White" else "Black"
            return when (end) {
                TriEnd.NONE -> ""
                TriEnd.CHECKMATE -> "$who wins by checkmate"
                TriEnd.RESIGNATION -> "$who wins by resignation"
                TriEnd.STALEMATE -> "Draw: stalemate"
                TriEnd.REPETITION -> "Draw: threefold repetition"
                TriEnd.FIFTY_MOVES -> "Draw: fifty-move rule"
                TriEnd.MATERIAL -> "Draw: insufficient material"
            }
        }

    companion object {
        val ONGOING = TriOutcome(TriEnd.NONE)
    }
}

/** A game of Tri-Level Chess: the position plus its history. */
class TriGame(val rules: TriRules) {
    val position: TriPosition = TriPosition.start(rules)
    private val played = ArrayList<Int>()
    private val texts = ArrayList<String>()
    /** Position hashes before each move and after the last one. */
    val hashes = ArrayList<Long>().apply { add(position.hash) }
    var resignedBy = -1
        private set

    val moves: List<Int> get() = played
    val moveTexts: List<String> get() = texts
    val ply: Int get() = played.size

    fun legalMoves(): List<Int> = if (outcome().isOver) emptyList() else position.legalMoves()

    fun play(m: Int): Boolean {
        if (m !in position.legalMoves()) return false
        var text = position.moveText(m)
        position.makeMove(m)
        played.add(m)
        hashes.add(position.hash)
        val replies = position.legalMoves()
        if (position.inCheck()) text += if (replies.isEmpty()) "#" else "+"
        texts.add(text)
        return true
    }

    fun undo(): Boolean {
        if (played.isEmpty()) return false
        position.undoMove()
        played.removeAt(played.lastIndex)
        texts.removeAt(texts.lastIndex)
        hashes.removeAt(hashes.lastIndex)
        resignedBy = -1
        return true
    }

    fun resign(color: Int) {
        resignedBy = color
    }

    fun repetitions(): Int {
        val h = position.hash
        var n = 0
        for (x in hashes) if (x == h) n++
        return n
    }

    fun outcome(): TriOutcome {
        if (resignedBy >= 0) return TriOutcome(TriEnd.RESIGNATION, 1 - resignedBy)
        val moves = position.legalMoves()
        if (moves.isEmpty()) {
            return if (position.inCheck()) TriOutcome(TriEnd.CHECKMATE, 1 - position.side)
            else TriOutcome(TriEnd.STALEMATE)
        }
        if (position.insufficientMaterial()) return TriOutcome(TriEnd.MATERIAL)
        if (position.halfmove >= 100) return TriOutcome(TriEnd.FIFTY_MOVES)
        if (repetitions() >= 3) return TriOutcome(TriEnd.REPETITION)
        return TriOutcome.ONGOING
    }

    /** Pieces captured from each colour, in order (index = colour of the lost piece). */
    fun lostPieces(): List<List<Int>> {
        val counts = Array(2) { IntArray(8) }
        val start = intArrayOf(0, 8, 2, 2, 2, 1, 1, 0)
        for (c in 0 until Tri.CELLS) {
            val p = position.board[c]
            if (p != 0) counts[TriPiece.color(p)][TriPiece.type(p)]++
        }
        return (0..1).map { color ->
            val out = ArrayList<Int>()
            // Promoted pieces show up as extra pieces; count missing pawns after them.
            var extra = 0
            for (t in intArrayOf(Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT)) {
                val diff = start[t] - counts[color][t]
                if (diff > 0) repeat(diff) { out.add(t) } else extra += -diff
            }
            val pawnsLost = start[Piece.PAWN] - counts[color][Piece.PAWN] - extra
            repeat(pawnsLost.coerceAtLeast(0)) { out.add(Piece.PAWN) }
            out
        }
    }

    fun materialBalance(): Int {
        val v = intArrayOf(0, 1, 3, 3, 5, 9, 0, 0)
        var s = 0
        for (c in 0 until Tri.CELLS) {
            val p = position.board[c]
            if (p != 0) s += if (TriPiece.color(p) == Piece.WHITE) v[TriPiece.type(p)] else -v[TriPiece.type(p)]
        }
        return s
    }

    companion object {
        /** Replays saved moves; stops at the first one that is not legal. */
        fun replay(rules: TriRules, moves: List<Int>, resignedBy: Int = -1): TriGame {
            val g = TriGame(rules)
            for (m in moves) if (!g.play(m)) break
            if (resignedBy >= 0) g.resign(resignedBy)
            return g
        }
    }
}
