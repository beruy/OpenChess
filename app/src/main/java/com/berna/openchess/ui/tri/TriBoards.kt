package com.berna.openchess.ui.tri

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.BoardTheme
import com.berna.openchess.data.PieceSet
import com.berna.openchess.tri.Tri
import com.berna.openchess.tri.TriHit
import com.berna.openchess.tri.TriLayout
import com.berna.openchess.tri.TriPiece
import com.berna.openchess.tri.TriPosition
import com.berna.openchess.tri.TriProjection
import com.berna.openchess.tri.URect
import kotlin.math.PI

/** What both views highlight. */
data class TriMarks(
    val selected: Int = -1,
    val targets: Set<Int> = emptySet(),
    val selectedBoard: Int = -1,
    val boardTargets: Set<Int> = emptySet(),
    val lastFrom: Int = -1,
    val lastTo: Int = -1,
    val lastPinFrom: Int = -1,
    val lastPinTo: Int = -1,
    val checkCell: Int = -1,
    val movableBoards: Set<Int> = emptySet()
)

@Composable
fun rememberPieceBitmaps(pieces: PieceSet): Map<Int, ImageBitmap> {
    val resources = LocalContext.current.resources
    return remember(pieces.id) {
        HashMap<Int, ImageBitmap>().apply {
            for (c in 0..1) for (t in 1..6) put(Piece.make(c, t), ImageBitmap.imageResource(resources, pieces.drawable(Piece.make(c, t))))
        }
    }
}

private fun abTint(c: Color): Color = lerp(c, Color(0xFF7FA6C9), 0.22f)

private fun squareColor(theme: BoardTheme, cell: Int): Color {
    val light = (Tri.cellFileOf(cell) + Tri.cellRankOf(cell)) % 2 == 1
    val base = if (light) theme.light else theme.dark
    return if (Tri.isMainElevation(Tri.elevationOf(cell))) base else abTint(base)
}

private fun DrawScope.drawPiece(bmp: ImageBitmap, x: Float, y: Float, size: Float) {
    drawImage(
        bmp,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(bmp.width, bmp.height),
        dstOffset = IntOffset(x.toInt(), y.toInt()),
        dstSize = IntSize(size.toInt(), size.toInt()),
        filterQuality = FilterQuality.High
    )
}

/**
 * The three levels drawn flat, side by side (or stacked), each with its attack boards.
 * Tap a piece, then a highlighted square. Tap the handle under or over an attack board
 * to pick the board up, then tap a highlighted empty pin.
 */
@Composable
fun TriLevelsBoard(
    position: TriPosition,
    marks: TriMarks,
    theme: BoardTheme,
    pieces: PieceSet,
    flipped: Boolean,
    wide: Boolean,
    showCoordinates: Boolean,
    modifier: Modifier = Modifier,
    onCell: (Int) -> Unit = {},
    onHandle: (Int) -> Unit = {},
    onPin: (Int) -> Unit = {}
) {
    val layout = remember(wide, flipped) { TriLayout(wide, flipped) }
    val bitmaps = rememberPieceBitmaps(pieces)
    val tm = rememberTextMeasurer()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHighest
    val currentPos by rememberUpdatedState(position)
    val currentOnCell by rememberUpdatedState(onCell)
    val currentOnHandle by rememberUpdatedState(onHandle)
    val currentOnPin by rememberUpdatedState(onPin)

    BoxWithConstraints(modifier) {
        val unit = minOf(constraints.maxWidth / layout.width, constraints.maxHeight / layout.height)
        val ox = (constraints.maxWidth - layout.width * unit) / 2
        val oy = (constraints.maxHeight - layout.height * unit) / 2

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(layout, unit) {
                    detectTapGestures { p ->
                        when (val h = layout.hit((p.x - ox) / unit, (p.y - oy) / unit, currentPos)) {
                            is TriHit.Cell -> currentOnCell(h.cell)
                            is TriHit.Handle -> currentOnHandle(h.board)
                            is TriHit.Pin -> currentOnPin(h.pin)
                            TriHit.None -> currentOnPin(-1)
                        }
                    }
                }
        ) {
            fun px(r: URect) = Pair(Offset(ox + r.x * unit, oy + r.y * unit), Size(r.w * unit, r.h * unit))
            val labelStyle = TextStyle(color = onVariant, fontSize = (unit * 0.24f / density).sp, fontWeight = FontWeight.SemiBold)
            val smallStyle = TextStyle(fontSize = (unit * 0.15f / density).sp, fontWeight = FontWeight.Bold)

            // Main boards: frame, title and squares.
            for (e in intArrayOf(Tri.W, Tri.N, Tri.B)) {
                val (o, s) = px(layout.mainRect(e).inflate(0.07f))
                drawRoundRect(lerp(theme.dark, Color.Black, 0.45f), o, s, CornerRadius(unit * 0.08f))
                val (cx, cy) = layout.titleAnchor(e)
                val title = "${Tri.levelName(e, 0)} · ${Tri.LEVEL_TITLES[e]}"
                val t = tm.measure(title, labelStyle)
                drawText(t, topLeft = Offset(ox + cx * unit - t.size.width / 2, oy + cy * unit - t.size.height / 2))
                val lo = Tri.mainLowRank(e)
                for (r in lo..lo + 3) for (f in 1..4) drawCell(layout, Tri.cell(Tri.column(f, r), e), theme, unit, ox, oy)
            }

            // Pins: empty slots, attack boards, handles.
            for (pin in 0 until Tri.PINS) {
                val b = position.pinBoard[pin]
                val (o, s) = px(layout.pinRect(pin))
                if (b < 0) {
                    val target = pin in marks.boardTargets
                    if (target) drawRoundRect(primary.copy(alpha = 0.22f), o, s, CornerRadius(unit * 0.12f))
                    drawRoundRect(
                        if (target) primary else onVariant.copy(alpha = 0.35f), o, s, CornerRadius(unit * 0.12f),
                        style = Stroke(width = unit * (if (target) 0.05f else 0.025f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(unit * 0.12f, unit * 0.08f)))
                    )
                    val t = tm.measure(Tri.pinName(pin), labelStyle.copy(color = if (target) primary else onVariant.copy(alpha = 0.5f)))
                    drawText(t, topLeft = Offset(o.x + (s.width - t.size.width) / 2, o.y + (s.height - t.size.height) / 2))
                    if (pin == marks.lastPinFrom) {
                        drawRoundRect(theme.lastMove, o, s, CornerRadius(unit * 0.12f))
                    }
                    continue
                }
                // Board frame with a small shadow: it stands one step above its level.
                val (fo, fs) = px(layout.pinRect(pin).inflate(0.07f))
                drawRoundRect(Color.Black.copy(alpha = 0.25f), fo + Offset(unit * 0.06f, unit * 0.08f), fs, CornerRadius(unit * 0.1f))
                val frame = if (b == marks.selectedBoard) primary else lerp(abTint(theme.dark), Color.Black, 0.4f)
                drawRoundRect(frame, fo, fs, CornerRadius(unit * 0.1f))
                for (c in Tri.pinCells(pin)) drawCell(layout, c, theme, unit, ox, oy)
                if (pin == marks.lastPinTo) drawRoundRect(theme.lastMove, o, s)
                if (position.rules.movableBoards) {
                    val (ho, hs) = px(layout.handleRect(pin))
                    val movable = b in marks.movableBoards
                    val selected = b == marks.selectedBoard
                    drawRoundRect(
                        when {
                            selected -> primary
                            movable -> surfaceHigh
                            else -> surfaceHigh.copy(alpha = 0.5f)
                        },
                        ho, hs, CornerRadius(hs.height / 2)
                    )
                    if (movable && !selected) drawRoundRect(primary, ho, hs, CornerRadius(hs.height / 2), style = Stroke(unit * 0.03f))
                    // Owner dot, then the pin name.
                    val owner = Tri.BOARD_OWNER[b]
                    val dotR = hs.height * 0.22f
                    val dot = Offset(ho.x + hs.height * 0.45f, ho.y + hs.height / 2)
                    drawCircle(if (owner == Piece.WHITE) Color.White else Color(0xFF222222), dotR, dot)
                    drawCircle(Color.Gray, dotR, dot, style = Stroke(unit * 0.015f))
                    val t = tm.measure(
                        Tri.pinName(pin) + if (movable) " ↕" else "",
                        labelStyle.copy(color = if (selected) onPrimary else if (movable) onSurface else onVariant, fontSize = (unit * 0.2f / density).sp)
                    )
                    drawText(t, topLeft = Offset(ho.x + hs.height * 0.8f, ho.y + (hs.height - t.size.height) / 2))
                }
            }

            // Highlights.
            fun cellBox(c: Int) = px(layout.cellRect(c))
            for (c in intArrayOf(marks.lastFrom, marks.lastTo)) if (c >= 0 && position.exists(c)) {
                val (o, s) = cellBox(c)
                drawRect(theme.lastMove, o, s)
            }
            if (marks.selected >= 0) {
                val (o, s) = cellBox(marks.selected)
                drawRect(theme.selected, o, s)
            }
            if (marks.checkCell >= 0) {
                val (o, s) = cellBox(marks.checkCell)
                drawCircle(Color(0xAAE53935), s.width * 0.48f, o + Offset(s.width / 2, s.height / 2))
            }

            // Pieces.
            for (col in 0 until Tri.COLUMNS) {
                var m = position.colMask[col]
                while (m != 0) {
                    val e = Integer.numberOfTrailingZeros(m)
                    m = m and (m - 1)
                    val c = Tri.cell(col, e)
                    val p = position.board[c]
                    if (p == 0) continue
                    val bmp = bitmaps[TriPiece.plain(p)] ?: continue
                    val (o, s) = cellBox(c)
                    drawPiece(bmp, o.x + s.width * 0.04f, o.y + s.height * 0.04f, s.width * 0.92f)
                }
            }

            // Move targets.
            for (c in marks.targets) {
                val (o, s) = cellBox(c)
                val centre = o + Offset(s.width / 2, s.height / 2)
                if (position.board[c] != 0) drawCircle(Color(0x66000000), s.width * 0.44f, centre, style = Stroke(s.width * 0.08f))
                else drawCircle(Color(0x55000000), s.width * 0.15f, centre)
            }

            if (showCoordinates) {
                for (col in 0 until Tri.COLUMNS) {
                    var m = position.colMask[col]
                    while (m != 0) {
                        val e = Integer.numberOfTrailingZeros(m)
                        m = m and (m - 1)
                        val c = Tri.cell(col, e)
                        val light = (Tri.cellFileOf(c) + Tri.cellRankOf(c)) % 2 == 1
                        val name = "${Tri.FILE_CHARS[Tri.fileOf(col)]}${Tri.rankOf(col)}"
                        val t = tm.measure(name, smallStyle.copy(color = if (light) theme.coordLight else theme.coordDark))
                        val (o, _) = cellBox(c)
                        drawText(t, topLeft = Offset(o.x + unit * 0.04f, o.y + unit * 0.02f))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawCell(layout: TriLayout, cell: Int, theme: BoardTheme, unit: Float, ox: Float, oy: Float) {
    val r = layout.cellRect(cell)
    drawRect(squareColor(theme, cell), Offset(ox + r.x * unit, oy + r.y * unit), Size(r.w * unit + 0.5f, r.h * unit + 0.5f))
}

/**
 * A small view of the whole set in 3D. Drag sideways to turn it, up and down to tilt it.
 */
@Composable
fun Tri3DView(
    position: TriPosition,
    marks: TriMarks,
    theme: BoardTheme,
    pieces: PieceSet,
    flipped: Boolean,
    modifier: Modifier = Modifier,
    /** Start seen from the side, ranks running left to right (for a wide, low view). */
    sideways: Boolean = false
) {
    val bitmaps = rememberPieceBitmaps(pieces)
    val startYaw = (if (sideways) -PI.toFloat() / 2 + 0.35f else 0.45f) + if (flipped) PI.toFloat() else 0f
    var yaw by remember(flipped, sideways) { mutableFloatStateOf(startYaw) }
    var pitch by remember(sideways) { mutableFloatStateOf(if (sideways) 0.5f else 0.62f) }
    val outline = MaterialTheme.colorScheme.outline

    Canvas(
        modifier.pointerInput(Unit) {
            detectDragGestures { change, drag ->
                change.consume()
                yaw -= drag.x * 0.008f
                pitch = (pitch + drag.y * 0.006f).coerceIn(0.18f, 1.45f)
            }
        }
    ) {
        val proj = TriProjection(yaw, pitch, size.width, size.height)
        // Collect squares and pieces, then draw from the back to the front.
        val items = ArrayList<Pair<Float, () -> Unit>>()
        for (col in 0 until Tri.COLUMNS) {
            var m = position.colMask[col]
            while (m != 0) {
                val e = Integer.numberOfTrailingZeros(m)
                m = m and (m - 1)
                val c = Tri.cell(col, e)
                val w = TriProjection.world(c)
                val corners = arrayOf(
                    proj.project(w[0] - 0.5f, w[1] - 0.5f, w[2]),
                    proj.project(w[0] + 0.5f, w[1] - 0.5f, w[2]),
                    proj.project(w[0] + 0.5f, w[1] + 0.5f, w[2]),
                    proj.project(w[0] - 0.5f, w[1] + 0.5f, w[2])
                )
                val depth = (corners[0][2] + corners[1][2] + corners[2][2] + corners[3][2]) / 4
                var color = squareColor(theme, c)
                if (c == marks.lastFrom || c == marks.lastTo) color = lerp(color, theme.lastMove.copy(alpha = 1f), 0.45f)
                if (c == marks.selected) color = lerp(color, theme.selected.copy(alpha = 1f), 0.6f)
                if (c == marks.checkCell) color = lerp(color, Color(0xFFE53935), 0.6f)
                if (c in marks.targets) color = lerp(color, Color(0xFF2E7D32), 0.35f)
                val fill = color.copy(alpha = 0.86f)
                val square: () -> Unit = {
                    val path = Path().apply {
                        moveTo(corners[0][0], corners[0][1])
                        for (i in 1..3) lineTo(corners[i][0], corners[i][1])
                        close()
                    }
                    drawPath(path, fill)
                    drawPath(path, Color.Black.copy(alpha = 0.18f), style = Stroke(1f))
                }
                items.add(Pair(depth, square))
                val p = position.board[c]
                if (p != 0) {
                    val bmp = bitmaps[TriPiece.plain(p)]
                    if (bmp != null) {
                        val base = proj.project(w[0], w[1], w[2])
                        val s = proj.unit(base[2]) * 0.95f
                        val piece: () -> Unit = { drawPiece(bmp, base[0] - s / 2, base[1] - s * 0.86f, s) }
                        items.add(Pair(base[2] - 0.02f, piece))
                    }
                }
            }
        }
        // Posts holding the attack boards.
        for (b in 0 until Tri.BOARDS) {
            val pin = position.abPin[b]
            if (pin < 0) continue
            val cells = Tri.pinCells(pin)
            val inner = TriProjection.world(cells[if (Tri.pinIsRear(pin)) 3 else 1])
            val top = proj.project(inner[0], inner[1], inner[2])
            val bottom = proj.project(inner[0], inner[1], inner[2] - TriProjection.LEVEL_HEIGHT)
            val post: () -> Unit = {
                drawLine(outline, Offset(top[0], top[1]), Offset(bottom[0], bottom[1]), strokeWidth = proj.unit(top[2]) * 0.06f)
            }
            items.add(Pair(maxOf(top[2], bottom[2]) + 0.01f, post))
        }
        items.sortByDescending { it.first }
        for ((_, draw) in items) draw()
    }
}
