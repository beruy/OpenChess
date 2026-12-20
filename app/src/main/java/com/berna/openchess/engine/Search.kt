package com.berna.openchess.engine

import com.berna.openchess.chess.Move
import com.berna.openchess.chess.MoveList
import com.berna.openchess.chess.Piece
import com.berna.openchess.chess.Position
import kotlin.random.Random

data class SearchResult(val move: Int, val score: Int, val depth: Int, val nodes: Long)

/**
 * Alpha-beta searcher: iterative deepening, principal variation search, transposition
 * table, null-move pruning, late move reductions, killer and history move ordering and a
 * quiescence search over captures. One instance is used from one thread at a time.
 */
class Search {
    @Volatile
    var stopRequested = false

    private lateinit var pos: Position
    private var deadline = 0L
    private var nodes = 0L
    private var rootBest = Move.NONE
    private var rootScore = 0

    private val lists = Array(MAX_PLY + 1) { MoveList() }
    private val killers = Array(MAX_PLY + 1) { IntArray(2) }
    private val history = Array(2) { IntArray(64 * 64) }

    // Repetition detection: game history followed by the current search path.
    private var hashStack = LongArray(1024)
    private var hashBase = 0

    // Transposition table.
    private val ttKey = LongArray(TT_SIZE)
    private val ttMove = IntArray(TT_SIZE)
    private val ttScore = IntArray(TT_SIZE)
    private val ttDepth = ByteArray(TT_SIZE)
    private val ttFlag = ByteArray(TT_SIZE)

    /**
     * Finds a move for the side to move in [position] (the position is copied).
     * [gameHashes] are the hashes of earlier positions in the game, oldest first,
     * ending with the current one, so the engine sees repetitions.
     */
    fun think(
        position: Position,
        gameHashes: List<Long>,
        maxDepth: Int,
        timeMs: Long,
        noise: Int = 0,
        random: Random = Random.Default
    ): SearchResult {
        pos = position.copy()
        stopRequested = false
        nodes = 0
        searchStart = System.currentTimeMillis()
        deadline = searchStart + timeMs
        for (k in killers) k.fill(0)
        for (h in history) h.fill(0)

        val needed = gameHashes.size + MAX_PLY + 2
        if (hashStack.size < needed) hashStack = LongArray(needed)
        for ((i, h) in gameHashes.withIndex()) hashStack[i] = h
        hashBase = (gameHashes.size - 1).coerceAtLeast(0)
        hashStack[hashBase] = pos.hash

        val legal = pos.legalMoves()
        if (legal.isEmpty()) return SearchResult(Move.NONE, if (pos.inCheck()) -MATE else 0, 0, 0)
        if (legal.size == 1 && noise == 0) return SearchResult(legal[0], 0, 0, 0)

        return if (noise > 0) searchWithNoise(legal, maxDepth, noise, random)
        else iterativeDeepening(maxDepth, legal)
    }

    fun stop() {
        stopRequested = true
    }

    private fun iterativeDeepening(maxDepth: Int, legal: IntArray): SearchResult {
        var best = legal[0]
        var bestScore = 0
        var reached = 0
        for (depth in 1..maxDepth.coerceAtMost(MAX_PLY - 8)) {
            rootBest = Move.NONE
            val score = negamax(depth, -INF, INF, 0, true)
            if (stopRequested && depth > 1) {
                // An interrupted iteration still counts if it already found a better move.
                if (rootBest != Move.NONE && rootScore > bestScore) { best = rootBest; bestScore = rootScore }
                break
            }
            if (rootBest != Move.NONE) {
                best = rootBest
                bestScore = score
                reached = depth
            }
            if (abs(bestScore) > MATE - 200) break // forced mate found
            val elapsed = System.currentTimeMillis() - searchStart
            if (depth >= 4 && elapsed > (deadline - searchStart) / 2) break // no time for another iteration
        }
        return SearchResult(best, bestScore, reached, nodes)
    }

    private var searchStart = 0L

    /** Weaker play: score every root move with a full window and add random noise. */
    private fun searchWithNoise(legal: IntArray, maxDepth: Int, noise: Int, random: Random): SearchResult {
        val scores = IntArray(legal.size)
        val done = IntArray(legal.size)
        var reached = 0
        for (depth in 1..maxDepth) {
            var complete = true
            for ((i, m) in legal.withIndex()) {
                pos.makeMove(m)
                hashStack[hashBase + 1] = pos.hash
                val s = -negamax(depth - 1, -INF, INF, 1, true)
                pos.unmakeMove()
                if (stopRequested) { complete = false; break }
                done[i] = s
            }
            if (!complete) break
            done.copyInto(scores)
            reached = depth
        }
        if (reached == 0) {
            // Out of time before depth 1 finished: fall back to a static look.
            for ((i, m) in legal.withIndex()) {
                pos.makeMove(m)
                scores[i] = -Evaluator.evaluate(pos)
                pos.unmakeMove()
            }
        }
        var best = 0
        var bestNoisy = Int.MIN_VALUE
        for (i in legal.indices) {
            val noisy = scores[i] + random.nextInt(-noise, noise + 1)
            if (noisy > bestNoisy) { bestNoisy = noisy; best = i }
        }
        return SearchResult(legal[best], scores[best], reached, nodes)
    }

    private fun isRepetition(ply: Int): Boolean {
        val idx = hashBase + ply
        val h = pos.hash
        val stop = maxOf(0, idx - pos.halfmove)
        var i = idx - 2
        while (i >= stop) {
            if (hashStack[i] == h) return true
            i -= 2
        }
        return false
    }

    private fun checkTime() {
        if (System.currentTimeMillis() >= deadline) stopRequested = true
    }

    private fun negamax(depthIn: Int, alphaIn: Int, beta: Int, ply: Int, allowNull: Boolean): Int {
        var depth = depthIn
        var alpha = alphaIn
        if (ply > 0) {
            if (pos.halfmove >= 100 || isRepetition(ply)) return 0
            // Mate distance pruning.
            val mateAlpha = maxOf(alpha, -MATE + ply)
            val mateBeta = minOf(beta, MATE - ply - 1)
            if (mateAlpha >= mateBeta) return mateAlpha
        }
        if ((++nodes and 2047L) == 0L) checkTime()
        if (stopRequested) return 0
        if (ply >= MAX_PLY - 1) return Evaluator.evaluate(pos)

        val inCheck = pos.inCheck()
        if (inCheck) depth++
        if (depth <= 0) return quiesce(alpha, beta, ply)

        // Transposition table probe.
        val slot = (pos.hash and TT_MASK).toInt()
        var ttBest = Move.NONE
        if (ttKey[slot] == pos.hash) {
            ttBest = ttMove[slot]
            if (ply > 0 && ttDepth[slot] >= depth) {
                val s = fromTT(ttScore[slot], ply)
                when (ttFlag[slot].toInt()) {
                    EXACT -> return s
                    LOWER -> if (s >= beta) return s
                    UPPER -> if (s <= alpha) return s
                }
            }
        }

        // Null move pruning.
        if (allowNull && !inCheck && ply > 0 && depth >= 3 && beta < MATE - 200 &&
            pos.hasNonPawnMaterial(pos.side) && Evaluator.evaluate(pos) >= beta
        ) {
            pos.makeNull()
            hashStack[hashBase + ply + 1] = pos.hash
            val r = if (depth >= 6) 3 else 2
            val s = -negamax(depth - 1 - r, -beta, -beta + 1, ply + 1, false)
            pos.unmakeMove()
            if (stopRequested) return 0
            if (s >= beta) return beta
        }

        val list = lists[ply]
        pos.generate(list)
        scoreMoves(list, ttBest, ply)

        val us = pos.side
        var legalCount = 0
        var bestScore = -INF
        var bestMove = Move.NONE
        val origAlpha = alpha

        for (i in 0 until list.size) {
            val m = list.pickNext(i)
            pos.makeMove(m)
            if (pos.isAttacked(pos.kingSq[us], us xor 1)) {
                pos.unmakeMove()
                continue
            }
            legalCount++
            hashStack[hashBase + ply + 1] = pos.hash
            val quiet = !Move.isCapture(m) && Move.promo(m) == 0
            var score: Int
            if (legalCount == 1) {
                score = -negamax(depth - 1, -beta, -alpha, ply + 1, true)
            } else {
                var r = 0
                if (depth >= 3 && quiet && !inCheck && legalCount > 3 && !pos.inCheck()) {
                    r = if (legalCount > 10 && depth >= 5) 2 else 1
                }
                score = -negamax(depth - 1 - r, -alpha - 1, -alpha, ply + 1, true)
                if (score > alpha && (r > 0 || score < beta)) {
                    score = -negamax(depth - 1, -beta, -alpha, ply + 1, true)
                }
            }
            pos.unmakeMove()
            if (stopRequested) return 0

            if (score > bestScore) {
                bestScore = score
                bestMove = m
                if (score > alpha) {
                    alpha = score
                    if (ply == 0) { rootBest = m; rootScore = score }
                    if (score >= beta) {
                        if (quiet) {
                            if (killers[ply][0] != m) { killers[ply][1] = killers[ply][0]; killers[ply][0] = m }
                            val hi = Move.from(m) * 64 + Move.to(m)
                            history[us][hi] += depth * depth
                            if (history[us][hi] > 1_000_000) for (h in history) for (k in h.indices) h[k] /= 2
                        }
                        break
                    }
                }
            }
        }

        if (legalCount == 0) return if (inCheck) -MATE + ply else 0

        val flag = when {
            bestScore <= origAlpha -> UPPER
            bestScore >= beta -> LOWER
            else -> EXACT
        }
        ttKey[slot] = pos.hash
        ttMove[slot] = bestMove
        ttScore[slot] = toTT(bestScore, ply)
        ttDepth[slot] = depth.coerceAtMost(127).toByte()
        ttFlag[slot] = flag.toByte()
        return bestScore
    }

    private fun quiesce(alphaIn: Int, beta: Int, ply: Int): Int {
        var alpha = alphaIn
        if ((++nodes and 2047L) == 0L) checkTime()
        if (stopRequested) return 0
        val stand = Evaluator.evaluate(pos)
        if (ply >= MAX_PLY - 1) return stand
        if (stand >= beta) return stand
        if (stand > alpha) alpha = stand

        val list = lists[ply]
        pos.generate(list, capturesOnly = true)
        scoreMoves(list, Move.NONE, ply)
        val us = pos.side
        for (i in 0 until list.size) {
            val m = list.pickNext(i)
            // Delta pruning: skip captures that cannot raise alpha.
            if (Move.promo(m) == 0) {
                val victim = victimValue(m)
                if (stand + victim + 200 < alpha) continue
            }
            pos.makeMove(m)
            if (pos.isAttacked(pos.kingSq[us], us xor 1)) {
                pos.unmakeMove()
                continue
            }
            val score = -quiesce(-beta, -alpha, ply + 1)
            pos.unmakeMove()
            if (stopRequested) return 0
            if (score >= beta) return score
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun victimValue(m: Int): Int {
        if (Move.flags(m) and Move.EN_PASSANT != 0) return 100
        return Evaluator.VALUE[Piece.type(pos.board[Move.to(m)])]
    }

    private fun scoreMoves(list: MoveList, ttBest: Int, ply: Int) {
        val us = pos.side
        for (i in 0 until list.size) {
            val m = list.moves[i]
            list.scores[i] = when {
                m == ttBest -> 10_000_000
                Move.isCapture(m) -> {
                    val attacker = Piece.type(pos.board[Move.from(m)])
                    1_000_000 + victimValue(m) * 10 - attacker
                }
                Move.promo(m) == Piece.QUEEN -> 900_000
                m == killers[ply][0] -> 800_000
                m == killers[ply][1] -> 700_000
                else -> history[us][Move.from(m) * 64 + Move.to(m)]
            }
        }
    }

    private fun toTT(score: Int, ply: Int): Int = when {
        score > MATE - 1000 -> score + ply
        score < -MATE + 1000 -> score - ply
        else -> score
    }

    private fun fromTT(score: Int, ply: Int): Int = when {
        score > MATE - 1000 -> score - ply
        score < -MATE + 1000 -> score + ply
        else -> score
    }

    private fun abs(x: Int) = if (x < 0) -x else x

    companion object {
        const val MATE = 30000
        const val INF = 32000
        const val MAX_PLY = 96
        private const val TT_BITS = 18
        private const val TT_SIZE = 1 shl TT_BITS
        private const val TT_MASK = (TT_SIZE - 1).toLong()
        private const val EXACT = 0
        private const val LOWER = 1
        private const val UPPER = 2
    }
}
