package com.berna.openchess.tri

import com.berna.openchess.chess.Piece
import com.berna.openchess.engine.Level
import kotlin.math.abs
import kotlin.random.Random

/**
 * Alpha-beta search for Tri-Level Chess: iterative deepening, a transposition table,
 * quiescence search on captures, killer and history move ordering.
 */
class TriSearch {
    @Volatile private var stopFlag = false
    private var deadline = 0L
    private var nodes = 0L

    private val ttSize = 1 shl 18
    private val ttKey = LongArray(ttSize)
    private val ttData = LongArray(ttSize)

    private val killers = Array(MAX_PLY) { IntArray(2) }
    private val history = IntArray(Tri.CELLS * 64)
    private val lists = Array(MAX_PLY + 1) { TriMoveList(512) }
    private val scores = Array(MAX_PLY + 1) { IntArray(512) }
    private val pathHashes = LongArray(MAX_PLY + 2)
    private var gameHashes: List<Long> = emptyList()

    fun stop() {
        stopFlag = true
    }

    data class Result(val move: Int, val score: Int, val depth: Int, val nodes: Long, val rootScores: Map<Int, Int>)

    /**
     * Searches [pos] (left unchanged) for up to [maxDepth] plies or [timeMs] milliseconds.
     * [history] holds the hashes of earlier positions of the game, for repetitions.
     */
    fun think(pos: TriPosition, history: List<Long>, maxDepth: Int, timeMs: Long): Result {
        stopFlag = false
        nodes = 0
        deadline = System.currentTimeMillis() + timeMs
        gameHashes = history
        for (k in killers) k.fill(0)
        this.history.fill(0)

        val root = pos.legalMoves()
        if (root.isEmpty()) return Result(TriMove.NONE, 0, 0, 0, emptyMap())
        var best = root[0]
        var bestScore = 0
        var rootScores = root.associateWith { 0 }
        var completed = 0
        var order = root.toMutableList()
        pathHashes[0] = pos.hash
        for (depth in 1..maxDepth.coerceAtMost(MAX_PLY - 8)) {
            val sc = HashMap<Int, Int>()
            var alpha = -INF
            var iterBest = TriMove.NONE
            var iterScore = -INF
            for (m in order) {
                pos.makeUnchecked(m)
                val s = -search(pos, depth - 1, 1, -INF, -alpha, true)
                pos.undoMove()
                if (stopFlag) break
                sc[m] = s
                if (s > iterScore) {
                    iterScore = s
                    iterBest = m
                }
                if (s > alpha) alpha = s
            }
            if (stopFlag && sc.size < order.size) {
                // The previous best move is searched first, so a partial iteration can still be used.
                if (iterBest != TriMove.NONE) {
                    best = iterBest
                    bestScore = iterScore
                }
                break
            }
            best = iterBest
            bestScore = iterScore
            rootScores = sc
            completed = depth
            order = order.sortedByDescending { sc[it] ?: -INF }.toMutableList()
            if (abs(bestScore) > MATE - 200) break
            if (System.currentTimeMillis() > deadline) break
        }
        return Result(best, bestScore, completed, nodes, rootScores)
    }

    private fun timeUp(): Boolean {
        if (nodes and 1023L == 0L && System.currentTimeMillis() > deadline) stopFlag = true
        return stopFlag
    }

    /** A position already seen on the search path or in the game counts as a draw. Hashes include the side to move. */
    private fun isRepetition(pos: TriPosition, ply: Int): Boolean {
        if (pos.halfmove < 4) return false
        val h = pos.hash
        var i = ply - 2
        while (i >= 0) {
            if (pathHashes[i] == h) return true
            i -= 2
        }
        val n = gameHashes.size
        // The last entry is the root, already in pathHashes[0].
        val first = maxOf(0, n - 1 - pos.halfmove)
        for (j in first until n - 1) if (gameHashes[j] == h) return true
        return false
    }

    private fun search(pos: TriPosition, depthIn: Int, ply: Int, alphaIn: Int, beta: Int, allowNull: Boolean): Int {
        nodes++
        if (timeUp()) return 0
        pathHashes[ply] = pos.hash
        if (ply > 0 && (pos.halfmove >= 100 || isRepetition(pos, ply))) return 0
        var alpha = alphaIn
        val inCheck = pos.inCheck()
        var depth = depthIn
        if (inCheck) depth++
        if (depth <= 0 || ply >= MAX_PLY - 2) return quiesce(pos, alpha, beta, ply)

        // Transposition table.
        val idx = (pos.hash and (ttSize - 1).toLong()).toInt()
        var ttMove = TriMove.NONE
        if (ttKey[idx] == pos.hash) {
            val data = ttData[idx]
            ttMove = (data and 0x1FFFFFF).toInt()
            val ttDepth = ((data shr 25) and 0xFF).toInt()
            val ttBound = ((data shr 33) and 3).toInt()
            val ttScore = (data shr 35).toInt()
            if (ttDepth >= depth) {
                val s = fromTt(ttScore, ply)
                if (ttBound == EXACT) return s
                if (ttBound == LOWER && s >= beta) return s
                if (ttBound == UPPER && s <= alpha) return s
            }
        }

        // Null move.
        if (allowNull && !inCheck && depth >= 3 && hasPieces(pos)) {
            val saved = pos.side
            pos.side = 1 - saved
            pos.hash = pos.hash xor TriPosition.Z_SIDE
            val oldEp = pos.epColumn
            val oldVictim = pos.epVictim
            if (oldEp >= 0) pos.hash = pos.hash xor TriPosition.Z_EP[oldEp]
            pos.epColumn = -1
            pos.epVictim = -1
            val s = -search(pos, depth - 3, ply + 1, -beta, -beta + 1, false)
            pos.side = saved
            pos.epColumn = oldEp
            pos.epVictim = oldVictim
            if (oldEp >= 0) pos.hash = pos.hash xor TriPosition.Z_EP[oldEp]
            pos.hash = pos.hash xor TriPosition.Z_SIDE
            if (stopFlag) return 0
            if (s >= beta) return beta
        }

        val list = lists[ply]
        pos.generate(list)
        val sc = scores[ply]
        for (i in 0 until list.size) sc[i] = orderScore(pos, list[i], ttMove, ply)

        var best = -INF
        var bestMove = TriMove.NONE
        var legal = 0
        for (i in 0 until list.size) {
            // Selection sort: pick the best remaining move.
            var bi = i
            for (j in i + 1 until list.size) if (sc[j] > sc[bi]) bi = j
            val m = list[bi]
            list.moves[bi] = list[i]; list.moves[i] = m
            val t = sc[bi]; sc[bi] = sc[i]; sc[i] = t

            val capture = pos.isCapture(m)
            if (!pos.makeMove(m)) continue
            legal++
            var s: Int
            if (legal == 1) {
                s = -search(pos, depth - 1, ply + 1, -beta, -alpha, true)
            } else {
                // Late move reduction for quiet moves.
                var r = 0
                if (depth >= 3 && legal > 4 && !capture && !inCheck && TriMove.promo(m) == 0) r = if (legal > 10) 2 else 1
                s = -search(pos, depth - 1 - r, ply + 1, -alpha - 1, -alpha, true)
                if (s > alpha && (r > 0 || s < beta)) s = -search(pos, depth - 1, ply + 1, -beta, -alpha, true)
            }
            pos.undoMove()
            if (stopFlag) return 0
            if (s > best) {
                best = s
                bestMove = m
            }
            if (s > alpha) {
                alpha = s
                if (s >= beta) {
                    if (!capture) {
                        val k = killers[ply]
                        if (k[0] != m) {
                            k[1] = k[0]
                            k[0] = m
                        }
                        if (!TriMove.isBoardMove(m)) history[TriMove.from(m) * 64 + (TriMove.to(m) and 63)] += depth * depth
                    }
                    break
                }
            }
        }
        if (legal == 0) return if (inCheck) -MATE + ply else 0

        val bound = when {
            best >= beta -> LOWER
            best > alphaIn -> EXACT
            else -> UPPER
        }
        ttKey[idx] = pos.hash
        ttData[idx] = (bestMove.toLong() and 0x1FFFFFF) or (depth.coerceIn(0, 255).toLong() shl 25) or
            (bound.toLong() shl 33) or (toTt(best, ply).toLong() shl 35)
        return best
    }

    private fun hasPieces(pos: TriPosition): Boolean {
        for (c in 0 until Tri.CELLS) {
            val p = pos.board[c]
            if (p != 0 && TriPiece.color(p) == pos.side) {
                val t = TriPiece.type(p)
                if (t != Piece.PAWN && t != Piece.KING) return true
            }
        }
        return false
    }

    private fun quiesce(pos: TriPosition, alphaIn: Int, beta: Int, ply: Int): Int {
        nodes++
        if (timeUp()) return 0
        var alpha = alphaIn
        val stand = TriEval.evaluate(pos)
        if (stand >= beta) return stand
        if (stand > alpha) alpha = stand
        if (ply >= MAX_PLY - 1) return stand
        val list = lists[ply]
        pos.generate(list, capturesOnly = true)
        val sc = scores[ply]
        for (i in 0 until list.size) sc[i] = mvvLva(pos, list[i])
        var best = stand
        for (i in 0 until list.size) {
            var bi = i
            for (j in i + 1 until list.size) if (sc[j] > sc[bi]) bi = j
            val m = list[bi]
            list.moves[bi] = list[i]; list.moves[i] = m
            val t = sc[bi]; sc[bi] = sc[i]; sc[i] = t
            if (!pos.makeMove(m)) continue
            val s = -quiesce(pos, -beta, -alpha, ply + 1)
            pos.undoMove()
            if (stopFlag) return 0
            if (s > best) best = s
            if (s > alpha) {
                alpha = s
                if (s >= beta) break
            }
        }
        return best
    }

    private fun mvvLva(pos: TriPosition, m: Int): Int {
        val flag = TriMove.flag(m)
        val victim = if (flag == TriMove.EN_PASSANT) Piece.PAWN else TriPiece.type(pos.board[TriMove.to(m)])
        val attacker = TriPiece.type(pos.board[TriMove.from(m)])
        return TriEval.VALUE[victim] * 10 - TriEval.VALUE[attacker] / 10 + (if (TriMove.promo(m) != 0) 8000 else 0)
    }

    private fun orderScore(pos: TriPosition, m: Int, ttMove: Int, ply: Int): Int {
        if (m == ttMove) return 1_000_000
        if (TriMove.isBoardMove(m)) return -1000
        if (pos.isCapture(m) || TriMove.promo(m) != 0) return 100_000 + mvvLva(pos, m)
        val k = killers[ply]
        if (m == k[0]) return 90_000
        if (m == k[1]) return 80_000
        if (TriMove.isCastle(m)) return 70_000
        return history[TriMove.from(m) * 64 + (TriMove.to(m) and 63)].coerceAtMost(60_000)
    }

    private fun toTt(s: Int, ply: Int): Int = when {
        s > MATE - 1000 -> s + ply
        s < -MATE + 1000 -> s - ply
        else -> s
    }

    private fun fromTt(s: Int, ply: Int): Int = when {
        s > MATE - 1000 -> s - ply
        s < -MATE + 1000 -> s + ply
        else -> s
    }

    companion object {
        const val INF = 1_000_000
        const val MATE = 100_000
        const val MAX_PLY = 64
        private const val EXACT = 0
        private const val LOWER = 1
        private const val UPPER = 2
    }
}

/** Static evaluation, from the side to move. */
object TriEval {
    val VALUE = intArrayOf(0, 100, 310, 330, 500, 900, 0, 0)

    fun evaluate(pos: TriPosition): Int {
        var score = 0
        var nonPawn = 0
        for (c in 0 until Tri.CELLS) {
            val p = pos.board[c]
            if (p == 0) continue
            val t = TriPiece.type(p)
            if (t != Piece.PAWN && t != Piece.KING) nonPawn += VALUE[t]
        }
        val endgame = nonPawn < 2600
        for (c in 0 until Tri.CELLS) {
            val p = pos.board[c]
            if (p == 0) continue
            val color = TriPiece.color(p)
            val t = TriPiece.type(p)
            val col = Tri.columnOf(c)
            val f = Tri.fileOf(col)
            val r = Tri.rankOf(col)
            val e = Tri.elevationOf(c)
            // Distance from the middle of the whole set (between files b and c, ranks 4 and 5).
            val centre = 6 - (abs(2 * f - 5) + abs(2 * r - 9)) / 2
            val progress = if (color == Piece.WHITE) r else 9 - r
            var v = VALUE[t]
            when (t) {
                Piece.PAWN -> {
                    v += progress * 6 + (if (progress >= 6) (progress - 5) * 20 else 0)
                    if (f == 2 || f == 3) v += 6
                }
                Piece.KNIGHT -> v += centre * 6 + (if (e == Tri.N) 8 else 0)
                Piece.BISHOP -> v += centre * 4 + (if (e == Tri.N) 6 else 0)
                Piece.ROOK -> v += centre * 2
                Piece.QUEEN -> v += centre * 2
                Piece.KING -> v += if (endgame) centre * 8 else -progress * 12
            }
            score += if (color == Piece.WHITE) v else -v
        }
        val s = if (pos.side == Piece.WHITE) score else -score
        return s + 10
    }
}

/** Picks moves for the computer at a given level (same ten levels as ordinary chess). */
class TriComputer {
    private val search = TriSearch()

    fun stop() = search.stop()

    fun chooseMove(game: TriGame, level: Level, random: Random = Random.Default): Int {
        val legal = game.legalMoves()
        if (legal.isEmpty()) return TriMove.NONE
        if (legal.size == 1) return legal[0]
        if (random.nextDouble() < level.blunderChance) {
            // Prefer a piece move over shuffling an attack board when blundering.
            val pieceMoves = legal.filter { !TriMove.isBoardMove(it) }
            val pool = pieceMoves.ifEmpty { legal }
            return pool[random.nextInt(pool.size)]
        }
        val depth = (level.maxDepth + 1).coerceAtMost(TriSearch.MAX_PLY - 8)
        val result = search.think(game.position.copy(), game.hashes, depth, level.timeMs)
        if (level.noise == 0 || result.rootScores.isEmpty()) return result.move
        var best = result.move
        var bestScore = Int.MIN_VALUE
        for ((m, s) in result.rootScores) {
            val noisy = s + random.nextInt(-level.noise, level.noise + 1)
            if (noisy > bestScore) {
                bestScore = noisy
                best = m
            }
        }
        return best
    }

    fun hint(game: TriGame, timeMs: Long = 1500): Int =
        search.think(game.position.copy(), game.hashes, 32, timeMs).move
}
