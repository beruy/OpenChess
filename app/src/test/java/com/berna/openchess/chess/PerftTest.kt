package com.berna.openchess.chess

import org.junit.Assert.assertEquals
import org.junit.Test

class PerftTest {
    private fun perft(p: Position, depth: Int): Long {
        if (depth == 0) return 1
        val list = MoveList()
        p.generate(list)
        val moves = list.moves.copyOf(list.size)
        val us = p.side
        var n = 0L
        for (m in moves) {
            p.makeMove(m)
            if (!p.isAttacked(p.kingSq[us], us xor 1)) n += perft(p, depth - 1)
            p.unmakeMove()
        }
        return n
    }

    private fun check(fen: String, vararg expected: Long) {
        val p = Position.fromFen(fen)
        val fen0 = p.toFen()
        for ((i, e) in expected.withIndex()) assertEquals("depth ${i + 1} of $fen", e, perft(p, i + 1))
        assertEquals(fen0, p.toFen())
        assertEquals(p.computeHash(), p.hash)
    }

    @Test fun startPosition() = check(Position.START_FEN, 20, 400, 8902, 197281)
    @Test fun kiwipete() = check("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1", 48, 2039, 97862)
    @Test fun endgame() = check("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1", 14, 191, 2812, 43238)
    @Test fun promotions() = check("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1", 6, 264, 9467)
    @Test fun position5() = check("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8", 44, 1486, 62379)
}
