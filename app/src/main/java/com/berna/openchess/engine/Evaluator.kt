package com.berna.openchess.engine

import com.berna.openchess.chess.Piece
import com.berna.openchess.chess.Position
import com.berna.openchess.chess.Square
import kotlin.math.abs
import kotlin.math.max

/**
 * Hand-written evaluation: material, piece-square tables (Tomasz Michniewski's
 * "Simplified Evaluation Function"), a tapered king table, pawn structure, rooks on open
 * files, the bishop pair and a mop-up term that helps the engine finish won endgames.
 * Scores are in centipawns from the side to move's point of view.
 */
object Evaluator {
    /** Index = piece type; the last entry is the super queen (queen + knight). */
    val VALUE = intArrayOf(0, 100, 320, 330, 500, 900, 0, 1250)
    private val PHASE = intArrayOf(0, 0, 1, 1, 2, 4, 0, 4)

    // Tables are written from White's side with a8 first (as printed), index = (7 - rank) * 8 + file.
    private val PAWN_T = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
        5, 5, 10, 25, 25, 10, 5, 5,
        0, 0, 0, 20, 20, 0, 0, 0,
        5, -5, -10, 0, 0, -10, -5, 5,
        5, 10, 10, -20, -20, 10, 10, 5,
        0, 0, 0, 0, 0, 0, 0, 0
    )
    private val KNIGHT_T = intArrayOf(
        -50, -40, -30, -30, -30, -30, -40, -50,
        -40, -20, 0, 0, 0, 0, -20, -40,
        -30, 0, 10, 15, 15, 10, 0, -30,
        -30, 5, 15, 20, 20, 15, 5, -30,
        -30, 0, 15, 20, 20, 15, 0, -30,
        -30, 5, 10, 15, 15, 10, 5, -30,
        -40, -20, 0, 5, 5, 0, -20, -40,
        -50, -40, -30, -30, -30, -30, -40, -50
    )
    private val BISHOP_T = intArrayOf(
        -20, -10, -10, -10, -10, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 5, 10, 10, 5, 0, -10,
        -10, 5, 5, 10, 10, 5, 5, -10,
        -10, 0, 10, 10, 10, 10, 0, -10,
        -10, 10, 10, 10, 10, 10, 10, -10,
        -10, 5, 0, 0, 0, 0, 5, -10,
        -20, -10, -10, -10, -10, -10, -10, -20
    )
    private val ROOK_T = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0,
        5, 10, 10, 10, 10, 10, 10, 5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        -5, 0, 0, 0, 0, 0, 0, -5,
        0, 0, 0, 5, 5, 0, 0, 0
    )
    private val QUEEN_T = intArrayOf(
        -20, -10, -10, -5, -5, -10, -10, -20,
        -10, 0, 0, 0, 0, 0, 0, -10,
        -10, 0, 5, 5, 5, 5, 0, -10,
        -5, 0, 5, 5, 5, 5, 0, -5,
        0, 0, 5, 5, 5, 5, 0, -5,
        -10, 5, 5, 5, 5, 5, 0, -10,
        -10, 0, 5, 0, 0, 0, 0, -10,
        -20, -10, -10, -5, -5, -10, -10, -20
    )
    private val KING_MG = intArrayOf(
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -30, -40, -40, -50, -50, -40, -40, -30,
        -20, -30, -30, -40, -40, -30, -30, -20,
        -10, -20, -20, -20, -20, -20, -20, -10,
        20, 20, 0, 0, 0, 0, 20, 20,
        20, 30, 10, 0, 0, 10, 30, 20
    )
    private val KING_EG = intArrayOf(
        -50, -40, -30, -20, -20, -30, -40, -50,
        -30, -20, -10, 0, 0, -10, -20, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 30, 40, 40, 30, -10, -30,
        -30, -10, 20, 30, 30, 20, -10, -30,
        -30, -30, 0, 0, 0, 0, -30, -30,
        -50, -30, -30, -30, -30, -30, -30, -50
    )
    // The super queen likes the centre like a knight does, but less strongly.
    private val AMAZON_T = IntArray(64) { (QUEEN_T[it] + KNIGHT_T[it]) / 2 }
    private val PST = arrayOf(IntArray(64), PAWN_T, KNIGHT_T, BISHOP_T, ROOK_T, QUEEN_T, KING_MG, AMAZON_T)

    private val PASSED_MG = intArrayOf(0, 5, 10, 15, 25, 40, 60, 0)
    private val PASSED_EG = intArrayOf(0, 10, 20, 35, 60, 100, 150, 0)

    fun evaluate(pos: Position): Int {
        val b = pos.board
        var mg = 0
        var eg = 0
        var phase = 0
        val material = IntArray(2)
        val bishops = IntArray(2)
        val pawns = IntArray(2)
        val pawnFiles = Array(2) { IntArray(8) }

        for (sq in 0 until 64) {
            val p = b[sq]
            if (p == Piece.EMPTY) continue
            val t = Piece.type(p)
            val c = Piece.color(p)
            val idx = if (c == Piece.WHITE) (7 - Square.rank(sq)) * 8 + Square.file(sq) else sq
            val sign = if (c == Piece.WHITE) 1 else -1
            if (t == Piece.KING) {
                mg += sign * KING_MG[idx]
                eg += sign * KING_EG[idx]
            } else {
                val v = VALUE[t] + PST[t][idx]
                mg += sign * v
                eg += sign * v
                phase += PHASE[t]
                if (t != Piece.PAWN) material[c] += VALUE[t] else pawns[c]++
                if (t == Piece.BISHOP) bishops[c]++
                if (t == Piece.PAWN) pawnFiles[c][Square.file(sq)]++
            }
        }

        // Pawn structure and rooks.
        for (sq in 0 until 64) {
            val p = b[sq]
            if (p == Piece.EMPTY) continue
            val t = Piece.type(p)
            val c = Piece.color(p)
            val sign = if (c == Piece.WHITE) 1 else -1
            val f = Square.file(sq)
            if (t == Piece.PAWN) {
                val own = pawnFiles[c]
                val left = if (f > 0) own[f - 1] else 0
                val right = if (f < 7) own[f + 1] else 0
                if (left == 0 && right == 0) { mg -= sign * 10; eg -= sign * 15 }
                if (isPassed(b, sq, c)) {
                    val rel = if (c == Piece.WHITE) Square.rank(sq) else 7 - Square.rank(sq)
                    mg += sign * PASSED_MG[rel]
                    eg += sign * PASSED_EG[rel]
                }
            } else if (t == Piece.ROOK) {
                val them = c xor 1
                if (pawnFiles[c][f] == 0) {
                    val bonus = if (pawnFiles[them][f] == 0) 15 else 7
                    mg += sign * bonus
                    eg += sign * bonus / 2
                }
            }
        }
        for (c in 0..1) {
            val sign = if (c == Piece.WHITE) 1 else -1
            for (f in 0 until 8) if (pawnFiles[c][f] > 1) {
                mg -= sign * 12 * (pawnFiles[c][f] - 1)
                eg -= sign * 20 * (pawnFiles[c][f] - 1)
            }
            if (bishops[c] >= 2) { mg += sign * 30; eg += sign * 45 }
        }

        val ph = phase.coerceAtMost(24)
        var score = (mg * ph + eg * (24 - ph)) / 24

        // Bare minor piece (or less) cannot win.
        for (c in 0..1) {
            val sign = if (c == Piece.WHITE) 1 else -1
            if (pawns[c] == 0 && material[c] < 400 && score * sign > 0) score /= 16
        }

        // Mop-up: drive the lone king to the edge and bring our king closer.
        val lead = material[0] + pawns[0] * 100 - material[1] - pawns[1] * 100
        if (abs(lead) >= 300) {
            val win = if (lead > 0) Piece.WHITE else Piece.BLACK
            val lose = win xor 1
            if (pawns[lose] == 0 && material[lose] <= 330) {
                val lk = pos.kingSq[lose]
                val wk = pos.kingSq[win]
                val centre = max(3 - Square.file(lk), Square.file(lk) - 4) + max(3 - Square.rank(lk), Square.rank(lk) - 4)
                val dist = abs(Square.file(lk) - Square.file(wk)) + abs(Square.rank(lk) - Square.rank(wk))
                val bonus = 10 * centre + 4 * (14 - dist)
                score += if (win == Piece.WHITE) bonus else -bonus
            }
        }

        score += if (pos.side == Piece.WHITE) 10 else -10 // tempo
        return if (pos.side == Piece.WHITE) score else -score
    }

    private fun isPassed(b: IntArray, sq: Int, c: Int): Boolean {
        val enemyPawn = Piece.make(c xor 1, Piece.PAWN)
        val f = Square.file(sq)
        val r = Square.rank(sq)
        for (df in -1..1) {
            val ff = f + df
            if (ff !in 0..7) continue
            if (c == Piece.WHITE) {
                for (rr in r + 1..7) if (b[Square.of(ff, rr)] == enemyPawn) return false
            } else {
                for (rr in 0 until r) if (b[Square.of(ff, rr)] == enemyPawn) return false
            }
        }
        return true
    }
}
