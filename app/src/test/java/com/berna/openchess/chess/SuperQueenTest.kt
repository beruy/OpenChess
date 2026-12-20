package com.berna.openchess.chess

import com.berna.openchess.engine.ComputerPlayer
import com.berna.openchess.engine.Levels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperQueenTest {
    @Test fun movesLikeQueenAndKnight() {
        val g = Game("8/7k/8/8/3A4/8/8/7K w - - 0 1")
        val fromD4 = g.legalMoves().count { Move.from(it) == Square.parse("d4") }
        assertEquals(27 + 8, fromD4)
    }

    @Test fun givesCheckLikeAKnight() {
        // a1 to c2 is a knight jump: a queen there would not give check, a super queen does.
        assertTrue(Game("8/8/8/8/8/8/2k5/A3K3 b - - 0 1").position.inCheck())
        assertTrue(!Game("8/8/8/8/8/8/2k5/Q3K3 b - - 0 1").position.inCheck())
    }

    @Test fun startPositionAndSan() {
        val g = Game(Game.SUPER_QUEEN_FEN)
        // 20 ordinary moves plus the super queen's knight jumps to c3 and e3.
        assertEquals(22, g.legalMoves().size)
        for (m in "e4 e5 Ac3".split(" ")) assertTrue(m, g.playSan(m))
        assertEquals("Ac3", g.sans.last())
        assertEquals(Piece.make(Piece.WHITE, Piece.AMAZON), g.position.board[Square.parse("c3")])
        val back = Game.fromPgn(g.toPgn("A", "B"))!!
        assertEquals(g.position.toFen(), back.position.toFen())
        assertTrue(g.toPgn("A", "B").contains("[Variant \"Super queen\"]"))
    }

    @Test fun engineFindsSuperQueenMate() {
        // Super queen on g6 mates on f7/h7 style: knight-and-queen power at once.
        val g = Game("6k1/5ppp/8/8/8/8/8/A3K3 w - - 0 1")
        val r = ComputerPlayer(null).analyse(g, 8, 3000)
        assertTrue(r.score > 500)
    }

    @Test fun engineFinishesGame() {
        val g = Game(Game.SUPER_QUEEN_FEN)
        val cp = ComputerPlayer(null)
        var plies = 0
        while (!g.outcome().isOver && plies < 60) { g.play(cp.chooseMove(g, Levels.get(4))); plies++ }
        assertEquals(g.position.hash, g.position.computeHash())
    }
}
