package com.berna.openchess.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.berna.openchess.R
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import com.berna.openchess.chess.Move
import com.berna.openchess.chess.Piece
import com.berna.openchess.chess.Square
import com.berna.openchess.data.BLACKBOARD_FORMULAS
import com.berna.openchess.data.BoardStyle
import com.berna.openchess.data.BoardTheme
import com.berna.openchess.data.PieceSet
import com.berna.openchess.ui.components.PieceBitmaps
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

data class BoardArrow(val from: Int, val to: Int, val color: Color)

/**
 * The chess board: squares, highlights, coordinates, pieces, arrows and touch input.
 * Pieces can be moved by tapping (select, then tap a target) or by dragging.
 *
 * [animationKey] should change only when a new move is shown going forward; the piece of
 * [lastMove] then slides into place.
 */
@Composable
fun ChessBoard(
    board: IntArray,
    flipped: Boolean,
    theme: BoardTheme,
    pieces: PieceSet,
    modifier: Modifier = Modifier,
    selected: Int = -1,
    targets: Set<Int> = emptySet(),
    lastMove: Int = Move.NONE,
    checkSquare: Int = -1,
    arrows: List<BoardArrow> = emptyList(),
    markedSquares: Map<Int, Color> = emptyMap(),
    showCoordinates: Boolean = true,
    highlightLastMove: Boolean = true,
    showTargets: Boolean = true,
    animate: Boolean = true,
    animationKey: Int = 0,
    interactive: Boolean = true,
    canPick: (Int) -> Boolean = { false },
    onTap: (Int) -> Unit = {},
    onDragStart: (Int) -> Unit = {},
    onDrop: (from: Int, to: Int) -> Unit = { _, _ -> },
    /** With the Stockholm board: draw its night-blue frame with gold stars and laurels around the squares. */
    showFrame: Boolean = false,
    /** Set by the framed board for the board inside it, which then skips its own thin rim. */
    framed: Boolean = false
) {
    if (showFrame && theme.style == BoardStyle.STOCKHOLM) {
        BoxWithConstraints(modifier.aspectRatio(1f)) {
            Image(
                painter = painterResource(R.drawable.board_stockholm_frame),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            ChessBoard(
                board = board, flipped = flipped, theme = theme, pieces = pieces,
                modifier = Modifier.fillMaxSize().padding(maxWidth * STOCKHOLM_FRAME_INSET),
                selected = selected, targets = targets, lastMove = lastMove, checkSquare = checkSquare,
                arrows = arrows, markedSquares = markedSquares, showCoordinates = showCoordinates,
                highlightLastMove = highlightLastMove, showTargets = showTargets, animate = animate,
                animationKey = animationKey, interactive = interactive, canPick = canPick, onTap = onTap,
                onDragStart = onDragStart, onDrop = onDrop, showFrame = false, framed = true
            )
        }
        return
    }
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val density = LocalDensity.current
        val boardPx = constraints.maxWidth.toFloat()
        val sqPx = boardPx / 8f
        val sqDp = with(density) { sqPx.toDp() }

        val currentCanPick by rememberUpdatedState(canPick)
        val currentOnTap by rememberUpdatedState(onTap)
        val currentOnDragStart by rememberUpdatedState(onDragStart)
        val currentOnDrop by rememberUpdatedState(onDrop)

        var dragFrom by remember { mutableIntStateOf(-1) }
        var dragPos by remember { mutableStateOf(Offset.Zero) }
        var droppedKey by remember { mutableIntStateOf(-1) }

        val progress = remember { Animatable(1f) }
        LaunchedEffect(animationKey) {
            val key = if (lastMove == Move.NONE) -2 else Move.from(lastMove) * 64 + Move.to(lastMove)
            if (animate && lastMove != Move.NONE && key != droppedKey) {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(170))
            } else {
                progress.snapTo(1f)
            }
            droppedKey = -1
        }

        fun squareTopLeft(sq: Int): Offset {
            val f = Square.file(sq)
            val r = Square.rank(sq)
            val x = if (flipped) 7 - f else f
            val y = if (flipped) r else 7 - r
            return Offset(x * sqPx, y * sqPx)
        }

        fun squareAt(p: Offset): Int {
            val x = (p.x / sqPx).toInt()
            val y = (p.y / sqPx).toInt()
            if (x !in 0..7 || y !in 0..7 || p.x < 0 || p.y < 0) return -1
            val f = if (flipped) 7 - x else x
            val r = if (flipped) y else 7 - y
            return Square.of(f, r)
        }

        val textMeasurer = rememberTextMeasurer()
        val resources = LocalContext.current.resources
        val bitmaps = remember(pieces.id) {
            HashMap<Int, ImageBitmap>().apply {
                for (c in 0..1) for (t in 1..7) {
                    put(Piece.make(c, t), PieceBitmaps.get(resources, pieces, Piece.make(c, t)))
                }
            }
        }

        // Squares and markings.
        Canvas(Modifier.fillMaxSize()) {
            drawSquares(theme, flipped, sqPx, framed)
            if (theme.style == BoardStyle.BLACKBOARD) drawChalk(textMeasurer, flipped, sqPx)
            if (highlightLastMove && lastMove != Move.NONE) {
                drawRect(theme.lastMove, squareTopLeft(Move.from(lastMove)), Size(sqPx, sqPx))
                drawRect(theme.lastMove, squareTopLeft(Move.to(lastMove)), Size(sqPx, sqPx))
            }
            for ((sq, c) in markedSquares) drawRect(c, squareTopLeft(sq), Size(sqPx, sqPx))
            if (selected >= 0) drawRect(theme.selected, squareTopLeft(selected), Size(sqPx, sqPx))
            if (checkSquare >= 0) {
                val tl = squareTopLeft(checkSquare)
                val c = Offset(tl.x + sqPx / 2, tl.y + sqPx / 2)
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF2A1A), Color(0xAAE0281A), Color(0x00E0281A)),
                        center = c, radius = sqPx * 0.62f
                    ),
                    radius = sqPx * 0.62f, center = c
                )
            }
            if (showCoordinates) drawCoordinates(textMeasurer, theme, flipped, sqPx)
        }

        // Pieces.
        val animFrom = if (lastMove != Move.NONE) Move.from(lastMove) else -1
        val animTo = if (lastMove != Move.NONE) Move.to(lastMove) else -1
        val castleRook = castlingRookMove(lastMove)
        for (sq in 0 until 64) {
            val p = board[sq]
            if (p == Piece.EMPTY || sq == dragFrom) continue
            val bmp = bitmaps[p] ?: continue
            val target = squareTopLeft(sq)
            val start: Offset? = when {
                sq == animTo -> squareTopLeft(animFrom)
                castleRook != null && sq == castleRook.second -> squareTopLeft(castleRook.first)
                else -> null
            }
            key(sq) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier
                        .size(sqDp)
                        .offset {
                            val t = progress.value
                            val pos = if (start != null && t < 1f) start + (target - start) * t else target
                            IntOffset(pos.x.roundToInt(), pos.y.roundToInt())
                        }
                )
            }
        }

        // Legal move targets (drawn over pieces so captures show a ring).
        if (showTargets && targets.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                for (t in targets) {
                    val tl = squareTopLeft(t)
                    val c = Offset(tl.x + sqPx / 2, tl.y + sqPx / 2)
                    if (board[t] != Piece.EMPTY) {
                        drawCircle(Color(0x55000000), radius = sqPx * 0.46f, center = c, style = Stroke(sqPx * 0.08f))
                    } else {
                        drawCircle(Color(0x40000000), radius = sqPx * 0.15f, center = c)
                    }
                }
            }
        }

        // Arrows.
        if (arrows.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                for (a in arrows) drawArrow(squareTopLeft(a.from), squareTopLeft(a.to), sqPx, a.color)
            }
        }

        // Dragged piece follows the finger, slightly larger.
        val dragged = if (dragFrom >= 0) bitmaps[board[dragFrom]] else null
        if (dragged != null) {
            val bmp: ImageBitmap = dragged
            Image(
                bitmap = bmp,
                contentDescription = null,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(sqDp)
                    .offset { IntOffset((dragPos.x - sqPx / 2).roundToInt(), (dragPos.y - sqPx * 0.62f).roundToInt()) }
                    .graphicsLayer { scaleX = 1.22f; scaleY = 1.22f }
            )
        }

        // Touch input.
        if (interactive) Box(
            Modifier
                .fillMaxSize()
                .pointerInput(flipped, sqPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val fromSq = squareAt(down.position)
                        val pickable = fromSq >= 0 && currentCanPick(fromSq)
                        var dragging = false
                        var endPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            endPos = change.position
                            if (!change.pressed) break
                            if (pickable) {
                                if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    dragging = true
                                    dragFrom = fromSq
                                    dragPos = change.position
                                    currentOnDragStart(fromSq)
                                }
                                if (dragging) {
                                    dragPos = change.position
                                    change.consume()
                                }
                            }
                        }
                        val toSq = squareAt(endPos)
                        if (dragging) {
                            dragFrom = -1
                            if (toSq >= 0 && toSq != fromSq) {
                                droppedKey = fromSq * 64 + toSq
                                currentOnDrop(fromSq, toSq)
                            }
                        } else if (fromSq >= 0 && toSq == fromSq) {
                            currentOnTap(fromSq)
                        }
                    }
                }
        )
    }
}

/** For a castling move, the rook's (from, to) squares; null otherwise. */
private fun castlingRookMove(m: Int): Pair<Int, Int>? {
    if (m == Move.NONE || Move.flags(m) and Move.CASTLE == 0) return null
    val from = Move.from(m)
    val to = Move.to(m)
    return if (to > from) (from + 3) to (from + 1) else (from - 4) to (from - 1)
}

private fun DrawScope.drawSquares(theme: BoardTheme, flipped: Boolean, sq: Float, framed: Boolean = false) {
    if (theme.style == BoardStyle.EMERALD) {
        drawEmerald(sq)
        return
    }
    drawRect(theme.dark)
    for (y in 0 until 8) for (x in 0 until 8) {
        if ((x + y) % 2 == 0) drawRect(theme.light, Offset(x * sq, y * sq), Size(sq, sq))
    }
    if (theme.style == BoardStyle.BLACKBOARD) {
        // Chalk dust: a soft light wash near the top and a darker frame.
        drawRect(Brush.verticalGradient(listOf(Color(0x18FFFFFF), Color(0x00FFFFFF), Color(0x14000000))))
    }
    if (theme.style == BoardStyle.STOCKHOLM && !framed) {
        // Night-blue rim with a thin gold line inside, after the Stockholm frame.
        val rim = sq * 0.05f
        drawRect(Color(0xFF03112C), Offset(rim / 2, rim / 2), Size(size.width - rim, size.height - rim), style = Stroke(rim))
        val g = sq * 0.018f
        drawRect(Color(0xFFF2D493), Offset(rim + g / 2, rim + g / 2), Size(size.width - 2 * rim - g, size.height - 2 * rim - g), style = Stroke(g))
    }
}

private fun DrawScope.drawChalk(tm: androidx.compose.ui.text.TextMeasurer, flipped: Boolean, sq: Float) {
    val style = TextStyle(color = Color(0x2EF4F1E4), fontSize = (sq * 0.15f / density).sp, fontWeight = FontWeight.Medium)
    var i = 0
    for (r in 0 until 8) for (f in 0 until 8) {
        if ((f * 3 + r * 5) % 7 != 0) continue
        val formula = BLACKBOARD_FORMULAS[i++ % BLACKBOARD_FORMULAS.size]
        val x = (if (flipped) 7 - f else f) * sq
        val y = (if (flipped) r else 7 - r) * sq
        val layout = tm.measure(formula, style)
        val w = layout.size.width.toFloat().coerceAtMost(sq * 0.95f)
        val px = x + (sq - w) / 2
        val py = y + sq * 0.72f
        rotate(-8f + (i % 3) * 6f, Offset(x + sq / 2, py)) {
            drawText(layout, topLeft = Offset(px, py))
        }
    }
}

private fun DrawScope.drawCoordinates(
    tm: androidx.compose.ui.text.TextMeasurer, theme: BoardTheme, flipped: Boolean, sq: Float
) {
    val size = (sq * 0.16f / density).sp
    for (i in 0 until 8) {
        // Files along the bottom edge.
        val file = if (flipped) 7 - i else i
        val fileOnLight = (i + 7) % 2 == 0
        val fl = tm.measure(
            ('a' + file).toString(),
            TextStyle(color = if (fileOnLight) theme.coordLight else theme.coordDark, fontSize = size, fontWeight = FontWeight.Bold)
        )
        drawText(fl, topLeft = Offset((i + 1) * sq - fl.size.width - sq * 0.05f, 8 * sq - fl.size.height - sq * 0.01f))
        // Ranks along the left edge.
        val rank = if (flipped) i else 7 - i
        val rankOnLight = (i % 2) == 0
        val rl = tm.measure(
            ('1' + rank).toString(),
            TextStyle(color = if (rankOnLight) theme.coordLight else theme.coordDark, fontSize = size, fontWeight = FontWeight.Bold)
        )
        drawText(rl, topLeft = Offset(sq * 0.05f, i * sq + sq * 0.02f))
    }
}

private fun DrawScope.drawArrow(fromTl: Offset, toTl: Offset, sq: Float, color: Color) {
    val a = Offset(fromTl.x + sq / 2, fromTl.y + sq / 2)
    val b = Offset(toTl.x + sq / 2, toTl.y + sq / 2)
    val angle = atan2(b.y - a.y, b.x - a.x)
    val len = hypot(b.x - a.x, b.y - a.y)
    if (len < 1f) return
    val head = sq * 0.42f
    val shaftEnd = Offset(b.x - cos(angle) * head * 0.9f, b.y - sin(angle) * head * 0.9f)
    drawLine(color, a, shaftEnd, strokeWidth = sq * 0.17f, cap = StrokeCap.Round)
    val left = Offset(b.x - cos(angle - 0.5f) * head, b.y - sin(angle - 0.5f) * head)
    val right = Offset(b.x - cos(angle + 0.5f) * head, b.y - sin(angle + 0.5f) * head)
    val path = Path().apply {
        moveTo(b.x, b.y); lineTo(left.x, left.y); lineTo(right.x, right.y); close()
    }
    drawPath(path, color)
}

/** The Stockholm frame image is 2448 pixels wide; the squares start 200 pixels in. */
private const val STOCKHOLM_FRAME_INSET = 200f / 2448f

/** Emerald squares, each with a soft diagonal sheen, a dark vignette and a thin gold frame. */
private val EMERALD_LIGHT = listOf(Color(0xFFA6C8B2), Color(0xFF8FB49F))
private val EMERALD_DARK = listOf(Color(0xFF357364), Color(0xFF23584D))
private val GOLD_LINE = listOf(Color(0xFF96703C), Color(0xFFFFE2A0), Color(0xFFAA763E), Color(0xFFEFCF8A), Color(0xFF916938))

private fun DrawScope.drawEmerald(sq: Float) {
    for (y in 0 until 8) for (x in 0 until 8) {
        val tl = Offset(x * sq, y * sq)
        val colors = if ((x + y) % 2 == 0) EMERALD_LIGHT else EMERALD_DARK
        drawRect(Brush.linearGradient(colors, start = tl, end = tl + Offset(sq * 0.74f, sq)), tl, Size(sq, sq))
    }
    drawRect(
        Brush.radialGradient(
            0.53f to Color(0x00001410), 1f to Color(0x30001410),
            center = Offset(size.width / 2, size.height / 2), radius = size.minDimension * 0.72f
        )
    )
    val w = sq * 0.035f
    drawRect(
        Brush.linearGradient(GOLD_LINE, start = Offset.Zero, end = Offset(size.width, size.height * 0.6f)),
        Offset(w / 2, w / 2), Size(size.width - w, size.height - w), style = Stroke(w)
    )
}
