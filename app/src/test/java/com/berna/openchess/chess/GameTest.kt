package com.berna.openchess.chess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
    @Test fun sanAndCheckmate() {
        val g = Game()
        for (m in listOf("f3", "e5", "g4", "Qh4#")) assertTrue(m, g.playSan(m))
        assertEquals(Termination.CHECKMATE, g.outcome().termination)
        assertEquals(Piece.BLACK, g.outcome().winner)
        assertEquals("Qh4#", g.sans.last())
    }

    @Test fun disambiguation() {
        val g = Game("4k3/8/8/8/8/8/4K3/R6R w - - 0 1")
        val m = Notation.parse(g.position, "Rad1")
        assertEquals("a1d1", Move.uci(m))
        assertEquals("Rad1", Notation.san(g.position, m))
        // Extra disambiguation and a missing "x" are accepted when reading.
        val g2 = Game("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1")
        assertEquals("a1d1", Move.uci(Notation.parse(g2.position, "Rad1")))
        val g3 = Game()
        for (s in "e4 d5".split(" ")) g3.playSan(s)
        assertEquals("e4d5", Move.uci(Notation.parse(g3.position, "ed5")))
    }

    @Test fun castlingAndUndo() {
        val g = Game()
        for (m in "e4 e5 Nf3 Nc6 Bc4 Bc5 O-O".split(" ")) assertTrue(m, g.playSan(m))
        val fen = g.position.toFen()
        assertTrue(g.playSan("Nf6"))
        g.undo()
        assertEquals(fen, g.position.toFen())
    }

    @Test fun threefoldRepetition() {
        val g = Game()
        repeat(2) { for (m in "Nf3 Nf6 Ng1 Ng8".split(" ")) g.playSan(m) }
        assertEquals(Termination.THREEFOLD, g.outcome().termination)
    }

    @Test fun stalemate() {
        val g = Game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(Termination.STALEMATE, g.outcome().termination)
    }

    @Test fun insufficientMaterial() {
        assertEquals(Termination.INSUFFICIENT, Game("8/8/4k3/8/8/2N5/4K3/8 w - - 0 1").outcome().termination)
    }

    @Test fun underpromotion() {
        val g = Game()
        for (m in "d4 d5 c4 e5 dxe5 d4 e3 Bb4+ Bd2 dxe3 Bxb4 exf2+ Ke2 fxg1=N+".split(" ")) assertTrue(m, g.playSan(m))
        assertEquals(Piece.make(Piece.BLACK, Piece.KNIGHT), g.position.board[Square.parse("g1")])
    }

    @Test fun pgnRoundTrip() {
        val g = Game()
        for (m in "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6".split(" ")) g.playSan(m)
        val back = Game.fromPgn(g.toPgn("A", "B"))!!
        assertEquals(g.position.toFen(), back.position.toFen())
    }
}
