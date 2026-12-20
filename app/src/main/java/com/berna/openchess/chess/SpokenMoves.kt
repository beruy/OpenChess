package com.berna.openchess.chess

/**
 * Turns SAN into words a text-to-speech voice reads well:
 * "Nbxd7+" -> "Knight bee takes dee 7, check". File letters are spelled out because a
 * voice reads a lone "a" as the article and "e" or "c" unpredictably.
 */
object SpokenMoves {
    private val FILES = mapOf(
        'a' to "ay", 'b' to "bee", 'c' to "see", 'd' to "dee",
        'e' to "ee", 'f' to "eff", 'g' to "gee", 'h' to "aitch"
    )

    private fun pieceName(ch: Char): String? = when (ch) {
        'K' -> "King"
        'Q' -> "Queen"
        'R' -> "Rook"
        'B' -> "Bishop"
        'N' -> "Knight"
        'A' -> "Super queen"
        else -> null
    }

    private fun square(sq: String): String = "${FILES[sq[0]] ?: sq[0].toString()} ${sq[1]}"

    fun san(sanText: String): String {
        var s = sanText.trim().trimEnd('!', '?')
        val suffix = when {
            s.endsWith("#") -> ", checkmate"
            s.endsWith("+") -> ", check"
            else -> ""
        }
        s = s.trimEnd('+', '#')
        if (s == "O-O-O" || s == "0-0-0") return "castles queenside$suffix"
        if (s == "O-O" || s == "0-0") return "castles kingside$suffix"

        var promotion = ""
        val eq = s.indexOf('=')
        if (eq >= 0) {
            promotion = " promotes to " + (pieceName(s.getOrNull(eq + 1) ?: 'Q') ?: "queen").lowercase()
            s = s.substring(0, eq)
        }

        val words = ArrayList<String>()
        var rest = s
        val piece = pieceName(rest.firstOrNull() ?: ' ')
        if (piece != null) {
            words.add(piece)
            rest = rest.substring(1)
        }
        if (rest.length < 2) return sanText
        val target = rest.substring(rest.length - 2)
        var prefix = rest.substring(0, rest.length - 2)
        val capture = prefix.endsWith("x")
        if (capture) prefix = prefix.dropLast(1)
        // Disambiguation (Nbd7, R1e2, Qh4e1) or the pawn's file in a capture (exd5).
        for (ch in prefix) words.add(FILES[ch] ?: ch.toString())
        if (capture) words.add("takes")
        words.add(square(target))
        return words.joinToString(" ") + promotion + suffix
    }

    /** "3. Bishop bee 5" for White's moves, the move alone for Black's. [ply] counts from 0. */
    fun numbered(sanText: String, ply: Int, startsWithBlack: Boolean = false, firstMoveNumber: Int = 1): String {
        val p = if (startsWithBlack) ply + 1 else ply
        val number = firstMoveNumber + p / 2
        return if (p % 2 == 0) "$number. ${san(sanText)}" else san(sanText)
    }

    private val SAN = Regex("^(O-O-O|O-O)([+#]?)$|^([KQRBNA]?)([a-h]?)([1-8]?)(x?)([a-h][1-8])(?:=([QRBN]))?([+#]?)$")

    /**
     * The recorded voice clips that make up a move, e.g. Nbxd7+ ->
     * [piece:N, file:b, takes, sq:d7, check]. Same list as san_parts() in tools/make_voice.py.
     * Returns null for text that is not SAN.
     */
    fun fragments(sanText: String): List<String>? {
        val m = SAN.find(sanText.trim().trimEnd('!', '?')) ?: return null
        val g = m.groupValues
        val parts = ArrayList<String>()
        val suffix: String
        if (g[1].isNotEmpty()) {
            parts.add(if (g[1] == "O-O-O") "castle:long" else "castle:short")
            suffix = g[2]
        } else {
            if (g[3].isNotEmpty()) parts.add("piece:" + g[3])
            if (g[4].isNotEmpty()) parts.add("file:" + g[4])
            if (g[5].isNotEmpty()) parts.add("rank:" + g[5])
            if (g[6].isNotEmpty()) parts.add("takes")
            parts.add("sq:" + g[7])
            if (g[8].isNotEmpty()) parts.add("promo:" + g[8])
            suffix = g[9]
        }
        if (suffix == "+") parts.add("check") else if (suffix == "#") parts.add("mate")
        return parts
    }

    fun line(moves: List<String>): String =
        moves.withIndex().joinToString(". ") { (i, m) -> numbered(m, i) }
}
