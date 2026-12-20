package com.berna.openchess.engine

import com.berna.openchess.chess.Game
import com.berna.openchess.chess.Move
import com.berna.openchess.chess.Notation
import kotlin.random.Random

/** One difficulty level of the computer opponent. */
data class Level(
    val number: Int,
    val name: String,
    val maxDepth: Int,
    val timeMs: Long,
    /** Random noise added to each root move's score, in centipawns (0 = best move). */
    val noise: Int,
    /** Chance of playing a random legal move instead of searching. */
    val blunderChance: Double,
    val useBook: Boolean
)

object Levels {
    val all = listOf(
        Level(1, "Newcomer", 1, 300, 350, 0.30, false),
        Level(2, "Beginner", 1, 400, 200, 0.15, true),
        Level(3, "Novice", 2, 500, 120, 0.08, true),
        Level(4, "Casual", 2, 700, 70, 0.04, true),
        Level(5, "Intermediate", 3, 900, 40, 0.02, true),
        Level(6, "Club player", 4, 1200, 20, 0.0, true),
        Level(7, "Strong club player", 5, 1500, 0, 0.0, true),
        Level(8, "Expert", 7, 2500, 0, 0.0, true),
        Level(9, "Master", 12, 4000, 0, 0.0, true),
        Level(10, "Grandmaster", 64, 7000, 0, 0.0, true)
    )

    fun get(n: Int): Level = all[(n - 1).coerceIn(0, all.size - 1)]
}

/**
 * Opening book built from the app's opening lines: if the game so far matches the start of
 * one or more lines, the next moves of those lines are the candidates.
 */
class OpeningBook(lines: List<List<String>>) {
    private val next = HashMap<String, MutableSet<String>>()

    init {
        for (line in lines) {
            for (i in line.indices) {
                val key = line.subList(0, i).joinToString(" ") { strip(it) }
                next.getOrPut(key) { LinkedHashSet() }.add(strip(line[i]))
            }
        }
    }

    fun candidates(sans: List<String>): List<String> =
        next[sans.joinToString(" ") { strip(it) }]?.toList() ?: emptyList()

    private fun strip(s: String) = s.trimEnd('+', '#', '!', '?')
}

/** Picks moves for the computer side. Blocking: call from a background thread. */
class ComputerPlayer(private val book: OpeningBook?) {
    private val search = Search()

    fun chooseMove(game: Game, level: Level, random: Random = Random.Default): Int {
        val legal = game.legalMoves()
        if (legal.isEmpty()) return Move.NONE

        if (level.useBook && book != null && game.isStandardStart && game.ply < 24) {
            val options = book.candidates(game.sans)
            if (options.isNotEmpty()) {
                val m = Notation.parse(game.position, options[random.nextInt(options.size)])
                if (m != Move.NONE) return m
            }
        }
        if (random.nextDouble() < level.blunderChance) return legal[random.nextInt(legal.size)]

        val result = search.think(
            game.position, game.hashes, level.maxDepth, level.timeMs, level.noise, random
        )
        return if (result.move != Move.NONE) result.move else legal[0]
    }

    /** A strong suggestion for the side to move, used for hints. */
    fun hint(game: Game, timeMs: Long = 1500): Int {
        val legal = game.legalMoves()
        if (legal.isEmpty()) return Move.NONE
        val result = search.think(game.position, game.hashes, 64, timeMs)
        return if (result.move != Move.NONE) result.move else legal[0]
    }

    fun analyse(game: Game, depth: Int, timeMs: Long): SearchResult =
        search.think(game.position, game.hashes, depth, timeMs)

    fun stop() = search.stop()
}
