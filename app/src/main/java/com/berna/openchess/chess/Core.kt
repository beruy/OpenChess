package com.berna.openchess.chess

/**
 * Piece codes: bits 0-2 hold the type, bit 3 the colour.
 * White pieces are 1..6, black pieces 9..14, 0 is an empty square.
 */
object Piece {
    const val EMPTY = 0
    const val PAWN = 1
    const val KNIGHT = 2
    const val BISHOP = 3
    const val ROOK = 4
    const val QUEEN = 5
    const val KING = 6
    /** The super queen (also called the Amazon): moves like a queen or a knight. */
    const val AMAZON = 7

    const val WHITE = 0
    const val BLACK = 1

    fun make(color: Int, type: Int): Int = (color shl 3) or type
    fun type(p: Int): Int = p and 7
    fun color(p: Int): Int = p shr 3

    /** Upper-case letter used in SAN and FEN ("P" for pawns, "A" for the super queen). */
    fun letter(type: Int): Char = " PNBRQKA"[type]

    fun fenChar(p: Int): Char {
        val c = letter(type(p))
        return if (color(p) == WHITE) c else c.lowercaseChar()
    }

    fun fromFenChar(ch: Char): Int {
        val type = when (ch.uppercaseChar()) {
            'P' -> PAWN
            'N' -> KNIGHT
            'B' -> BISHOP
            'R' -> ROOK
            'Q' -> QUEEN
            'K' -> KING
            'A' -> AMAZON
            else -> return EMPTY
        }
        return make(if (ch.isUpperCase()) WHITE else BLACK, type)
    }

    fun typeFromLetter(ch: Char): Int = when (ch.uppercaseChar()) {
        'N' -> KNIGHT
        'B' -> BISHOP
        'R' -> ROOK
        'Q' -> QUEEN
        'K' -> KING
        'P' -> PAWN
        'A' -> AMAZON
        else -> EMPTY
    }
}

/** Squares are numbered 0 = a1, 1 = b1, ... 63 = h8. */
object Square {
    fun file(s: Int): Int = s and 7
    fun rank(s: Int): Int = s shr 3
    fun of(file: Int, rank: Int): Int = rank * 8 + file
    fun name(s: Int): String = "${'a' + file(s)}${'1' + rank(s)}"
    fun parse(name: String): Int {
        if (name.length != 2) return -1
        val f = name[0] - 'a'
        val r = name[1] - '1'
        if (f !in 0..7 || r !in 0..7) return -1
        return of(f, r)
    }
    fun isLight(s: Int): Boolean = (file(s) + rank(s)) % 2 == 1
}

/**
 * A move packed into an Int:
 * bits 0-5 from, 6-11 to, 12-14 promotion piece type, 15+ flags.
 */
object Move {
    const val NONE = 0
    const val CAPTURE = 1
    const val EN_PASSANT = 2
    const val CASTLE = 4
    const val DOUBLE_PUSH = 8

    fun of(from: Int, to: Int, promo: Int = 0, flags: Int = 0): Int =
        from or (to shl 6) or (promo shl 12) or (flags shl 15)

    fun from(m: Int): Int = m and 63
    fun to(m: Int): Int = (m shr 6) and 63
    fun promo(m: Int): Int = (m shr 12) and 7
    fun flags(m: Int): Int = m ushr 15
    fun isCapture(m: Int): Boolean = flags(m) and (CAPTURE or EN_PASSANT) != 0

    fun uci(m: Int): String {
        val p = promo(m)
        val suffix = if (p != 0) Piece.letter(p).lowercaseChar().toString() else ""
        return Square.name(from(m)) + Square.name(to(m)) + suffix
    }
}

/** Fixed-size move buffer used by the generator and the search (no allocation per node). */
class MoveList {
    val moves = IntArray(256)
    val scores = IntArray(256)
    var size = 0

    fun clear() {
        size = 0
    }

    fun add(m: Int) {
        moves[size++] = m
    }

    /** Swaps the best-scored remaining move into slot [i] and returns it. */
    fun pickNext(i: Int): Int {
        var best = i
        for (j in i + 1 until size) if (scores[j] > scores[best]) best = j
        if (best != i) {
            val tm = moves[i]; moves[i] = moves[best]; moves[best] = tm
            val ts = scores[i]; scores[i] = scores[best]; scores[best] = ts
        }
        return moves[i]
    }
}

/** Precomputed attack tables. */
object Tables {
    val knight: Array<IntArray>
    val king: Array<IntArray>

    /** rays[sq][dir]: squares from sq outward. Directions 0-3 are straight, 4-7 diagonal. */
    val rays: Array<Array<IntArray>>

    private val dirs = arrayOf(
        intArrayOf(0, 1), intArrayOf(0, -1), intArrayOf(1, 0), intArrayOf(-1, 0),
        intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, 1), intArrayOf(-1, -1)
    )

    init {
        val kn = arrayOf(
            intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
            intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
        )
        knight = Array(64) { sq -> jumps(sq, kn) }
        king = Array(64) { sq -> jumps(sq, dirs) }
        rays = Array(64) { sq ->
            Array(8) { d ->
                val out = ArrayList<Int>()
                var f = Square.file(sq) + dirs[d][0]
                var r = Square.rank(sq) + dirs[d][1]
                while (f in 0..7 && r in 0..7) {
                    out.add(Square.of(f, r))
                    f += dirs[d][0]; r += dirs[d][1]
                }
                out.toIntArray()
            }
        }
    }

    private fun jumps(sq: Int, offsets: Array<IntArray>): IntArray {
        val out = ArrayList<Int>()
        for (o in offsets) {
            val f = Square.file(sq) + o[0]
            val r = Square.rank(sq) + o[1]
            if (f in 0..7 && r in 0..7) out.add(Square.of(f, r))
        }
        return out.toIntArray()
    }
}

/** Zobrist keys for position hashing (fixed seed, so hashes are stable between runs). */
object Zobrist {
    val piece: Array<LongArray>
    val castle: LongArray
    val epFile: LongArray
    val side: Long

    init {
        val rnd = java.util.Random(0x0C0FFEE5EEDL)
        piece = Array(16) { LongArray(64) { rnd.nextLong() } }
        castle = LongArray(16) { rnd.nextLong() }
        epFile = LongArray(8) { rnd.nextLong() }
        side = rnd.nextLong()
    }
}
