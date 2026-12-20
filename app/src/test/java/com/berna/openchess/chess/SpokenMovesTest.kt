package com.berna.openchess.chess

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenMovesTest {
    @Test fun pieceMoves() {
        assertEquals("Knight eff 3", SpokenMoves.san("Nf3"))
        assertEquals("ee 4", SpokenMoves.san("e4"))
        assertEquals("ee takes dee 5", SpokenMoves.san("exd5"))
        assertEquals("Knight bee dee 7", SpokenMoves.san("Nbd7"))
        assertEquals("Queen takes eff 7, checkmate", SpokenMoves.san("Qxf7#"))
        assertEquals("Bishop bee 4, check", SpokenMoves.san("Bb4+"))
        assertEquals("castles kingside", SpokenMoves.san("O-O"))
        assertEquals("castles queenside, check", SpokenMoves.san("O-O-O+"))
        assertEquals("eff takes gee 1 promotes to knight, check", SpokenMoves.san("fxg1=N+"))
    }

    @Test fun fragments() {
        assertEquals(listOf("piece:N", "file:b", "takes", "sq:d7", "check"), SpokenMoves.fragments("Nbxd7+"))
        assertEquals(listOf("file:f", "takes", "sq:g1", "promo:N", "check"), SpokenMoves.fragments("fxg1=N+"))
        assertEquals(listOf("castle:long", "mate"), SpokenMoves.fragments("O-O-O#"))
        assertEquals(listOf("sq:e4"), SpokenMoves.fragments("e4"))
    }

    @Test fun numbering() {
        assertEquals("1. ee 4. ee 5. 2. Knight eff 3", SpokenMoves.line(listOf("e4", "e5", "Nf3")))
    }
}
