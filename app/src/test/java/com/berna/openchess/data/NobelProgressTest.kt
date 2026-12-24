package com.berna.openchess.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NobelProgressTest {
    @Test fun everyLaureateOnce() {
        val all = NobelLaureates.all
        assertEquals(230, all.size)
        assertEquals(230, all.map { it.id }.toSet().size)
        assertEquals(listOf(1956, 1972), NobelLaureates.get("john_bardeen")!!.years)
        assertEquals(listOf(2026), NobelLaureates.get("francis_halzen")!!.years)
        for (id in Nobel.DEFAULT_WHITE + Nobel.DEFAULT_BLACK) assertTrue(NobelLaureates.get(id) != null)
    }

    @Test fun castsSwapAndFallBack() {
        assertEquals(Nobel.DEFAULT_WHITE, Nobel.parseCast("not,a,cast", white = true))
        val swapped = Nobel.withRole(Nobel.DEFAULT_WHITE, 0, "marie_curie")
        assertEquals("marie_curie", swapped[0])
        assertEquals("albert_einstein", swapped[1])
        // Nobody without a picture reaches the board.
        assertTrue(Nobel.effectiveCast(Nobel.DEFAULT_BLACK).all { NobelArt.has(it) })
    }

    @Test fun everyLaureateHasABust() {
        assertEquals(NobelLaureates.all.map { it.id }, NobelArt.available)
        // The default line-ups are kept as they are, with no stand-ins.
        assertEquals(Nobel.DEFAULT_WHITE, Nobel.effectiveCast(Nobel.DEFAULT_WHITE))
        assertEquals(Nobel.DEFAULT_BLACK, Nobel.effectiveCast(Nobel.DEFAULT_BLACK))
    }

    @Test fun levelsOpenOneByOne() {
        var s = AppSettings()
        assertEquals(1, s.maxLevel)
        assertFalse(s.nobelUnlocked)
        s = s.copy(levelWins = listOf(3, 2, 0, 0, 0, 0, 0, 0, 0, 0))
        assertEquals(2, s.maxLevel)
        s = s.copy(levelWins = listOf(3, 3, 3, 3, 2, 0, 0, 0, 0, 0))
        assertEquals(5, s.maxLevel)
        assertFalse(s.nobelUnlocked)
        s = s.copy(levelWins = listOf(3, 3, 3, 3, 3, 0, 0, 0, 0, 0))
        assertEquals(6, s.maxLevel)
        assertTrue(s.nobelUnlocked)
    }

    @Test fun lockedNobelPiecesFallBackToClassic() {
        assertEquals("classic", AppSettings(piecesId = Nobel.PIECES_ID).pieces.id)
        assertTrue(AppSettings(piecesId = Nobel.PIECES_ID, unlockAll = true).pieces.id.startsWith("nobel|"))
    }
}
