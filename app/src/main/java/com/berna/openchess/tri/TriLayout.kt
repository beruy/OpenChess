package com.berna.openchess.tri

import kotlin.math.cos
import kotlin.math.sin

/** A rectangle in layout units (one unit = one square). */
data class URect(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val cx: Float get() = x + w / 2
    val cy: Float get() = y + h / 2
    fun contains(px: Float, py: Float): Boolean = px >= x && px < right && py >= y && py < bottom
    fun inflate(d: Float) = URect(x - d, y - d, w + 2 * d, h + 2 * d)
    fun union(o: URect): URect {
        val l = minOf(x, o.x)
        val t = minOf(y, o.y)
        return URect(l, t, maxOf(right, o.right) - l, maxOf(bottom, o.bottom) - t)
    }
}

sealed interface TriHit {
    data class Cell(val cell: Int) : TriHit
    data class Handle(val board: Int) : TriHit
    data class Pin(val pin: Int) : TriHit
    data object None : TriHit
}

/**
 * Where everything goes when the three levels are drawn as flat boards side by side.
 *
 * Each level is a panel: the 4x4 main board with its four pins around it. An attack board
 * on a pin is drawn just outside the main board's corner, on the same ranks it covers.
 *
 * [wide]: panels left to right (W, N, B), each raised by its rank offset, so one rank sits
 * at the same height in every panel. Otherwise the panels are stacked (B on top, W at the bottom).
 */
class TriLayout(val wide: Boolean, val flipped: Boolean) {
    private val gap = 0.3f
    private val panelWidth = 8f + 2 * gap
    private val panelGap = 0.9f
    private val top = 0.8f
    private val bottom = 0.7f
    private val blockHeight = top + 6f + bottom

    val width: Float = if (wide) 3 * panelWidth + 2 * panelGap else panelWidth
    val height: Float = if (wide) top + 10f + bottom else 3 * blockHeight

    /** Panel index 0 = W, 1 = N, 2 = B for an elevation. */
    private fun panelOf(elevation: Int): Int = (elevation - 2) / 2

    /** Lowest rank shown in panel [m]. */
    private fun panelLowRank(m: Int): Int = 2 * m

    private fun panelOrigin(m: Int): Pair<Float, Float> = if (wide) {
        Pair(m * (panelWidth + panelGap), top + (9 - (panelLowRank(m) + 5)))
    } else {
        Pair(0f, (2 - m) * blockHeight + top)
    }

    private fun flip(r: URect): URect = if (!flipped) r else URect(width - r.x - r.w, height - r.y - r.h, r.w, r.h)

    private fun rawCell(cell: Int): URect {
        val e = Tri.elevationOf(cell)
        val m = panelOf(e)
        val f = Tri.cellFileOf(cell)
        val r = Tri.cellRankOf(cell)
        val (ox, oy) = panelOrigin(m)
        val row = panelLowRank(m) + 5 - r
        val x = if (e % 2 == 0) 2 + gap + (f - 1) else if (f <= 1) f.toFloat() else 2 + gap + 4 + gap + (f - 4)
        return URect(ox + x, oy + row, 1f, 1f)
    }

    fun cellRect(cell: Int): URect = flip(rawCell(cell))

    private fun rawPin(pin: Int): URect {
        val cells = Tri.pinCells(pin)
        var r = rawCell(cells[0])
        for (i in 1 until 4) r = r.union(rawCell(cells[i]))
        return r
    }

    fun pinRect(pin: Int): URect = flip(rawPin(pin))

    /** The handle drawn beside an attack board, used to pick the board itself up. */
    fun handleRect(pin: Int): URect {
        val p = rawPin(pin)
        val rear = Tri.pinIsRear(pin)
        val h = 0.5f
        val w = 1.7f
        val raw = URect(p.cx - w / 2, if (rear) p.bottom + 0.08f else p.y - h - 0.08f, w, h)
        return flip(raw)
    }

    /** The main board of level [elevation] (2, 4 or 6). */
    fun mainRect(elevation: Int): URect {
        val lo = Tri.mainLowRank(elevation)
        val a = rawCell(Tri.cell(Tri.column(1, lo), elevation))
        val b = rawCell(Tri.cell(Tri.column(4, lo + 3), elevation))
        return flip(a.union(b))
    }

    /** Centre of the level's title, just above its main board. */
    fun titleAnchor(elevation: Int): Pair<Float, Float> {
        val r = mainRect(elevation)
        return Pair(r.cx, r.y - 0.45f)
    }

    /**
     * In the wide layout the staircase leaves two empty corners, top left and bottom right
     * (flipping swaps them, so both stay empty). Room for the status and the 3D view.
     */
    fun freeTopLeft(): URect = URect(0f, 0f, panelWidth, 4.1f)
    fun freeBottomRight(): URect = URect(width - panelWidth, 7.5f, panelWidth, height - 7.5f)

    fun hit(x: Float, y: Float, pos: TriPosition): TriHit {
        if (pos.rules.movableBoards) {
            for (b in 0 until Tri.BOARDS) {
                val pin = pos.abPin[b]
                if (pin >= 0 && handleRect(pin).inflate(0.15f).contains(x, y)) return TriHit.Handle(b)
            }
        }
        for (col in 0 until Tri.COLUMNS) {
            var m = pos.colMask[col]
            while (m != 0) {
                val e = Integer.numberOfTrailingZeros(m)
                m = m and (m - 1)
                val c = Tri.cell(col, e)
                if (cellRect(c).contains(x, y)) return TriHit.Cell(c)
            }
        }
        for (pin in 0 until Tri.PINS) if (pos.pinBoard[pin] < 0 && pinRect(pin).contains(x, y)) return TriHit.Pin(pin)
        return TriHit.None
    }
}

/**
 * Projection for the small 3D view: the set turned by [yaw] around the vertical axis and
 * seen from [pitch] radians above the horizon, scaled to fit a [w] x [h] area.
 */
class TriProjection(val yaw: Float, val pitch: Float, private val w: Float, private val h: Float) {
    private val cy = cos(yaw)
    private val sy = sin(yaw)
    private val cp = cos(pitch)
    private val sp = sin(pitch)
    private var scale = 1f
    private var ox = 0f
    private var oy = 0f

    init {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (x in floatArrayOf(-3f, 3f)) for (y in floatArrayOf(-5f, 5f)) for (z in floatArrayOf(1.5f, top())) {
            val (px, py) = raw(x, y, z)
            minX = minOf(minX, px); maxX = maxOf(maxX, px)
            minY = minOf(minY, py); maxY = maxOf(maxY, py)
        }
        // Room above the top level for the pieces.
        minY -= 1.2f
        scale = minOf(w / (maxX - minX), h / (maxY - minY)) * 0.96f
        ox = w / 2 - (minX + maxX) / 2 * scale
        oy = h / 2 - (minY + maxY) / 2 * scale
    }

    private fun perspective(depth: Float): Float = 22f / (22f + depth)

    /** Screen position before scaling; y grows downwards. */
    private fun raw(x: Float, y: Float, z: Float): Pair<Float, Float> {
        val x1 = x * cy - y * sy
        val y1 = x * sy + y * cy
        val depth = y1 * cp - z * sp
        val up = y1 * sp + z * cp
        val k = perspective(depth)
        return Pair(x1 * k, -up * k)
    }

    /** Screen x, screen y and depth (larger = farther away). */
    fun project(x: Float, y: Float, z: Float): FloatArray {
        val x1 = x * cy - y * sy
        val y1 = x * sy + y * cy
        val depth = y1 * cp - z * sp
        val up = y1 * sp + z * cp
        val k = perspective(depth)
        return floatArrayOf(ox + x1 * k * scale, oy - up * k * scale, depth)
    }

    /** Size of one unit at a given depth, in pixels. */
    fun unit(depth: Float): Float = scale * perspective(depth)

    companion object {
        /** Height of one elevation step in squares. */
        const val LEVEL_HEIGHT = 0.85f

        fun top(): Float = 7 * LEVEL_HEIGHT

        /** World position of a cell's centre: x across the files, y along the ranks, z up. */
        fun world(cell: Int): FloatArray = floatArrayOf(
            Tri.cellFileOf(cell) - 2.5f,
            Tri.cellRankOf(cell) - 4.5f,
            Tri.elevationOf(cell) * LEVEL_HEIGHT
        )
    }
}
