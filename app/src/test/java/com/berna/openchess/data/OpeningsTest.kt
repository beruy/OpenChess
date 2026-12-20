package com.berna.openchess.data

import com.berna.openchess.chess.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OpeningsTest {
    private val lib = OpeningLibrary.parse(File("src/main/assets/openings.json").readText())

    @Test fun everyLineIsLegal() {
        for (line in lib.allLines) {
            val g = Game()
            for (m in line.moves) assertTrue("${line.id}: $m", g.playSan(m))
        }
    }

    @Test fun identifiesOpenings() {
        assertEquals("Sicilian Defence", lib.identify("e4 c5 Nf3 d6 d4".split(" ")))
        assertEquals("Sicilian Najdorf", lib.identify("e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6".split(" ")))
        assertTrue(lib.identify("e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6".split(" "))!!.startsWith("Ruy Lopez"))
    }
}
