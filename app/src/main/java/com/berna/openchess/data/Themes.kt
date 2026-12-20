package com.berna.openchess.data

import androidx.compose.ui.graphics.Color
import com.berna.openchess.chess.Piece

/** A set of piece pictures. Arrays are indexed by piece type - 1 (pawn, knight, bishop, rook, queen, king). */
class PieceSet(
    val id: String,
    val name: String,
    val author: String,
    val license: String,
    private val white: IntArray,
    private val black: IntArray
) {
    fun drawable(piece: Int): Int {
        val t = Piece.type(piece) - 1
        return if (Piece.color(piece) == Piece.WHITE) white[t] else black[t]
    }

    fun drawable(color: Int, type: Int): Int = drawable(Piece.make(color, type))
}

enum class BoardStyle { PLAIN, BLACKBOARD }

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
            "marble", "physhead", Color(0xFF7A6A4F), Color(0xFFE7CF95))
    )

    fun byId(id: String): ThemePreset? = all.firstOrNull { it.id == id }
}

/** Who is who in the physics sets. */
val PHYSICS_LEGEND = listOf(
    "King" to "Albert Einstein — relativity, E = mc²",
    "Queen" to "Marie Curie — radioactivity, two Nobel prizes",
    "Rook" to "Nikola Tesla — alternating current (and his Wardenclyffe Tower)",
    "Bishop" to "Galileo Galilei — the telescope, which he points along the diagonal",
    "Knight" to "Isaac Newton — gravity and the laws of motion (with his apple)",
    "Pawn" to "An atom — small, many, and full of potential"
)

/** Faint chalk formulas drawn on the blackboard board. */
val BLACKBOARD_FORMULAS = listOf(
    "E = mc²", "F = ma", "ΔxΔp ≥ ħ/2", "∇·E = ρ/ε₀", "PV = nRT", "λ = h/p",
    "S = k ln W", "E = hν", "F = Gm₁m₂/r²", "iħ∂ψ/∂t = Ĥψ", "∮B·dl = μ₀I", "v = λf",
    "p = mv", "W = Fd", "a² + b² = c²", "Q = mcΔT"
)
