package com.berna.openchess.data

import androidx.compose.ui.graphics.Color
import com.berna.openchess.chess.Piece

/**
 * A set of piece pictures. Arrays are indexed by piece type - 1 (pawn, knight, bishop, rook, queen, king).
 * A set with a [composer] draws its pictures while the app runs (see ui/components/PieceBitmaps.kt);
 * its arrays then only hold stand-in pictures.
 */
class PieceSet(
    val id: String,
    val name: String,
    val author: String,
    val license: String,
    private val white: IntArray,
    private val black: IntArray,
    val composer: PieceComposer? = null
) {
    fun drawable(piece: Int): Int {
        val t = Piece.type(piece) - 1
        return if (Piece.color(piece) == Piece.WHITE) white[t] else black[t]
    }

    fun drawable(color: Int, type: Int): Int = drawable(Piece.make(color, type))

    /** A copy with other pictures for one piece type (used for the Curie/Wu swap). */
    fun replacing(newId: String, type: Int, whiteRes: Int, blackRes: Int): PieceSet {
        val w = white.copyOf().also { it[type - 1] = whiteRes }
        val b = black.copyOf().also { it[type - 1] = blackRes }
        return PieceSet(newId, name, author, license, w, b)
    }
}

enum class BoardStyle { PLAIN, BLACKBOARD, EMERALD, STOCKHOLM }

data class BoardTheme(
    val id: String,
    val name: String,
    val light: Color,
    val dark: Color,
    val lastMove: Color = Color(0x66F6F669),
    val selected: Color = Color(0x8AF6F669),
    val coordLight: Color = dark,
    val coordDark: Color = light,
    val style: BoardStyle = BoardStyle.PLAIN
)

object BoardThemes {
    val all = listOf(
        BoardTheme("wood", "Classic wood", Color(0xFFF0D9B5), Color(0xFFB58863)),
        BoardTheme("green", "Tournament green", Color(0xFFEEEED2), Color(0xFF769656)),
        BoardTheme("blue", "Ocean blue", Color(0xFFDEE3E6), Color(0xFF8CA2AD)),
        BoardTheme("marble", "Marble", Color(0xFFE9E7E2), Color(0xFFA39E96)),
        BoardTheme(
            "purple", "Lavender", Color(0xFFE8E0F2), Color(0xFF8D78B6),
            lastMove = Color(0x6687CEEB), selected = Color(0x9987CEEB)
        ),
        BoardTheme("coral", "Coral", Color(0xFFF6E8D8), Color(0xFFCB8A6E)),
        BoardTheme(
            "night", "Night", Color(0xFF8B97A6), Color(0xFF4A5666),
            lastMove = Color(0x66B8D8FF), selected = Color(0x99B8D8FF),
            coordLight = Color(0xFF2D3540), coordDark = Color(0xFFC9D3DE)
        ),
        BoardTheme(
            "blackboard", "Blackboard (physics)", Color(0xFF3F6E59), Color(0xFF26493A),
            lastMove = Color(0x55FFF4B0), selected = Color(0x88FFF4B0),
            coordLight = Color(0xCCF4F1E4), coordDark = Color(0xCCF4F1E4),
            style = BoardStyle.BLACKBOARD
        ),
        BoardTheme(
            "emerald", "Emerald and gold", Color(0xFF9BBEA8), Color(0xFF2C665A),
            lastMove = Color(0x66F2D27A), selected = Color(0x99F2D27A),
            coordLight = Color(0xFF6B5428), coordDark = Color(0xFFE9CF8E),
            style = BoardStyle.EMERALD
        ),
        // Designed for the Nobel laureates with ChatGPT: sapphire and pale blue with a navy and gold edge.
        BoardTheme(
            "stockholm", "Stockholm", Color(0xFFAAC4CD), Color(0xFF355876),
            lastMove = Color(0x66FFE29A), selected = Color(0x99FFCA58),
            coordLight = Color(0xFF163852), coordDark = Color(0xFFF6E2B2),
            style = BoardStyle.STOCKHOLM
        )
    )

    fun byId(id: String): BoardTheme = all.firstOrNull { it.id == id } ?: all[0]
}

/** A ready-made combination of board, pieces and app colours. */
data class ThemePreset(
    val id: String,
    val name: String,
    val description: String,
    val boardId: String,
    val piecesId: String,
    val accent: Color,
    val accentDark: Color
)

object ThemePresets {
    val all = listOf(
        ThemePreset("classic", "Classic", "Wooden board, classic pieces", "wood", "classic",
            Color(0xFF8B5A2B), Color(0xFFE0B784)),
        ThemePreset("tournament", "Tournament", "Club green board, Merida pieces", "green", "merida",
            Color(0xFF4F7A35), Color(0xFFA9D18E)),
        ThemePreset("ocean", "Ocean", "Cool blue board, Chessnut pieces", "blue", "chessnut",
            Color(0xFF2F6B8A), Color(0xFF8CC8E8)),
        ThemePreset("fantasy", "Fantasy", "Lavender board, Fantasy pieces", "purple", "fantasy",
            Color(0xFF6A4FA3), Color(0xFFC3B1F0)),
        ThemePreset("physics", "Physics", "Blackboard with Einstein, Curie, Newton, Galileo, Tesla and atoms",
            "blackboard", "physbust", Color(0xFF2F6F52), Color(0xFFF2D46B)),
        ThemePreset("physics-medals", "Physics medallions", "Marble board with the physicists' heads",
            "marble", "physhead", Color(0xFF7A6A4F), Color(0xFFE7CF95)),
        ThemePreset("women-physics", "Women in Physics", "Blackboard with Meitner, Wu, Rubin, Goeppert Mayer, Curie and stars",
            "blackboard", "physwbust", Color(0xFF6B4A8A), Color(0xFFD9B8F2)),
        ThemePreset("women-physics-medals", "Women in Physics medallions", "Lavender board with the physicists' heads",
            "purple", "physwhead", Color(0xFF6A4FA3), Color(0xFFC9B3F0)),
        ThemePreset("duel", "Women vs Men", "Women physicists against men physicists; you choose who is who",
            "blackboard", "duelbust", Color(0xFF8A4A6B), Color(0xFFF0B8D4)),
        ThemePreset("duel-medals", "Women vs Men medallions", "The duel with the physicists' heads on marble",
            "marble", "duelhead", Color(0xFF7A4F6A), Color(0xFFE7B9D3)),
        ThemePreset("collector-physics", "Physics collector", "Emerald board with ivory and bronze busts of the physicists",
            "emerald", "colphys", Color(0xFF2C665A), Color(0xFFE9CF8E)),
        ThemePreset("collector-women", "Women in Physics collector", "Emerald board with ivory and bronze busts of women physicists",
            "emerald", "colwomen", Color(0xFF2C665A), Color(0xFFE9CF8E)),
        ThemePreset("collector-duel", "Women vs Men collector", "The duel with ivory and bronze busts; you choose who is who",
            "emerald", "duelcbust", Color(0xFF2C665A), Color(0xFFE9CF8E)),
        ThemePreset("collector-duel-medals", "Women vs Men collector medallions", "The duel with gold-framed medallions",
            "emerald", "duelchead", Color(0xFF2C665A), Color(0xFFE9CF8E)),
        ThemePreset("nobel", "Nobel laureates", "Every Nobel laureate in physics; you choose who is who. Opens after three wins at level 5",
            "stockholm", Nobel.PIECES_ID, Color(0xFF355876), Color(0xFFF2D493))
    )

    fun byId(id: String): ThemePreset? = all.firstOrNull { it.id == id }
}

/** One row of a "Who is who" list: the piece type, the person (or object) and why. */
data class LegendEntry(val type: Int, val who: String, val about: String)

/**
 * Who is who in a physics piece set, or null for the other sets. [curieQueen] swaps
 * Chien-Shiung Wu and Marie Curie in the Women in Physics sets.
 */
fun physicsLegend(piecesId: String, curieQueen: Boolean = false): List<LegendEntry>? = when (piecesId) {
    "physbust", "physhead", "colphys", "colphyshead" -> PHYSICS_LEGEND
    "physwbust", "physwhead", "colwomen", "colwomenhead" -> if (curieQueen) WOMEN_PHYSICS_LEGEND_CURIE_QUEEN else WOMEN_PHYSICS_LEGEND
    else -> null
}

private val NOETHER = LegendEntry(
    Piece.AMAZON, "Emmy Noether",
    "Symmetry and conservation laws (Noether's theorem). The super queen, only in the Super queen game."
)
private val WU = "Chien-Shiung Wu"
private const val WU_ABOUT = "\"The First Lady of Physics\". Her experiment showed that nature can tell left from right (parity is not conserved)."
private const val CURIE = "Marie Curie"
private const val CURIE_ABOUT = "Radioactivity; the only person with Nobel prizes in two sciences."

/** Who is who in the Women in Physics sets. */
val WOMEN_PHYSICS_LEGEND = listOf(
    LegendEntry(Piece.KING, "Lise Meitner", "Explained nuclear fission."),
    LegendEntry(Piece.QUEEN, WU, WU_ABOUT),
    LegendEntry(Piece.ROOK, "Vera Rubin", "Galaxy rotation and the evidence for dark matter (the spiral galaxy)."),
    LegendEntry(Piece.BISHOP, "Maria Goeppert Mayer", "The nuclear shell model (the nested shells)."),
    LegendEntry(Piece.KNIGHT, CURIE, "$CURIE_ABOUT The glowing tube holds radium."),
    LegendEntry(Piece.PAWN, "A star marked H", "Cecilia Payne-Gaposchkin showed that stars are made mostly of hydrogen."),
    NOETHER
)

/** The same set with Marie Curie as the queen and Chien-Shiung Wu as the knight. */
val WOMEN_PHYSICS_LEGEND_CURIE_QUEEN = WOMEN_PHYSICS_LEGEND.map {
    when (it.type) {
        Piece.QUEEN -> LegendEntry(Piece.QUEEN, CURIE, CURIE_ABOUT)
        Piece.KNIGHT -> LegendEntry(Piece.KNIGHT, WU, "$WU_ABOUT The hand mirror stands for that experiment.")
        else -> it
    }
}

/** Who is who in the Physics sets. */
val PHYSICS_LEGEND = listOf(
    LegendEntry(Piece.KING, "Albert Einstein", "Relativity, E = mc²."),
    LegendEntry(Piece.QUEEN, CURIE, CURIE_ABOUT),
    LegendEntry(Piece.ROOK, "Nikola Tesla", "Alternating current (the lightning, and his Wardenclyffe Tower)."),
    LegendEntry(Piece.BISHOP, "Galileo Galilei", "The telescope, which he points along the diagonal."),
    LegendEntry(Piece.KNIGHT, "Isaac Newton", "Gravity and the laws of motion (the apple)."),
    LegendEntry(Piece.PAWN, "An atom", "Small, many, and full of potential."),
    NOETHER
)

/** Faint chalk formulas drawn on the blackboard board. */
val BLACKBOARD_FORMULAS = listOf(
    "E = mc²", "F = ma", "ΔxΔp ≥ ħ/2", "∇·E = ρ/ε₀", "PV = nRT", "λ = h/p",
    "S = k ln W", "E = hν", "F = Gm₁m₂/r²", "iħ∂ψ/∂t = Ĥψ", "∮B·dl = μ₀I", "v = λf",
    "p = mv", "W = Fd", "a² + b² = c²", "Q = mcΔT"
)
