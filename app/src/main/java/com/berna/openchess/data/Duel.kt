package com.berna.openchess.data

import com.berna.openchess.R
import com.berna.openchess.chess.Piece

data class DuelPerson(val id: String, val name: String, val woman: Boolean, val about: String)

/**
 * "Physicists' duel": women physicists on one side, men physicists on the other. The player
 * chooses which colour the women play and who stands for each piece on each side.
 * Pictures come from [DuelArt] (drawn by tools/duel_physicists.py) for the styles 'b' (busts)
 * and 'h' (heads), and from [CollectorArt] (tools/collector_pieces.py) for the collector
 * styles 'c' (busts) and 'm' (medallions).
 */
object Duel {
    val people = listOf(
        DuelPerson("meitner", "Lise Meitner", true, "Explained nuclear fission."),
        DuelPerson("wu", "Chien-Shiung Wu", true, "Showed that nature can tell left from right (the hand mirror: parity)."),
        DuelPerson("rubin", "Vera Rubin", true, "Galaxy rotation and the evidence for dark matter (the spiral galaxy)."),
        DuelPerson("goeppert", "Maria Goeppert Mayer", true, "The nuclear shell model (the nested shells)."),
        DuelPerson("curie", "Marie Curie", true, "Radioactivity; Nobel prizes in physics and chemistry (the radium tube)."),
        DuelPerson("noether", "Emmy Noether", true, "Symmetry and conservation laws (Noether's theorem)."),
        DuelPerson("bellburnell", "Jocelyn Bell Burnell", true, "Discovered the first radio pulsars (the radio waves)."),
        DuelPerson("einstein", "Albert Einstein", false, "Relativity, E = mc²."),
        DuelPerson("newton", "Isaac Newton", false, "Gravity and the laws of motion (the apple)."),
        DuelPerson("galileo", "Galileo Galilei", false, "The telescope and the study of motion."),
        DuelPerson("tesla", "Nikola Tesla", false, "Alternating current (the lightning)."),
        DuelPerson("bohr", "Niels Bohr", false, "The model of the atom (the orbits)."),
        DuelPerson("maxwell", "James Clerk Maxwell", false, "The equations of electromagnetism (the wave).")
    )
    private val byId = people.associateBy { it.id }

    val women: List<DuelPerson> get() = people.filter { it.woman }
    val men: List<DuelPerson> get() = people.filter { !it.woman }

    /** Pieces chosen per side, in this order. Pawns are not people: stars (women) and atoms (men). */
    val ROLES = listOf(Piece.KING, Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT, Piece.AMAZON)

    val DEFAULT_WOMEN = listOf("meitner", "wu", "rubin", "goeppert", "curie", "noether")
    val DEFAULT_MEN = listOf("einstein", "maxwell", "tesla", "galileo", "newton", "bohr")

    fun person(id: String): DuelPerson = byId[id] ?: people.first()

    /** The picture style of a duel piece set: 'b', 'h', 'c' or 'm'. */
    fun styleOf(piecesId: String): Char = when (piecesId) {
        "duelhead" -> 'h'
        "duelcbust" -> 'c'
        "duelchead" -> 'm'
        else -> 'b'
    }

    private fun isCollector(style: Char) = style == 'c' || style == 'm'

    /** Only the collector pictures include Jocelyn Bell Burnell. */
    fun hasArt(style: Char, personId: String): Boolean = isCollector(style) || personId != "bellburnell"

    /** People who can be chosen in [style]. */
    fun pool(women: Boolean, style: Char): List<DuelPerson> =
        people.filter { it.woman == women && hasArt(style, it.id) }

    /** [cast] with anyone who has no picture in [style] replaced by someone free who has. */
    fun effectiveCast(cast: List<String>, style: Char, women: Boolean): List<String> {
        if (cast.all { hasArt(style, it) }) return cast
        val free = pool(women, style).map { it.id }.filter { it !in cast }.toMutableList()
        return cast.map { if (hasArt(style, it)) it else free.removeAt(0) }
    }

    private fun roleChar(type: Int): Char = when (type) {
        Piece.KING -> 'k'
        Piece.QUEEN -> 'q'
        Piece.ROOK -> 'r'
        Piece.BISHOP -> 'b'
        Piece.KNIGHT -> 'n'
        else -> 'a'
    }

    /** Reads a stored cast ("meitner,wu,…"); anything invalid gives [default]. */
    fun parseCast(text: String?, women: Boolean): List<String> {
        val default = if (women) DEFAULT_WOMEN else DEFAULT_MEN
        val ids = text?.split(',')?.map { it.trim() } ?: return default
        val ok = ids.size == ROLES.size && ids.distinct().size == ids.size &&
            ids.all { byId[it]?.woman == women }
        return if (ok) ids else default
    }

    /** Puts [personId] on role [index]; whoever had that person before takes the old one's place. */
    fun withRole(cast: List<String>, index: Int, personId: String): List<String> {
        val out = cast.toMutableList()
        val previous = out.indexOf(personId)
        if (previous >= 0) out[previous] = out[index]
        out[index] = personId
        return out
    }

    /** [style] 'b' busts, 'h' heads, 'c' collector busts or 'm' collector medallions. */
    fun pieceSet(
        id: String,
        name: String,
        style: Char,
        womenWhite: Boolean,
        women: List<String>,
        men: List<String>
    ): PieceSet {
        fun side(color: Int): IntArray {
            val isWomen = (color == Piece.WHITE) == womenWhite
            val cast = effectiveCast(if (isWomen) women else men, style, isWomen)
            val c = if (color == Piece.WHITE) 'w' else 'b'
            if (isCollector(style)) {
                val st = if (style == 'c') 'b' else 'h'
                return castSide(st, cast, if (isWomen) "star" else "atom", c)
            }
            val pawn = when {
                isWomen && style == 'b' -> if (c == 'w') R.drawable.piece_physwbust_wp else R.drawable.piece_physwbust_bp
                isWomen -> if (c == 'w') R.drawable.piece_physwhead_wp else R.drawable.piece_physwhead_bp
                style == 'b' -> if (c == 'w') R.drawable.piece_physbust_wp else R.drawable.piece_physbust_bp
                else -> if (c == 'w') R.drawable.piece_physhead_wp else R.drawable.piece_physhead_bp
            }
            // Array order: pawn, knight, bishop, rook, queen, king, super queen.
            return IntArray(7) { i ->
                val type = i + 1
                if (type == Piece.PAWN) pawn
                else DuelArt.drawable(style, cast[ROLES.indexOf(type)], roleChar(type), c)
            }
        }
        return PieceSet(id, name, "OpenChess", "GPL-3.0", side(Piece.WHITE), side(Piece.BLACK))
    }

    /**
     * One colour of a collector set: [cast] in role order (king, queen, rook, bishop, knight,
     * super queen) and [pawn] "star" or "atom". [style] 'b' busts or 'h' medallions.
     */
    fun castSide(style: Char, cast: List<String>, pawn: String, c: Char): IntArray =
        // Array order: pawn, knight, bishop, rook, queen, king, super queen.
        IntArray(7) { i ->
            val type = i + 1
            if (type == Piece.PAWN) CollectorArt.drawable(style, pawn, 'p', c)
            else CollectorArt.drawable(style, cast[ROLES.indexOf(type)], roleChar(type), c)
        }

    /** A collector set with the same people on both sides. */
    fun collectorSet(id: String, name: String, style: Char, cast: List<String>, pawn: String): PieceSet =
        PieceSet(id, name, "ChatGPT parts, assembled by OpenChess", "GPL-3.0",
            castSide(style, cast, pawn, 'w'), castSide(style, cast, pawn, 'b'))

    fun forSettings(s: AppSettings): PieceSet {
        val style = styleOf(s.piecesId)
        val key = "${s.piecesId}|${s.duelWomenWhite}|${s.duelWomen.joinToString(",")}|${s.duelMen.joinToString(",")}"
        return pieceSet(key, PieceSets.byId(s.piecesId).name, style, s.duelWomenWhite, s.duelWomen, s.duelMen)
    }
}
