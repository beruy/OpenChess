package com.berna.openchess.chess

/** Standard Algebraic Notation (SAN) writing and reading. */
object Notation {

    fun san(pos: Position, m: Int, legal: IntArray = pos.legalMoves()): String {
        val from = Move.from(m)
        val to = Move.to(m)
        val p = pos.board[from]
        val type = Piece.type(p)
        val sb = StringBuilder()
        if (Move.flags(m) and Move.CASTLE != 0) {
            sb.append(if (Square.file(to) == 6) "O-O" else "O-O-O")
        } else {
            val capture = Move.isCapture(m)
            if (type == Piece.PAWN) {
                if (capture) sb.append('a' + Square.file(from)).append('x')
                sb.append(Square.name(to))
                val promo = Move.promo(m)
                if (promo != 0) sb.append('=').append(Piece.letter(promo))
            } else {
                sb.append(Piece.letter(type))
                var ambiguous = false
                var sameFile = false
                var sameRank = false
                for (o in legal) {
                    if (o == m) continue
                    val of = Move.from(o)
                    if (Move.to(o) == to && pos.board[of] == p) {
                        ambiguous = true
                        if (Square.file(of) == Square.file(from)) sameFile = true
                        if (Square.rank(of) == Square.rank(from)) sameRank = true
                    }
                }
                if (ambiguous) {
                    when {
                        !sameFile -> sb.append('a' + Square.file(from))
                        !sameRank -> sb.append('1' + Square.rank(from))
                        else -> sb.append(Square.name(from))
                    }
                }
                if (capture) sb.append('x')
                sb.append(Square.name(to))
            }
        }
        pos.makeMove(m)
        if (pos.inCheck()) sb.append(if (pos.legalMoves().isEmpty()) '#' else '+')
        pos.unmakeMove()
        return sb.toString()
    }

    private fun clean(s: String): String =
        s.trim().replace("0-0-0", "O-O-O").replace("0-0", "O-O")
            .trimEnd('+', '#', '!', '?')
            .replace("e.p.", "").trim()

    /** Finds the legal move written as SAN (or UCI like e2e4 / e7e8q). Returns [Move.NONE] if none. */
    fun parse(pos: Position, text: String): Int {
        val legal = pos.legalMoves()
        val want = clean(text)
        if (want.isEmpty()) return Move.NONE
        for (m in legal) if (clean(san(pos, m, legal)) == want) return m
        // Tolerate a missing "=" in promotions (e8Q) and UCI input.
        val alt = want.replace(Regex("([a-h][18])([QRBN])$"), "$1=$2")
        for (m in legal) if (clean(san(pos, m, legal)) == alt) return m
        val lower = want.lowercase()
        for (m in legal) if (Move.uci(m) == lower) return m
        return parseLoose(pos, want.replace("x", ""), legal)
    }

    private val LOOSE = Regex("^([NBRQKA])?([a-h])?([1-8])?([a-h][1-8])=?([NBRQ])?$")

    /** Accepts SAN with extra disambiguation (Rad1 where Rd1 is enough) or a missing "x". */
    private fun parseLoose(pos: Position, text: String, legal: IntArray): Int {
        val g = LOOSE.find(text) ?: return Move.NONE
        val type = g.groupValues[1].let { if (it.isEmpty()) Piece.PAWN else Piece.typeFromLetter(it[0]) }
        val file = g.groupValues[2].let { if (it.isEmpty()) -1 else it[0] - 'a' }
        val rank = g.groupValues[3].let { if (it.isEmpty()) -1 else it[0] - '1' }
        val to = Square.parse(g.groupValues[4])
        val promo = g.groupValues[5].let { if (it.isEmpty()) 0 else Piece.typeFromLetter(it[0]) }
        val found = legal.filter { m ->
            val from = Move.from(m)
            Move.to(m) == to && Piece.type(pos.board[from]) == type && Move.promo(m) == promo &&
                (file < 0 || Square.file(from) == file) && (rank < 0 || Square.rank(from) == rank)
        }
        return if (found.size == 1) found[0] else Move.NONE
    }
}
