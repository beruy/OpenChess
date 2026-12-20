package com.berna.openchess.tri

import com.berna.openchess.chess.Piece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TriLevelTest {
    private fun cell(name: String, e: Int): Int =
        Tri.cell(Tri.column(Tri.FILE_CHARS.indexOf(name[0]), name[1] - '0'), e)

    /** An empty position with all four attack boards on their starting pins. */
    private fun emptyPosition(rules: TriRules = TriRules.FEDERATION): TriPosition {
        val p = TriPosition(rules)
        p.clear()
        for (b in 0 until Tri.BOARDS) p.placeBoard(b, Tri.BOARD_START_PIN[b])
        return p
    }

    @Test fun startPosition() {
        val fed = TriPosition.start(TriRules.FEDERATION)
        // 4 pawns x (single + double step) x 2 levels, 2 knights x 2 landings, and castling king side.
        assertEquals(21, fed.legalMoves().size)
        assertEquals(20, TriPosition.start(TriRules.SIMPLE).legalMoves().size)
        var pieces = 0
        for (c in 0 until Tri.CELLS) if (fed.board[c] != 0) pieces++
        assertEquals(32, pieces)
    }

    @Test fun pieceMovesCrossLevelsButNotStraightUp() {
        val p = emptyPosition()
        p.put(cell("b3", Tri.N), Piece.make(Piece.WHITE, Piece.ROOK))
        p.put(cell("d0", 3), Piece.make(Piece.WHITE, Piece.KING))
        p.put(cell("d9", 7), Piece.make(Piece.BLACK, Piece.KING))
        p.finish()
        val rook = p.legalMoves().filter { TriMove.from(it) == cell("b3", Tri.N) }.map { TriMove.to(it) }
        // No purely vertical move.
        assertFalse(cell("b3", Tri.W) in rook)
        // Along the file onto every level that has the square.
        assertTrue(cell("b5", Tri.B) in rook && cell("b5", Tri.N) in rook)
        assertTrue(cell("b1", Tri.W) in rook)
        // A piece in a column blocks the path at every level.
        p.put(cell("b5", Tri.B), Piece.make(Piece.BLACK, Piece.PAWN))
        p.finish()
        val blocked = p.legalMoves().filter { TriMove.from(it) == cell("b3", Tri.N) }.map { TriMove.to(it) }
        assertTrue(cell("b5", Tri.B) in blocked)   // the capture
        assertTrue(cell("b5", Tri.N) in blocked)   // landing beside it on another level
        assertFalse(cell("b6", Tri.N) in blocked)  // but not beyond
    }

    @Test fun attackBoardCarriesOnePiece() {
        val p = emptyPosition()
        p.put(cell("z1", 3), Piece.make(Piece.WHITE, Piece.PAWN))
        p.put(cell("b2", Tri.W), Piece.make(Piece.WHITE, Piece.KING))
        p.put(cell("c7", Tri.B), Piece.make(Piece.BLACK, Piece.KING))
        p.finish()
        val boardMoves = p.legalMoves().filter { TriMove.isBoardMove(it) }
        // White QL (carrying a pawn) and White KL (empty) may each go to pins 2 and 3.
        assertEquals(4, boardMoves.size)
        val m = boardMoves.first { TriMove.from(it) == 0 && TriMove.to(it) == Tri.pin(0, 3) }
        assertEquals("QL1→QL3", p.moveText(m))
        assertTrue(p.makeMove(m))
        // The pawn rides along: z1 on QL1 becomes z5 on QL3 and loses its double step.
        assertEquals(0, p.board[cell("z1", 3)])
        assertEquals(Piece.make(Piece.WHITE, Piece.PAWN) or TriPiece.MOVED, p.board[cell("z5", 3)])
        p.undoMove()
        assertEquals(Piece.make(Piece.WHITE, Piece.PAWN), p.board[cell("z1", 3)])
        assertEquals(p.computeHash(), p.hash)
    }

    @Test fun loadedBoardDoesNotMoveBackwards() {
        val p = TriPosition(TriRules.FEDERATION)
        p.clear()
        p.placeBoard(0, Tri.pin(0, 5))
        p.placeBoard(1, Tri.pin(1, 1))
        p.placeBoard(2, Tri.pin(0, 1))
        p.placeBoard(3, Tri.pin(1, 6))
        p.put(cell("z7", 5), Piece.make(Piece.WHITE, Piece.PAWN))
        p.put(cell("b2", Tri.W), Piece.make(Piece.WHITE, Piece.KING))
        p.put(cell("c7", Tri.B), Piece.make(Piece.BLACK, Piece.KING))
        p.finish()
        val targets = p.legalMoves().filter { TriMove.isBoardMove(it) && TriMove.from(it) == 0 }.map { TriMove.to(it) }.toSet()
        // From pin 5 a loaded board may go forward to 6 or across to KL5, not back to 3 or 4.
        assertEquals(setOf(Tri.pin(0, 6), Tri.pin(1, 5)), targets)
        // Riding onto rank 9 promotes the pawn.
        assertTrue(p.makeMove(TriMove.make(0, Tri.pin(0, 6), 0, TriMove.BOARD)))
        assertEquals(Piece.QUEEN, TriPiece.type(p.board[cell("z9", 7)]))
    }

    @Test fun castlingBothSides() {
        val p = TriPosition.start(TriRules.FEDERATION)
        assertTrue(p.legalMoves().any { TriMove.flag(it) == TriMove.CASTLE_KING })
        assertFalse(p.legalMoves().any { TriMove.flag(it) == TriMove.CASTLE_QUEEN })
        p.board[cell("a0", 3)] = 0  // the queen has left
        p.finish()
        val oo = p.legalMoves().first { TriMove.flag(it) == TriMove.CASTLE_QUEEN }
        assertTrue(p.makeMove(oo))
        assertEquals(Piece.KING, TriPiece.type(p.board[cell("a0", 3)]))
        assertEquals(Piece.ROOK, TriPiece.type(p.board[cell("d0", 3)]))
        assertEquals(0, p.board[cell("z0", 3)])
        p.undoMove()
        assertEquals(Piece.make(Piece.WHITE, Piece.KING), p.board[cell("d0", 3)])
        assertEquals(Piece.make(Piece.WHITE, Piece.ROOK), p.board[cell("z0", 3)])
        assertEquals(p.computeHash(), p.hash)
    }

    @Test fun enPassant() {
        val p = emptyPosition()
        p.put(cell("b2", Tri.W), Piece.make(Piece.WHITE, Piece.PAWN))
        p.put(cell("c4", Tri.N), Piece.make(Piece.BLACK, Piece.PAWN) or TriPiece.MOVED)
        p.put(cell("d0", 3), Piece.make(Piece.WHITE, Piece.KING))
        p.put(cell("d9", 7), Piece.make(Piece.BLACK, Piece.KING))
        p.finish()
        val double = p.legalMoves().first { TriMove.flag(it) == TriMove.DOUBLE && TriMove.to(it) == cell("b4", Tri.W) }
        assertTrue(p.makeMove(double))
        val ep = p.legalMoves().filter { TriMove.flag(it) == TriMove.EN_PASSANT }
        assertEquals(2, ep.size)  // onto b3 on level W or level N
        assertTrue(p.makeMove(ep[0]))
        assertEquals(0, p.board[cell("b4", Tri.W)])
        p.undoMove()
        assertEquals(Piece.PAWN, TriPiece.type(p.board[cell("b4", Tri.W)]))
    }

    @Test fun simpleRulesNeverMoveBoards() {
        val rnd = Random(3)
        repeat(30) {
            val g = TriGame(TriRules.SIMPLE)
            while (!g.outcome().isOver && g.ply < 200) {
                val legal = g.legalMoves()
                for (m in legal) {
                    val f = TriMove.flag(m)
                    assertTrue(f == TriMove.NORMAL || f == TriMove.DOUBLE)
                }
                g.play(legal[rnd.nextInt(legal.size)])
            }
        }
    }

    @Test fun randomGamesKeepTheirState() {
        val rnd = Random(11)
        repeat(60) {
            val g = TriGame(TriRules.FEDERATION)
            val h0 = g.position.hash
            val board0 = g.position.board.copyOf()
            while (!g.outcome().isOver && g.ply < 250) {
                val legal = g.legalMoves()
                assertTrue(g.play(legal[rnd.nextInt(legal.size)]))
                assertEquals(g.position.computeHash(), g.position.hash)
                assertFalse(g.position.inCheck(1 - g.position.side))
            }
            while (g.undo()) { }
            assertEquals(h0, g.position.hash)
            assertTrue(board0.contentEquals(g.position.board))
        }
    }

    @Test fun engineFindsMateInOne() {
        // Find positions with a mate in one in random games, then ask the engine.
        val rnd = Random(5)
        var tested = 0
        var attempts = 0
        while (tested < 5 && attempts < 400) {
            attempts++
            val g = TriGame(TriRules.FEDERATION)
            while (!g.outcome().isOver && g.ply < 160) {
                val legal = g.legalMoves()
                val mate = legal.firstOrNull { m ->
                    g.play(m).also { } && (g.outcome().end == TriEnd.CHECKMATE).also { g.undo() }
                }
                if (mate != null) {
                    val r = TriSearch().think(g.position.copy(), g.hashes, 4, 3000)
                    assertTrue(g.play(r.move))
                    assertEquals(TriEnd.CHECKMATE, g.outcome().end)
                    tested++
                    break
                }
                g.play(legal[rnd.nextInt(legal.size)])
            }
        }
        assertTrue(tested >= 3)
    }

    @Test fun replayRestoresAGame() {
        val rnd = Random(2)
        val g = TriGame(TriRules.FEDERATION)
        repeat(40) {
            val legal = g.legalMoves()
            if (legal.isNotEmpty()) g.play(legal[rnd.nextInt(legal.size)])
        }
        val copy = TriGame.replay(TriRules.FEDERATION, g.moves)
        assertEquals(g.position.hash, copy.position.hash)
        assertEquals(g.moveTexts, copy.moveTexts)
    }

    @Test fun everySquareAndPinCanBeTapped() {
        val rnd = Random(9)
        val g = TriGame(TriRules.FEDERATION)
        repeat(80) {
            val legal = g.legalMoves()
            if (legal.isNotEmpty()) g.play(legal.firstOrNull { TriMove.isBoardMove(it) } ?: legal[rnd.nextInt(legal.size)])
        }
        val pos = g.position
        for (wide in listOf(true, false)) for (flipped in listOf(true, false)) {
            val layout = TriLayout(wide, flipped)
            for (c in 0 until Tri.CELLS) if (pos.exists(c)) {
                val r = layout.cellRect(c)
                assertTrue(r.x >= 0 && r.y >= 0 && r.right <= layout.width && r.bottom <= layout.height)
                assertEquals(TriHit.Cell(c), layout.hit(r.cx, r.cy, pos))
            }
            for (b in 0 until Tri.BOARDS) {
                val h = layout.handleRect(pos.abPin[b])
                assertTrue(h.y >= 0 && h.bottom <= layout.height)
                assertEquals(TriHit.Handle(b), layout.hit(h.cx, h.cy, pos))
            }
            for (pin in 0 until Tri.PINS) if (pos.pinBoard[pin] < 0) {
                val r = layout.pinRect(pin)
                assertEquals(TriHit.Pin(pin), layout.hit(r.cx, r.cy, pos))
            }
            if (wide) {
                // The corners kept for the status and the 3D view hold no square.
                for (free in listOf(layout.freeTopLeft(), layout.freeBottomRight()))
                    for (c in 0 until Tri.CELLS) if (pos.exists(c)) {
                        val r = layout.cellRect(c)
                        assertFalse(r.cx > free.x && r.cx < free.right && r.cy > free.y && r.cy < free.bottom)
                    }
            }
        }
    }
}
