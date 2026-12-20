package com.berna.openchess.engine

import com.berna.openchess.chess.Game
import com.berna.openchess.chess.Notation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    @Test fun findsBackRankMate() {
        val g = Game("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1")
        val r = ComputerPlayer(null).analyse(g, 6, 2000)
        assertEquals("Rd8#", Notation.san(g.position, r.move))
    }

    @Test fun findsScholarsMate() {
        val g = Game("r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4")
        val r = ComputerPlayer(null).analyse(g, 6, 2000)
        assertEquals("Qxf7#", Notation.san(g.position, r.move))
    }

    @Test fun winsKingAndQueenEnding() {
        val g = Game("8/8/8/4k3/8/8/8/4K2Q w - - 0 1")
        val cp = ComputerPlayer(null)
        var plies = 0
        while (!g.outcome().isOver && plies < 100) { g.play(cp.chooseMove(g, Levels.get(8).copy(timeMs = 300))); plies++ }
        assertTrue("not mated in 100 plies", g.outcome().winner == com.berna.openchess.chess.Piece.WHITE)
    }

    @Test fun bookFollowsLines() {
        val book = OpeningBook(listOf(listOf("e4", "e5", "Nf3"), listOf("e4", "c5")))
        assertEquals(setOf("e5", "c5"), book.candidates(listOf("e4")).toSet())
        assertEquals(listOf("Nf3"), book.candidates(listOf("e4", "e5")))
    }
}
