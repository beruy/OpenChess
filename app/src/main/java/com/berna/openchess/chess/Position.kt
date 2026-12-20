package com.berna.openchess.chess

import com.berna.openchess.chess.Piece.AMAZON
import com.berna.openchess.chess.Piece.BISHOP
import com.berna.openchess.chess.Piece.BLACK
import com.berna.openchess.chess.Piece.EMPTY
import com.berna.openchess.chess.Piece.KING
import com.berna.openchess.chess.Piece.KNIGHT
import com.berna.openchess.chess.Piece.PAWN
import com.berna.openchess.chess.Piece.QUEEN
import com.berna.openchess.chess.Piece.ROOK
import com.berna.openchess.chess.Piece.WHITE

/**
 * Mutable board position with make/unmake. Castling bits: 1 = white O-O, 2 = white O-O-O,
 * 4 = black O-O, 8 = black O-O-O. The en passant square is only stored when an enemy pawn
 * can actually capture there, so positions repeat correctly.
 */
class Position {
    val board = IntArray(64)
    var side = WHITE
    var castling = 0
    var ep = -1
    var halfmove = 0
    var fullmove = 1
    val kingSq = IntArray(2)
    var hash = 0L

    private val uMove = IntArray(MAX_STACK)
    private val uCaptured = IntArray(MAX_STACK)
    private val uCastling = IntArray(MAX_STACK)
    private val uEp = IntArray(MAX_STACK)
    private val uHalf = IntArray(MAX_STACK)
    private val uHash = LongArray(MAX_STACK)
    private var sp = 0

    fun copy(): Position {
        val p = Position()
        board.copyInto(p.board)
        p.side = side; p.castling = castling; p.ep = ep
        p.halfmove = halfmove; p.fullmove = fullmove
        p.kingSq[0] = kingSq[0]; p.kingSq[1] = kingSq[1]
        p.hash = hash
        return p
    }

    fun computeHash(): Long {
        var h = 0L
        for (sq in 0 until 64) if (board[sq] != EMPTY) h = h xor Zobrist.piece[board[sq]][sq]
        h = h xor Zobrist.castle[castling]
        if (ep >= 0) h = h xor Zobrist.epFile[Square.file(ep)]
        if (side == BLACK) h = h xor Zobrist.side
        return h
    }

    // ---------------------------------------------------------------- attacks

    fun isAttacked(sq: Int, by: Int): Boolean {
        val f = Square.file(sq)
        if (by == WHITE) {
            val wp = Piece.make(WHITE, PAWN)
            if (f > 0 && sq - 9 >= 0 && board[sq - 9] == wp) return true
            if (f < 7 && sq - 7 >= 0 && board[sq - 7] == wp) return true
        } else {
            val bp = Piece.make(BLACK, PAWN)
            if (f > 0 && sq + 7 < 64 && board[sq + 7] == bp) return true
            if (f < 7 && sq + 9 < 64 && board[sq + 9] == bp) return true
        }
        val kn = Piece.make(by, KNIGHT)
        val am = Piece.make(by, AMAZON)
        for (t in Tables.knight[sq]) if (board[t] == kn || board[t] == am) return true
        val kg = Piece.make(by, KING)
        for (t in Tables.king[sq]) if (board[t] == kg) return true
        val rk = Piece.make(by, ROOK)
        val bs = Piece.make(by, BISHOP)
        val qn = Piece.make(by, QUEEN)
        val rays = Tables.rays[sq]
        for (d in 0 until 4) {
            for (t in rays[d]) {
                val p = board[t]
                if (p != EMPTY) {
                    if (p == rk || p == qn || p == am) return true
                    break
                }
            }
        }
        for (d in 4 until 8) {
            for (t in rays[d]) {
                val p = board[t]
                if (p != EMPTY) {
                    if (p == bs || p == qn || p == am) return true
                    break
                }
            }
        }
        return false
    }

    fun inCheck(): Boolean = isAttacked(kingSq[side], side xor 1)

    fun hasNonPawnMaterial(color: Int): Boolean {
        for (sq in 0 until 64) {
            val p = board[sq]
            if (p != EMPTY && Piece.color(p) == color) {
                val t = Piece.type(p)
                if (t != PAWN && t != KING) return true
            }
        }
        return false
    }

    // ---------------------------------------------------------------- move generation

    /** Pseudo-legal moves. With [capturesOnly], also queen promotions by a push. */
    fun generate(list: MoveList, capturesOnly: Boolean = false) {
        list.clear()
        val us = side
        val them = us xor 1
        for (from in 0 until 64) {
            val p = board[from]
            if (p == EMPTY || Piece.color(p) != us) continue
            when (Piece.type(p)) {
                PAWN -> genPawn(list, from, us, capturesOnly)
                KNIGHT -> genJumps(list, from, Tables.knight[from], them, capturesOnly)
                KING -> {
                    genJumps(list, from, Tables.king[from], them, capturesOnly)
                    if (!capturesOnly) genCastling(list, us)
                }
                BISHOP -> genSlides(list, from, 4, 8, them, capturesOnly)
                ROOK -> genSlides(list, from, 0, 4, them, capturesOnly)
                QUEEN -> genSlides(list, from, 0, 8, them, capturesOnly)
                AMAZON -> {
                    genSlides(list, from, 0, 8, them, capturesOnly)
                    genJumps(list, from, Tables.knight[from], them, capturesOnly)
                }
            }
        }
    }

    private fun genJumps(list: MoveList, from: Int, targets: IntArray, them: Int, capturesOnly: Boolean) {
        for (to in targets) {
            val t = board[to]
            if (t == EMPTY) {
                if (!capturesOnly) list.add(Move.of(from, to))
            } else if (Piece.color(t) == them) {
                list.add(Move.of(from, to, 0, Move.CAPTURE))
            }
        }
    }

    private fun genSlides(list: MoveList, from: Int, d0: Int, d1: Int, them: Int, capturesOnly: Boolean) {
        val rays = Tables.rays[from]
        for (d in d0 until d1) {
            for (to in rays[d]) {
                val t = board[to]
                if (t == EMPTY) {
                    if (!capturesOnly) list.add(Move.of(from, to))
                } else {
                    if (Piece.color(t) == them) list.add(Move.of(from, to, 0, Move.CAPTURE))
                    break
                }
            }
        }
    }

    private fun addPawnMove(list: MoveList, from: Int, to: Int, flags: Int, capturesOnly: Boolean) {
        val r = Square.rank(to)
        if (r == 7 || r == 0) {
            list.add(Move.of(from, to, QUEEN, flags))
            if (!capturesOnly || flags != 0) {
                list.add(Move.of(from, to, ROOK, flags))
                list.add(Move.of(from, to, BISHOP, flags))
                list.add(Move.of(from, to, KNIGHT, flags))
            }
        } else if (!capturesOnly || flags != 0) {
            list.add(Move.of(from, to, 0, flags))
        }
    }

    private fun genPawn(list: MoveList, from: Int, us: Int, capturesOnly: Boolean) {
        val f = Square.file(from)
        val r = Square.rank(from)
        val them = us xor 1
        if (us == WHITE) {
            val one = from + 8
            if (one < 64 && board[one] == EMPTY) {
                addPawnMove(list, from, one, 0, capturesOnly)
                if (!capturesOnly && r == 1 && board[from + 16] == EMPTY) {
                    list.add(Move.of(from, from + 16, 0, Move.DOUBLE_PUSH))
                }
            }
            if (f > 0) pawnCapture(list, from, from + 7, them, capturesOnly)
            if (f < 7) pawnCapture(list, from, from + 9, them, capturesOnly)
        } else {
            val one = from - 8
            if (one >= 0 && board[one] == EMPTY) {
                addPawnMove(list, from, one, 0, capturesOnly)
                if (!capturesOnly && r == 6 && board[from - 16] == EMPTY) {
                    list.add(Move.of(from, from - 16, 0, Move.DOUBLE_PUSH))
                }
            }
            if (f > 0) pawnCapture(list, from, from - 9, them, capturesOnly)
            if (f < 7) pawnCapture(list, from, from - 7, them, capturesOnly)
        }
    }

    private fun pawnCapture(list: MoveList, from: Int, to: Int, them: Int, capturesOnly: Boolean) {
        if (to !in 0..63) return
        val t = board[to]
        if (t != EMPTY && Piece.color(t) == them) {
            addPawnMove(list, from, to, Move.CAPTURE, capturesOnly)
        } else if (to == ep) {
            list.add(Move.of(from, to, 0, Move.EN_PASSANT))
        }
    }

    private fun genCastling(list: MoveList, us: Int) {
        val them = us xor 1
        val k = if (us == WHITE) 4 else 60
        if (kingSq[us] != k) return
        val rook = Piece.make(us, ROOK)
        val kingSide = if (us == WHITE) 1 else 4
        val queenSide = if (us == WHITE) 2 else 8
        if (castling and kingSide != 0 && board[k + 3] == rook &&
            board[k + 1] == EMPTY && board[k + 2] == EMPTY &&
            !isAttacked(k, them) && !isAttacked(k + 1, them) && !isAttacked(k + 2, them)
        ) list.add(Move.of(k, k + 2, 0, Move.CASTLE))
        if (castling and queenSide != 0 && board[k - 4] == rook &&
            board[k - 1] == EMPTY && board[k - 2] == EMPTY && board[k - 3] == EMPTY &&
            !isAttacked(k, them) && !isAttacked(k - 1, them) && !isAttacked(k - 2, them)
        ) list.add(Move.of(k, k - 2, 0, Move.CASTLE))
    }

    fun legalMoves(): IntArray {
        val list = MoveList()
        generate(list)
        val out = IntArray(list.size)
        var n = 0
        val us = side
        for (i in 0 until list.size) {
            val m = list.moves[i]
            makeMove(m)
            if (!isAttacked(kingSq[us], us xor 1)) out[n++] = m
            unmakeMove()
        }
        return out.copyOf(n)
    }

    // ---------------------------------------------------------------- make / unmake

    fun makeMove(m: Int) {
        val from = Move.from(m)
        val to = Move.to(m)
        val fl = Move.flags(m)
        val p = board[from]
        val us = side
        val them = us xor 1

        uMove[sp] = m; uCastling[sp] = castling; uEp[sp] = ep; uHalf[sp] = halfmove; uHash[sp] = hash

        var h = hash
        if (ep >= 0) h = h xor Zobrist.epFile[Square.file(ep)]
        h = h xor Zobrist.castle[castling]

        val captured: Int
        if (fl and Move.EN_PASSANT != 0) {
            val capSq = if (us == WHITE) to - 8 else to + 8
            captured = board[capSq]
            board[capSq] = EMPTY
            h = h xor Zobrist.piece[captured][capSq]
        } else {
            captured = board[to]
            if (captured != EMPTY) h = h xor Zobrist.piece[captured][to]
        }
        uCaptured[sp] = captured

        board[from] = EMPTY
        h = h xor Zobrist.piece[p][from]
        val promo = Move.promo(m)
        val placed = if (promo != 0) Piece.make(us, promo) else p
        board[to] = placed
        h = h xor Zobrist.piece[placed][to]

        if (Piece.type(p) == KING) {
            kingSq[us] = to
            if (fl and Move.CASTLE != 0) {
                val rf: Int
                val rt: Int
                if (to > from) { rf = from + 3; rt = from + 1 } else { rf = from - 4; rt = from - 1 }
                val r = board[rf]
                board[rf] = EMPTY
                board[rt] = r
                h = h xor Zobrist.piece[r][rf] xor Zobrist.piece[r][rt]
            }
        }

        castling = castling and CASTLE_MASK[from] and CASTLE_MASK[to]
        h = h xor Zobrist.castle[castling]

        ep = -1
        if (fl and Move.DOUBLE_PUSH != 0) {
            val ef = Square.file(to)
            val enemyPawn = Piece.make(them, PAWN)
            if ((ef > 0 && board[to - 1] == enemyPawn) || (ef < 7 && board[to + 1] == enemyPawn)) {
                ep = (from + to) / 2
                h = h xor Zobrist.epFile[ef]
            }
        }

        halfmove = if (Piece.type(p) == PAWN || captured != EMPTY) 0 else halfmove + 1
        if (us == BLACK) fullmove++
        side = them
        h = h xor Zobrist.side
        hash = h
        sp++
    }

    /** Passes the turn (used by null-move pruning). Undo with [unmakeMove]. */
    fun makeNull() {
        uMove[sp] = Move.NONE; uCastling[sp] = castling; uEp[sp] = ep; uHalf[sp] = halfmove; uHash[sp] = hash
        uCaptured[sp] = EMPTY
        var h = hash
        if (ep >= 0) h = h xor Zobrist.epFile[Square.file(ep)]
        ep = -1
        halfmove = 0
        side = side xor 1
        hash = h xor Zobrist.side
        sp++
    }

    fun unmakeMove() {
        sp--
        val m = uMove[sp]
        side = side xor 1
        castling = uCastling[sp]; ep = uEp[sp]; halfmove = uHalf[sp]; hash = uHash[sp]
        if (m == Move.NONE) return
        val us = side
        val from = Move.from(m)
        val to = Move.to(m)
        val fl = Move.flags(m)
        val moved = board[to]
        val p = if (Move.promo(m) != 0) Piece.make(us, PAWN) else moved
        board[from] = p
        if (fl and Move.EN_PASSANT != 0) {
            board[to] = EMPTY
            board[if (us == WHITE) to - 8 else to + 8] = uCaptured[sp]
        } else {
            board[to] = uCaptured[sp]
        }
        if (Piece.type(p) == KING) {
            kingSq[us] = from
            if (fl and Move.CASTLE != 0) {
                val rf: Int
                val rt: Int
                if (to > from) { rf = from + 3; rt = from + 1 } else { rf = from - 4; rt = from - 1 }
                board[rf] = board[rt]
                board[rt] = EMPTY
            }
        }
        if (us == BLACK) fullmove--
    }

    // ---------------------------------------------------------------- FEN

    fun toFen(): String {
        val sb = StringBuilder()
        for (r in 7 downTo 0) {
            var empty = 0
            for (f in 0 until 8) {
                val p = board[Square.of(f, r)]
                if (p == EMPTY) empty++ else {
                    if (empty > 0) { sb.append(empty); empty = 0 }
                    sb.append(Piece.fenChar(p))
                }
            }
            if (empty > 0) sb.append(empty)
            if (r > 0) sb.append('/')
        }
        sb.append(if (side == WHITE) " w " else " b ")
        var c = ""
        if (castling and 1 != 0) c += "K"
        if (castling and 2 != 0) c += "Q"
        if (castling and 4 != 0) c += "k"
        if (castling and 8 != 0) c += "q"
        sb.append(if (c.isEmpty()) "-" else c)
        sb.append(' ').append(if (ep >= 0) Square.name(ep) else "-")
        sb.append(' ').append(halfmove).append(' ').append(fullmove)
        return sb.toString()
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        private const val MAX_STACK = 4096

        private val CASTLE_MASK = IntArray(64) { 15 }.also {
            it[0] = 15 and 2.inv()   // a1: white O-O-O
            it[7] = 15 and 1.inv()   // h1: white O-O
            it[4] = 15 and 3.inv()   // e1
            it[56] = 15 and 8.inv()  // a8: black O-O-O
            it[63] = 15 and 4.inv()  // h8: black O-O
            it[60] = 15 and 12.inv() // e8
        }

        fun start(): Position = fromFen(START_FEN)

        /** Parses a FEN string; throws IllegalArgumentException when it is not usable. */
        fun fromFen(fen: String): Position {
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.isNotEmpty()) { "Empty FEN" }
            val pos = Position()
            val rows = parts[0].split('/')
            require(rows.size == 8) { "FEN needs 8 ranks" }
            var kings = 0
            for ((i, row) in rows.withIndex()) {
                val r = 7 - i
                var f = 0
                for (ch in row) {
                    if (ch.isDigit()) {
                        f += ch - '0'
                    } else {
                        val p = Piece.fromFenChar(ch)
                        require(p != EMPTY && f < 8) { "Bad FEN piece '$ch'" }
                        pos.board[Square.of(f, r)] = p
                        if (Piece.type(p) == KING) {
                            pos.kingSq[Piece.color(p)] = Square.of(f, r)
                            kings++
                        }
                        f++
                    }
                }
                require(f == 8) { "FEN rank ${r + 1} is not 8 squares" }
            }
            require(kings == 2) { "FEN needs one king of each colour" }
            pos.side = if (parts.getOrNull(1) == "b") BLACK else WHITE
            val c = parts.getOrNull(2) ?: "-"
            var cr = 0
            if ('K' in c && pos.board[4] == Piece.make(WHITE, KING) && pos.board[7] == Piece.make(WHITE, ROOK)) cr = cr or 1
            if ('Q' in c && pos.board[4] == Piece.make(WHITE, KING) && pos.board[0] == Piece.make(WHITE, ROOK)) cr = cr or 2
            if ('k' in c && pos.board[60] == Piece.make(BLACK, KING) && pos.board[63] == Piece.make(BLACK, ROOK)) cr = cr or 4
            if ('q' in c && pos.board[60] == Piece.make(BLACK, KING) && pos.board[56] == Piece.make(BLACK, ROOK)) cr = cr or 8
            pos.castling = cr
            val epName = parts.getOrNull(3) ?: "-"
            if (epName != "-") {
                val e = Square.parse(epName)
                if (e >= 0) {
                    // Keep it only if a pawn of the side to move can capture there.
                    val us = pos.side
                    val pawn = Piece.make(us, PAWN)
                    val from1 = if (us == WHITE) e - 9 else e + 7
                    val from2 = if (us == WHITE) e - 7 else e + 9
                    val f = Square.file(e)
                    val ok = (f > 0 && from1 in 0..63 && pos.board[from1] == pawn) ||
                        (f < 7 && from2 in 0..63 && pos.board[from2] == pawn)
                    if (ok) pos.ep = e
                }
            }
            pos.halfmove = parts.getOrNull(4)?.toIntOrNull() ?: 0
            pos.fullmove = parts.getOrNull(5)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            pos.hash = pos.computeHash()
            require(!pos.isAttacked(pos.kingSq[pos.side xor 1], pos.side)) { "The side not to move is in check" }
            return pos
        }
    }
}
