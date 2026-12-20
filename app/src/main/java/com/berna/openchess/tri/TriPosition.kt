package com.berna.openchess.tri

import com.berna.openchess.chess.Piece
import kotlin.random.Random

/** The two rule sets offered for Tri-Level Chess. */
enum class TriRules(val title: String, val short: String) {
    /**
     * Federation rules, after Andrew Bartmess's Federation Standard, with Jens Meder's
     * tournament rules used where Bartmess leaves things open: attack boards move,
     * castling and en passant are allowed.
     */
    FEDERATION("Federation rules", "Federation"),

    /** Simple rules: the attack boards stay where they are; no castling and no en passant. */
    SIMPLE("Simple rules", "Simple");

    val movableBoards: Boolean get() = this == FEDERATION
}

/**
 * Piece codes as in [Piece] (colour in bit 3, type in bits 0-2), plus [MOVED] once a
 * piece has moved. The flag decides double steps and castling.
 */
object TriPiece {
    const val MOVED = 16
    fun type(p: Int): Int = p and 7
    fun color(p: Int): Int = (p shr 3) and 1
    fun plain(p: Int): Int = p and 15
    fun hasMoved(p: Int): Boolean = p and MOVED != 0
}

/**
 * A move packed into an Int:
 * bits 0-8 from cell (or attack board number), 9-17 to cell (or pin),
 * 18-20 promotion type, 21-23 flag.
 */
object TriMove {
    const val NONE = 0
    const val NORMAL = 0
    const val DOUBLE = 1
    const val EN_PASSANT = 2
    const val CASTLE_KING = 3
    const val CASTLE_QUEEN = 4
    const val BOARD = 5

    fun make(from: Int, to: Int, promo: Int = 0, flag: Int = NORMAL): Int =
        from or (to shl 9) or (promo shl 18) or (flag shl 21) or (1 shl 24)

    fun from(m: Int): Int = m and 511
    fun to(m: Int): Int = (m shr 9) and 511
    fun promo(m: Int): Int = (m shr 18) and 7
    fun flag(m: Int): Int = (m shr 21) and 7
    fun isBoardMove(m: Int): Boolean = flag(m) == BOARD
    fun isCastle(m: Int): Boolean = flag(m) == CASTLE_KING || flag(m) == CASTLE_QUEEN
}

class TriMoveList(capacity: Int = 1024) {
    var moves = IntArray(capacity)
    var size = 0
    fun add(m: Int) {
        if (size == moves.size) moves = moves.copyOf(size * 2)
        moves[size++] = m
    }
    fun clear() {
        size = 0
    }
    operator fun get(i: Int): Int = moves[i]
    fun toList(): List<Int> = (0 until size).map { moves[it] }
}

class TriPosition(val rules: TriRules) {
    val board = IntArray(Tri.CELLS)
    /** For each column, a bit per elevation that has a square there. */
    val colMask = IntArray(Tri.COLUMNS)
    /** Number of pieces in each column, at any height. Any piece in a column blocks the path. */
    val colCount = IntArray(Tri.COLUMNS)
    /** Pin each attack board stands on. */
    val abPin = IntArray(Tri.BOARDS)
    /** Attack board on each pin, or -1. */
    val pinBoard = IntArray(Tri.PINS) { -1 }
    val kingCell = IntArray(2) { -1 }

    var side = Piece.WHITE
    /** Column a pawn skipped over with a double step on the last move, or -1. */
    var epColumn = -1
    /** Cell of that pawn. */
    var epVictim = -1
    var halfmove = 0
    var hash = 0L

    // Undo stack.
    private var depth = 0
    private var uCaptured = IntArray(256)
    private var uCapCell = IntArray(256)
    private var uOrig = IntArray(256)
    private var uEpCol = IntArray(256)
    private var uEpVictim = IntArray(256)
    private var uHalf = IntArray(256)
    private var uAux = IntArray(256)
    private var uHash = LongArray(256)

    // ------------------------------------------------------------------ setup

    fun clear() {
        board.fill(0)
        colCount.fill(0)
        pinBoard.fill(-1)
        for (b in 0 until Tri.BOARDS) abPin[b] = -1
        kingCell.fill(-1)
        side = Piece.WHITE
        epColumn = -1
        epVictim = -1
        halfmove = 0
        depth = 0
    }

    fun placeBoard(b: Int, pin: Int) {
        abPin[b] = pin
        pinBoard[pin] = b
    }

    /** Puts a piece on a cell; call [finish] after the last one. */
    fun put(cell: Int, piece: Int) {
        board[cell] = piece
    }

    /** Recomputes everything derived from the boards and pieces. */
    fun finish() {
        rebuildMasks()
        colCount.fill(0)
        kingCell.fill(-1)
        for (c in 0 until Tri.CELLS) {
            val p = board[c]
            if (p == 0) continue
            colCount[Tri.columnOf(c)]++
            if (TriPiece.type(p) == Piece.KING) kingCell[TriPiece.color(p)] = c
        }
        hash = computeHash()
    }

    private fun rebuildMasks() {
        System.arraycopy(Tri.MAIN_MASK, 0, colMask, 0, Tri.COLUMNS)
        for (b in 0 until Tri.BOARDS) {
            if (abPin[b] < 0) continue
            for (c in Tri.pinCells(abPin[b])) colMask[Tri.columnOf(c)] = colMask[Tri.columnOf(c)] or (1 shl Tri.elevationOf(c))
        }
    }

    fun exists(cell: Int): Boolean = colMask[Tri.columnOf(cell)] and (1 shl Tri.elevationOf(cell)) != 0

    fun computeHash(): Long {
        var h = 0L
        for (c in 0 until Tri.CELLS) if (board[c] != 0) h = h xor Z_PIECE[c * 32 + board[c]]
        for (b in 0 until Tri.BOARDS) if (abPin[b] >= 0) h = h xor Z_BOARD[b * Tri.PINS + abPin[b]]
        if (side == Piece.BLACK) h = h xor Z_SIDE
        if (epColumn >= 0) h = h xor Z_EP[epColumn]
        return h
    }

    fun copy(): TriPosition {
        val p = TriPosition(rules)
        p.clear()
        System.arraycopy(board, 0, p.board, 0, Tri.CELLS)
        System.arraycopy(abPin, 0, p.abPin, 0, Tri.BOARDS)
        System.arraycopy(pinBoard, 0, p.pinBoard, 0, Tri.PINS)
        p.side = side
        p.epColumn = epColumn
        p.epVictim = epVictim
        p.halfmove = halfmove
        p.finish()
        return p
    }

    // ------------------------------------------------------------------ attacks

    private fun columnHas(col: Int, piece: Int): Boolean {
        var m = colMask[col]
        while (m != 0) {
            val e = Integer.numberOfTrailingZeros(m)
            m = m and (m - 1)
            if (TriPiece.plain(board[col * 8 + e]) == piece) return true
        }
        return false
    }

    private fun columnHas2(col: Int, a: Int, b: Int): Boolean {
        var m = colMask[col]
        while (m != 0) {
            val e = Integer.numberOfTrailingZeros(m)
            m = m and (m - 1)
            val p = TriPiece.plain(board[col * 8 + e])
            if (p == a || p == b) return true
        }
        return false
    }

    /** Whether pieces of colour [by] attack [col] (and so every cell in it). */
    fun columnAttacked(col: Int, by: Int): Boolean {
        if (col < 0) return false
        val f = Tri.fileOf(col)
        val r = Tri.rankOf(col)
        val pawn = Piece.make(by, Piece.PAWN)
        val back = if (by == Piece.WHITE) -1 else 1
        for (df in intArrayOf(-1, 1)) {
            val c = Tri.column(f + df, r + back)
            if (c >= 0 && colCount[c] > 0 && columnHas(c, pawn)) return true
        }
        val knight = Piece.make(by, Piece.KNIGHT)
        for (o in KNIGHT) {
            val c = Tri.column(f + o[0], r + o[1])
            if (c >= 0 && colCount[c] > 0 && columnHas(c, knight)) return true
        }
        val king = Piece.make(by, Piece.KING)
        for (o in KING) {
            val c = Tri.column(f + o[0], r + o[1])
            if (c >= 0 && colCount[c] > 0 && columnHas(c, king)) return true
        }
        val queen = Piece.make(by, Piece.QUEEN)
        val rook = Piece.make(by, Piece.ROOK)
        val bishop = Piece.make(by, Piece.BISHOP)
        for (d in 0 until 8) {
            val o = KING[d]
            val slider = if (o[0] == 0 || o[1] == 0) rook else bishop
            var nf = f
            var nr = r
            while (true) {
                nf += o[0]
                nr += o[1]
                val c = Tri.column(nf, nr)
                if (c < 0 || colMask[c] == 0) break
                if (colCount[c] > 0) {
                    if (columnHas2(c, slider, queen)) return true
                    break
                }
            }
        }
        return false
    }

    fun inCheck(color: Int = side): Boolean {
        val k = kingCell[color]
        return k >= 0 && columnAttacked(Tri.columnOf(k), 1 - color)
    }

    // ------------------------------------------------------------------ move generation

    private fun addLandings(list: TriMoveList, from: Int, col: Int, capturesOnly: Boolean) {
        var m = colMask[col]
        while (m != 0) {
            val e = Integer.numberOfTrailingZeros(m)
            m = m and (m - 1)
            val to = col * 8 + e
            val t = board[to]
            if (t == 0) {
                if (!capturesOnly) list.add(TriMove.make(from, to))
            } else if (TriPiece.color(t) != side) {
                list.add(TriMove.make(from, to))
            }
        }
    }

    /** Pseudo-legal moves (they may leave the king in check). */
    fun generate(list: TriMoveList, capturesOnly: Boolean = false) {
        list.clear()
        for (col in 0 until Tri.COLUMNS) {
            if (colCount[col] == 0) continue
            var m = colMask[col]
            while (m != 0) {
                val e = Integer.numberOfTrailingZeros(m)
                m = m and (m - 1)
                val cell = col * 8 + e
                val p = board[cell]
                if (p == 0 || TriPiece.color(p) != side) continue
                genPiece(list, cell, p, capturesOnly)
            }
        }
        if (!capturesOnly && rules.movableBoards) {
            genCastles(list)
            genBoardMoves(list)
        }
    }

    private fun genPiece(list: TriMoveList, from: Int, p: Int, capturesOnly: Boolean) {
        val col = Tri.columnOf(from)
        val f = Tri.fileOf(col)
        val r = Tri.rankOf(col)
        when (TriPiece.type(p)) {
            Piece.PAWN -> genPawn(list, from, p, f, r, capturesOnly)
            Piece.KNIGHT -> for (o in KNIGHT) {
                val c = Tri.column(f + o[0], r + o[1])
                if (c >= 0 && colMask[c] != 0) addLandings(list, from, c, capturesOnly)
            }
            Piece.KING -> for (o in KING) {
                val c = Tri.column(f + o[0], r + o[1])
                if (c >= 0 && colMask[c] != 0) addLandings(list, from, c, capturesOnly)
            }
            Piece.BISHOP -> slide(list, from, f, r, 4, 8, capturesOnly)
            Piece.ROOK -> slide(list, from, f, r, 0, 4, capturesOnly)
            Piece.QUEEN -> slide(list, from, f, r, 0, 8, capturesOnly)
        }
    }

    private fun slide(list: TriMoveList, from: Int, f: Int, r: Int, d0: Int, d1: Int, capturesOnly: Boolean) {
        for (d in d0 until d1) {
            val o = DIRS[d]
            var nf = f
            var nr = r
            while (true) {
                nf += o[0]
                nr += o[1]
                val c = Tri.column(nf, nr)
                if (c < 0 || colMask[c] == 0) break
                addLandings(list, from, c, capturesOnly)
                if (colCount[c] > 0) break
            }
        }
    }

    fun isPromotionRank(color: Int, rank: Int): Boolean =
        if (color == Piece.WHITE) rank >= 8 else rank <= 1

    private fun addPawnMove(list: TriMoveList, from: Int, to: Int, color: Int, flag: Int, capturesOnly: Boolean) {
        if (isPromotionRank(color, Tri.cellRankOf(to))) {
            list.add(TriMove.make(from, to, Piece.QUEEN, flag))
            if (!capturesOnly) {
                list.add(TriMove.make(from, to, Piece.ROOK, flag))
                list.add(TriMove.make(from, to, Piece.BISHOP, flag))
                list.add(TriMove.make(from, to, Piece.KNIGHT, flag))
            }
        } else {
            list.add(TriMove.make(from, to, 0, flag))
        }
    }

    private fun genPawn(list: TriMoveList, from: Int, p: Int, f: Int, r: Int, capturesOnly: Boolean) {
        val color = TriPiece.color(p)
        val dir = if (color == Piece.WHITE) 1 else -1
        val c1 = Tri.column(f, r + dir)
        if (c1 >= 0 && colMask[c1] != 0) {
            val promoting = isPromotionRank(color, r + dir)
            if (!capturesOnly || promoting) {
                var m = colMask[c1]
                while (m != 0) {
                    val e = Integer.numberOfTrailingZeros(m)
                    m = m and (m - 1)
                    val to = c1 * 8 + e
                    if (board[to] == 0) addPawnMove(list, from, to, color, TriMove.NORMAL, capturesOnly)
                }
            }
            if (!capturesOnly && !TriPiece.hasMoved(p) && colCount[c1] == 0) {
                val c2 = Tri.column(f, r + 2 * dir)
                if (c2 >= 0) {
                    var m = colMask[c2]
                    while (m != 0) {
                        val e = Integer.numberOfTrailingZeros(m)
                        m = m and (m - 1)
                        val to = c2 * 8 + e
                        if (board[to] == 0) addPawnMove(list, from, to, color, TriMove.DOUBLE, false)
                    }
                }
            }
        }
        for (df in intArrayOf(-1, 1)) {
            val c = Tri.column(f + df, r + dir)
            if (c < 0) continue
            var m = colMask[c]
            while (m != 0) {
                val e = Integer.numberOfTrailingZeros(m)
                m = m and (m - 1)
                val to = c * 8 + e
                val t = board[to]
                if (t != 0 && TriPiece.color(t) != color) {
                    addPawnMove(list, from, to, color, TriMove.NORMAL, capturesOnly)
                } else if (t == 0 && c == epColumn && rules.movableBoards) {
                    list.add(TriMove.make(from, to, 0, TriMove.EN_PASSANT))
                }
            }
        }
    }

    /** Castling cells for [color]: king home, king-side rook home, queen-side rook home, queen home. */
    fun castleCells(color: Int): IntArray {
        val rank = if (color == Piece.WHITE) 0 else 9
        val e = if (color == Piece.WHITE) 3 else 7
        return intArrayOf(
            Tri.cell(Tri.column(4, rank), e),
            Tri.cell(Tri.column(5, rank), e),
            Tri.cell(Tri.column(0, rank), e),
            Tri.cell(Tri.column(1, rank), e)
        )
    }

    private fun genCastles(list: TriMoveList) {
        val cells = castleCells(side)
        val k = cells[0]
        if (kingCell[side] != k || board[k] != Piece.make(side, Piece.KING)) return
        if (!exists(k)) return
        if (inCheck()) return
        val rook = Piece.make(side, Piece.ROOK)
        if (exists(cells[1]) && board[cells[1]] == rook) {
            list.add(TriMove.make(k, cells[1], 0, TriMove.CASTLE_KING))
        }
        if (exists(cells[2]) && board[cells[2]] == rook && exists(cells[3]) && board[cells[3]] == 0) {
            list.add(TriMove.make(k, cells[3], 0, TriMove.CASTLE_QUEEN))
        }
    }

    /** The piece on attack board [b] when it carries exactly one, -1 when empty, -2 when it carries more. */
    fun boardCargo(b: Int): Int {
        var found = -1
        for (c in Tri.pinCells(abPin[b])) {
            if (board[c] != 0) {
                if (found >= 0) return -2
                found = c
            }
        }
        return found
    }

    /** The player who may move attack board [b] now: the owner of its only piece, or its original owner when empty. */
    fun boardController(b: Int): Int {
        val cargo = boardCargo(b)
        return when {
            cargo == -2 -> -1
            cargo >= 0 -> TriPiece.color(board[cargo])
            else -> Tri.BOARD_OWNER[b]
        }
    }

    private fun genBoardMoves(list: TriMoveList) {
        val forward = if (side == Piece.WHITE) 1 else -1
        for (b in 0 until Tri.BOARDS) {
            val pin = abPin[b]
            if (pin < 0) continue
            val cargo = boardCargo(b)
            if (cargo == -2) continue
            if (boardController(b) != side) continue
            val n = Tri.pinNumber(pin)
            for (q in Tri.neighbourPins(pin)) {
                if (pinBoard[q] != -1) continue
                val dn = Tri.pinNumber(q) - n
                // A loaded board moves only forward or sideways; an empty one also backwards.
                if (dn * forward < 0 && cargo >= 0) continue
                list.add(TriMove.make(b, q, 0, TriMove.BOARD))
            }
        }
    }

    fun legalMoves(): List<Int> {
        val list = TriMoveList()
        generate(list)
        val out = ArrayList<Int>(list.size)
        for (i in 0 until list.size) {
            val m = list[i]
            if (makeMove(m)) {
                undoMove()
                out.add(m)
            }
        }
        return out
    }

    // ------------------------------------------------------------------ make / unmake

    private fun grow() {
        val n = uCaptured.size * 2
        uCaptured = uCaptured.copyOf(n)
        uCapCell = uCapCell.copyOf(n)
        uOrig = uOrig.copyOf(n)
        uEpCol = uEpCol.copyOf(n)
        uEpVictim = uEpVictim.copyOf(n)
        uHalf = uHalf.copyOf(n)
        uAux = uAux.copyOf(n)
        uHash = uHash.copyOf(n)
        uMove = uMove.copyOf(n)
    }

    private var uMove = IntArray(256)

    private fun lift(cell: Int): Int {
        val p = board[cell]
        board[cell] = 0
        colCount[Tri.columnOf(cell)]--
        hash = hash xor Z_PIECE[cell * 32 + p]
        return p
    }

    private fun drop(cell: Int, p: Int) {
        board[cell] = p
        colCount[Tri.columnOf(cell)]++
        hash = hash xor Z_PIECE[cell * 32 + p]
        if (TriPiece.type(p) == Piece.KING) kingCell[TriPiece.color(p)] = cell
    }

    /** Plays [m]; returns false (and takes it back) if it leaves the mover's king in check. */
    fun makeMove(m: Int): Boolean {
        val mover = side
        makeUnchecked(m)
        if (inCheck(mover)) {
            undoMove()
            return false
        }
        return true
    }

    fun makeUnchecked(m: Int) {
        if (depth == uCaptured.size) grow()
        val d = depth++
        uMove[d] = m
        uEpCol[d] = epColumn
        uEpVictim[d] = epVictim
        uHalf[d] = halfmove
        uHash[d] = hash
        uCaptured[d] = 0
        uCapCell[d] = -1
        uAux[d] = -1
        if (epColumn >= 0) hash = hash xor Z_EP[epColumn]
        epColumn = -1
        epVictim = -1
        halfmove++

        val flag = TriMove.flag(m)
        val from = TriMove.from(m)
        val to = TriMove.to(m)
        when (flag) {
            TriMove.BOARD -> moveBoard(d, from, to)
            TriMove.CASTLE_KING -> {
                val king = lift(from)
                val rook = lift(to)
                uOrig[d] = king
                uAux[d] = rook
                drop(to, king or TriPiece.MOVED)
                drop(from, rook or TriPiece.MOVED)
            }
            TriMove.CASTLE_QUEEN -> {
                val rookCell = castleCells(TriPiece.color(board[from]))[2]
                val king = lift(from)
                val rook = lift(rookCell)
                uOrig[d] = king
                uAux[d] = rook
                drop(to, king or TriPiece.MOVED)
                drop(from, rook or TriPiece.MOVED)
            }
            else -> {
                val p = lift(from)
                uOrig[d] = p
                val capCell = if (flag == TriMove.EN_PASSANT) uEpVictim[d] else to
                if (board[capCell] != 0) {
                    uCaptured[d] = lift(capCell)
                    uCapCell[d] = capCell
                    halfmove = 0
                }
                if (TriPiece.type(p) == Piece.PAWN) halfmove = 0
                val promo = TriMove.promo(m)
                val placed = (if (promo != 0) Piece.make(TriPiece.color(p), promo) else TriPiece.plain(p)) or TriPiece.MOVED
                drop(to, placed)
                if (flag == TriMove.DOUBLE) {
                    epColumn = Tri.column(Tri.cellFileOf(to), (Tri.cellRankOf(from) + Tri.cellRankOf(to)) / 2)
                    epVictim = to
                    hash = hash xor Z_EP[epColumn]
                }
            }
        }
        side = 1 - side
        hash = hash xor Z_SIDE
    }

    private fun moveBoard(d: Int, b: Int, q: Int) {
        val p = abPin[b]
        val cargo = boardCargo(b)
        var piece = 0
        var slot = -1
        if (cargo >= 0) {
            slot = Tri.slotOf(p, cargo)
            piece = lift(cargo)
            uOrig[d] = piece
        }
        uAux[d] = p
        setBoardPin(b, p, q)
        if (cargo >= 0) {
            val dest = Tri.pinCells(q)[slot]
            var placed = piece or TriPiece.MOVED
            if (TriPiece.type(piece) == Piece.PAWN && isPromotionRank(TriPiece.color(piece), Tri.cellRankOf(dest))) {
                placed = Piece.make(TriPiece.color(piece), Piece.QUEEN) or TriPiece.MOVED
            }
            drop(dest, placed)
            uCapCell[d] = dest
        }
    }

    private fun setBoardPin(b: Int, from: Int, to: Int) {
        for (c in Tri.pinCells(from)) {
            val col = Tri.columnOf(c)
            colMask[col] = colMask[col] and (1 shl Tri.elevationOf(c)).inv()
        }
        for (c in Tri.pinCells(to)) {
            val col = Tri.columnOf(c)
            colMask[col] = colMask[col] or (1 shl Tri.elevationOf(c))
        }
        pinBoard[from] = -1
        pinBoard[to] = b
        abPin[b] = to
        hash = hash xor Z_BOARD[b * Tri.PINS + from] xor Z_BOARD[b * Tri.PINS + to]
    }

    fun undoMove() {
        val d = --depth
        val m = uMove[d]
        side = 1 - side
        val flag = TriMove.flag(m)
        val from = TriMove.from(m)
        val to = TriMove.to(m)
        when (flag) {
            TriMove.BOARD -> {
                val oldPin = uAux[d]
                val dest = uCapCell[d]
                var slot = -1
                if (dest >= 0) {
                    slot = Tri.slotOf(abPin[from], dest)
                    lift(dest)
                }
                setBoardPin(from, abPin[from], oldPin)
                if (dest >= 0) drop(Tri.pinCells(oldPin)[slot], uOrig[d])
            }
            TriMove.CASTLE_KING -> {
                lift(to)
                lift(from)
                drop(from, uOrig[d])
                drop(to, uAux[d])
            }
            TriMove.CASTLE_QUEEN -> {
                val rookCell = castleCells(TriPiece.color(uOrig[d]))[2]
                lift(to)
                lift(from)
                drop(from, uOrig[d])
                drop(rookCell, uAux[d])
            }
            else -> {
                lift(to)
                drop(from, uOrig[d])
                if (uCapCell[d] >= 0) drop(uCapCell[d], uCaptured[d])
            }
        }
        epColumn = uEpCol[d]
        epVictim = uEpVictim[d]
        halfmove = uHalf[d]
        hash = uHash[d]
    }

    /** The piece captured by the last move played (0 if none). */
    fun lastCaptured(): Int = if (depth == 0) 0 else uCaptured[depth - 1]

    // ------------------------------------------------------------------ helpers

    fun isCapture(m: Int): Boolean {
        val flag = TriMove.flag(m)
        if (flag == TriMove.EN_PASSANT) return true
        if (flag == TriMove.BOARD || flag == TriMove.CASTLE_KING || flag == TriMove.CASTLE_QUEEN) return false
        return board[TriMove.to(m)] != 0
    }

    /** Only kings, or kings and a single knight or bishop. */
    fun insufficientMaterial(): Boolean {
        var minors = 0
        for (c in 0 until Tri.CELLS) {
            val p = board[c]
            if (p == 0) continue
            when (TriPiece.type(p)) {
                Piece.KING -> {}
                Piece.KNIGHT, Piece.BISHOP -> minors++
                else -> return false
            }
        }
        return minors <= 1
    }

    /** Long algebraic text of a legal move, before it is played. */
    fun moveText(m: Int): String {
        val flag = TriMove.flag(m)
        val from = TriMove.from(m)
        val to = TriMove.to(m)
        return when (flag) {
            TriMove.BOARD -> "${Tri.pinName(abPin[from])}→${Tri.pinName(to)}"
            TriMove.CASTLE_KING -> "O-O"
            TriMove.CASTLE_QUEEN -> "O-O-O"
            else -> {
                val p = board[from]
                val letter = if (TriPiece.type(p) == Piece.PAWN) "" else Piece.letter(TriPiece.type(p)).toString()
                val sep = if (isCapture(m)) "×" else "–"
                val promo = if (TriMove.promo(m) != 0) "=" + Piece.letter(TriMove.promo(m)) else ""
                val ep = if (flag == TriMove.EN_PASSANT) " e.p." else ""
                "$letter${Tri.cellName(from)}$sep${Tri.cellName(to)}$promo$ep"
            }
        }
    }

    companion object {
        val DIRS = arrayOf(
            intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1),
            intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
        )
        val KING = DIRS
        val KNIGHT = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )

        private val rnd = Random(0x3D3D3D)
        val Z_PIECE = LongArray(Tri.CELLS * 32) { rnd.nextLong() }
        val Z_BOARD = LongArray(Tri.BOARDS * Tri.PINS) { rnd.nextLong() }
        val Z_SIDE = rnd.nextLong()
        val Z_EP = LongArray(Tri.COLUMNS) { rnd.nextLong() }

        /** The starting position (Franz Joseph / Bartmess layout). */
        fun start(rules: TriRules): TriPosition {
            val p = TriPosition(rules)
            p.clear()
            for (b in 0 until Tri.BOARDS) p.placeBoard(b, Tri.BOARD_START_PIN[b])
            fun put(file: Char, rank: Int, e: Int, color: Int, type: Int) =
                p.put(Tri.cell(Tri.column(Tri.FILE_CHARS.indexOf(file), rank), e), Piece.make(color, type))
            for ((color, back, pawns, eMain, eAb, abBack, abPawns) in listOf(
                Setup(Piece.WHITE, 1, 2, Tri.W, 3, 0, 1),
                Setup(Piece.BLACK, 8, 7, Tri.B, 7, 9, 8)
            )) {
                put('a', back, eMain, color, Piece.KNIGHT)
                put('b', back, eMain, color, Piece.BISHOP)
                put('c', back, eMain, color, Piece.BISHOP)
                put('d', back, eMain, color, Piece.KNIGHT)
                for (f in "abcd") put(f, pawns, eMain, color, Piece.PAWN)
                put('z', abBack, eAb, color, Piece.ROOK)
                put('a', abBack, eAb, color, Piece.QUEEN)
                put('d', abBack, eAb, color, Piece.KING)
                put('e', abBack, eAb, color, Piece.ROOK)
                for (f in "zade") put(f, abPawns, eAb, color, Piece.PAWN)
            }
            p.finish()
            return p
        }

        private data class Setup(
            val color: Int, val back: Int, val pawns: Int, val eMain: Int,
            val eAb: Int, val abBack: Int, val abPawns: Int
        )
    }
}
