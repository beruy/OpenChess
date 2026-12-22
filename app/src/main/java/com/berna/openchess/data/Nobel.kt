package com.berna.openchess.data

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.berna.openchess.chess.Piece
import kotlin.math.min

/** A Nobel laureate in physics. John Bardeen has two years. */
data class NobelLaureate(val id: String, val name: String, val years: List<Int>, val reason: String) {
    val yearText: String get() = years.joinToString(" and ")
}

/** Draws piece pictures while the app runs, for sets too large to ship as finished pictures. */
interface PieceComposer {
    fun compose(res: Resources, piece: Int): Bitmap
}

/**
 * The Nobel laureates series: any laureate may stand for any piece, on either side. White
 * pieces are ivory busts, Black pieces bronze. It unlocks after three wins at level 5.
 * Pictures: [NobelArt] (tools/nobel_pieces.py); the crown and plinth emblem are added here.
 */
object Nobel {
    const val PIECES_ID = "nobel"

    /** King, queen, rook, bishop, knight, super queen. */
    val ROLES = listOf(Piece.KING, Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT, Piece.AMAZON)

    val DEFAULT_WHITE = listOf("albert_einstein", "marie_curie", "niels_bohr", "richard_feynman", "max_planck", "maria_goeppert_mayer")
    val DEFAULT_BLACK = listOf("paul_dirac", "andrea_ghez", "erwin_schrodinger", "werner_heisenberg", "enrico_fermi", "donna_strickland")

    fun roleChar(type: Int): Char = when (type) {
        Piece.KING -> 'k'
        Piece.QUEEN -> 'q'
        Piece.ROOK -> 'r'
        Piece.BISHOP -> 'b'
        Piece.KNIGHT -> 'n'
        Piece.AMAZON -> 'a'
        else -> 'p'
    }

    fun parseCast(text: String?, white: Boolean): List<String> {
        val d = if (white) DEFAULT_WHITE else DEFAULT_BLACK
        val ids = text?.split(',') ?: return d
        val ok = ids.size == ROLES.size && ids.distinct().size == ids.size && ids.all { NobelLaureates.get(it) != null }
        return if (ok) ids else d
    }

    /** [cast] with [id] at [index]; if [id] already stands for another piece, the two swap. */
    fun withRole(cast: List<String>, index: Int, id: String): List<String> {
        val out = cast.toMutableList()
        val other = out.indexOf(id)
        if (other >= 0) out[other] = out[index]
        out[index] = id
        return out
    }

    /**
     * [cast] with anyone who has no picture yet replaced by laureates who have one, so the
     * board always shows someone (repeating people only while fewer than six are drawn).
     */
    fun effectiveCast(cast: List<String>): List<String> {
        val available = NobelArt.available
        if (available.isEmpty() || cast.all { NobelArt.has(it) }) return cast
        val free = available.filter { it !in cast }.toMutableList()
        var i = 0
        return cast.map { id ->
            when {
                NobelArt.has(id) -> id
                free.isNotEmpty() -> free.removeAt(0)
                else -> available[i++ % available.size]
            }
        }
    }

    fun pieceSet(white: List<String>, black: List<String>, id: String = PIECES_ID): PieceSet {
        val w = effectiveCast(white)
        val b = effectiveCast(black)
        // Stand-in pictures for code that asks for a drawable: the collector physicists.
        val physics = listOf("einstein", "curie", "tesla", "galileo", "newton", "noether")
        return PieceSet(
            id, "Nobel laureates (busts)", "ChatGPT parts, assembled by OpenChess", "GPL-3.0",
            Duel.castSide('b', physics, "atom", 'w'), Duel.castSide('b', physics, "atom", 'b'),
            NobelComposer(w, b)
        )
    }

    fun forSettings(s: AppSettings): PieceSet =
        pieceSet(s.nobelWhite, s.nobelBlack, "$PIECES_ID|${s.nobelWhite.joinToString(",")}|${s.nobelBlack.joinToString(",")}")
}

/** Puts the crown on the bust's head and the emblem on its plinth. */
class NobelComposer(private val white: List<String>, private val black: List<String>) : PieceComposer {
    override fun compose(res: Resources, piece: Int): Bitmap {
        val color = Piece.color(piece)
        val type = Piece.type(piece)
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val full = RectF(0f, 0f, SIZE.toFloat(), SIZE.toFloat())
        if (type == Piece.PAWN) {
            canvas.drawBitmap(part(res, NobelArt.pawn(color)), null, full, paint)
            return out
        }
        val cast = if (color == Piece.WHITE) white else black
        val index = Nobel.ROLES.indexOf(type)
        val bust = (if (index >= 0) NobelArt.bust(cast[index], color) else null) ?: return out
        canvas.drawBitmap(decode(res, bust.res), null, full, paint)
        // Positions below are in the 512-pixel square the parts were drawn in.
        val k = SIZE / 512f
        val role = Nobel.roleChar(type)
        if (role == 'k' || role == 'q' || role == 'a') {
            val crown = part(res, NobelArt.crown(role))
            val w = (bust.width * 0.78f).coerceIn(128f, 172f)
            val h = w * crown.height / crown.width
            val x = bust.cx - w / 2
            val y = bust.top + 30f - h
            canvas.drawBitmap(crown, null, RectF(x * k, y * k, (x + w) * k, (y + h) * k), paint)
        }
        val emblem = part(res, NobelArt.emblem(role))
        val s = min(76f / emblem.width, 54f / emblem.height)
        val ew = emblem.width * s
        val eh = emblem.height * s
        canvas.drawBitmap(emblem, null, RectF((256 - ew / 2) * k, (440 - eh / 2) * k, (256 + ew / 2) * k, (440 + eh / 2) * k), paint)
        return out
    }

    companion object {
        const val SIZE = 256
        private val parts = HashMap<Int, Bitmap>()
        private val options = BitmapFactory.Options().apply { inScaled = false }

        private fun decode(res: Resources, id: Int): Bitmap = BitmapFactory.decodeResource(res, id, options)

        /** Crowns, emblems and pawns are few and small, so they are kept once decoded. */
        private fun part(res: Resources, id: Int): Bitmap = synchronized(parts) { parts.getOrPut(id) { decode(res, id) } }
    }
}
