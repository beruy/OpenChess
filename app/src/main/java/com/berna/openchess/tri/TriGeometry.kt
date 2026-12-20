package com.berna.openchess.tri

/**
 * Geometry of Tri-Level Chess, the three-dimensional chess game seen in Star Trek
 * (board layout after Franz Joseph and Andrew Bartmess).
 *
 * Seen from above, the squares form 6 files (z, a, b, c, d, e) and 10 ranks (0..9).
 * A "column" is one file/rank pair; a "cell" is a column at one height.
 *
 * Heights (elevations):
 *   2 = White's level (W), main board, files a-d, ranks 1-4
 *   4 = Neutral level (N), main board, files a-d, ranks 3-6
 *   6 = Black's level (B), main board, files a-d, ranks 5-8
 *   3, 5, 7 = attack boards that sit just above W, N and B.
 *
 * Each main board has four pins at its corners. An attack board (2x2) sits on a pin and
 * covers the corner square of the main board plus three squares hanging outside it.
 * Pins are numbered 1..6 along each side, in order of rank, and named QL1..QL6 on the
 * queen's side (files z, a) and KL1..KL6 on the king's side (files d, e).
 */
object Tri {
    const val FILES = 6
    const val RANKS = 10
    const val COLUMNS = FILES * RANKS
    const val CELLS = COLUMNS * 8

    const val FILE_CHARS = "zabcde"

    fun column(file: Int, rank: Int): Int =
        if (file < 0 || file >= FILES || rank < 0 || rank >= RANKS) -1 else rank * FILES + file

    fun fileOf(column: Int): Int = column % FILES
    fun rankOf(column: Int): Int = column / FILES

    fun cell(column: Int, elevation: Int): Int = column * 8 + elevation
    fun columnOf(cell: Int): Int = cell shr 3
    fun elevationOf(cell: Int): Int = cell and 7
    fun cellFileOf(cell: Int): Int = fileOf(columnOf(cell))
    fun cellRankOf(cell: Int): Int = rankOf(columnOf(cell))

    /** Elevations of the three main boards. */
    const val W = 2
    const val N = 4
    const val B = 6

    /** Lowest rank of the main board at elevation 2, 4 or 6. */
    fun mainLowRank(elevation: Int): Int = elevation - 1

    fun isMainElevation(e: Int): Boolean = e == W || e == N || e == B

    /** Main-board cells exist for ever; attack-board cells depend on where the boards are. */
    val MAIN_MASK = IntArray(COLUMNS).also { mask ->
        for (e in intArrayOf(W, N, B)) {
            val lo = mainLowRank(e)
            for (r in lo..lo + 3) for (f in 1..4) mask[column(f, r)] = mask[column(f, r)] or (1 shl e)
        }
    }

    // ------------------------------------------------------------------ pins

    const val PINS = 12

    /** Pin index = side * 6 + (number - 1); side 0 is the queen's side, 1 the king's side. */
    fun pin(side: Int, number: Int): Int = side * 6 + number - 1
    fun pinSide(pin: Int): Int = pin / 6
    fun pinNumber(pin: Int): Int = pin % 6 + 1

    /** Lowest rank an attack board covers on pins 1..6. */
    private val PIN_LOW_RANK = intArrayOf(0, 2, 4, 4, 6, 8)
    /** Elevation of an attack board on pins 1..6. */
    private val PIN_ELEVATION = intArrayOf(3, 5, 3, 7, 5, 7)

    fun pinLowRank(pin: Int): Int = PIN_LOW_RANK[pin % 6]
    fun pinElevation(pin: Int): Int = PIN_ELEVATION[pin % 6]

    /** The main board (elevation) a pin belongs to. */
    fun pinMain(pin: Int): Int = pinElevation(pin) - 1

    /** True for pins on the side of the main board facing rank 0. */
    fun pinIsRear(pin: Int): Boolean = pinLowRank(pin) < mainLowRank(pinMain(pin))

    /** Files covered on the pin's side: outer file first, then the inner one. */
    fun pinFiles(pin: Int): IntArray = if (pinSide(pin) == 0) intArrayOf(0, 1) else intArrayOf(5, 4)

    fun pinName(pin: Int): String = (if (pinSide(pin) == 0) "QL" else "KL") + pinNumber(pin)

    /**
     * The four cells of an attack board standing on [pin], indexed by
     * (rank offset) * 2 + (0 = outer file, 1 = inner file).
     */
    fun pinCells(pin: Int): IntArray {
        val files = pinFiles(pin)
        val lo = pinLowRank(pin)
        val e = pinElevation(pin)
        return IntArray(4) { i -> cell(column(files[i % 2], lo + i / 2), e) }
    }

    /** Index of [cell] among [pinCells] of [pin], or -1. */
    fun slotOf(pin: Int, cell: Int): Int = pinCells(pin).indexOf(cell)

    /** Pins an attack board on [pin] may move to: one or two steps along its side, or straight across. */
    fun neighbourPins(pin: Int): IntArray {
        val side = pinSide(pin)
        val n = pinNumber(pin)
        val out = ArrayList<Int>(5)
        for (m in n - 2..n + 2) if (m != n && m in 1..6) out.add(pin(side, m))
        out.add(pin(1 - side, n))
        return out.toIntArray()
    }

    // ------------------------------------------------------------------ attack boards

    /** Attack boards: 0 White QL, 1 White KL, 2 Black QL, 3 Black KL. */
    const val BOARDS = 4
    val BOARD_OWNER = intArrayOf(0, 0, 1, 1)
    val BOARD_START_PIN = intArrayOf(pin(0, 1), pin(1, 1), pin(0, 6), pin(1, 6))

    fun boardName(b: Int): String = (if (BOARD_OWNER[b] == 0) "White " else "Black ") + if (b % 2 == 0) "QL" else "KL"

    // ------------------------------------------------------------------ names

    fun levelName(elevation: Int, column: Int): String = when (elevation) {
        W -> "W"
        N -> "N"
        B -> "B"
        else -> pinAt(column, elevation)?.let { pinName(it) } ?: "?"
    }

    /** The pin whose attack board would cover [column] at [elevation], or null. */
    fun pinAt(column: Int, elevation: Int): Int? {
        val f = fileOf(column)
        val r = rankOf(column)
        val side = when (f) {
            0, 1 -> 0
            4, 5 -> 1
            else -> return null
        }
        for (n in 1..6) {
            val p = pin(side, n)
            if (pinElevation(p) == elevation && r >= pinLowRank(p) && r <= pinLowRank(p) + 1) return p
        }
        return null
    }

    fun cellName(cell: Int): String {
        val col = columnOf(cell)
        return "${FILE_CHARS[fileOf(col)]}${rankOf(col)}${levelName(elevationOf(cell), col)}"
    }

    val LEVEL_TITLES = mapOf(W to "White's level", N to "Neutral level", B to "Black's level")
}
