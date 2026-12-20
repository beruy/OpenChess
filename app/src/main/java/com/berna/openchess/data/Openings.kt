package com.berna.openchess.data

import android.content.Context
import com.berna.openchess.chess.Piece
import org.json.JSONObject

data class OpeningCategory(val id: String, val name: String, val blurb: String)

data class OpeningLine(
    val id: String,
    val name: String,
    val moves: List<String>,
    val note: String,
    val openingId: String
)

data class Opening(
    val id: String,
    val name: String,
    val eco: String,
    val categoryId: String,
    /** The side the learner plays in this opening: Piece.WHITE or Piece.BLACK. */
    val side: Int,
    val summary: String,
    val ideas: List<String>,
    val lines: List<OpeningLine>
)

/**
 * The opening library, read from assets/openings.json. New content only needs a new
 * entry in that file (check it with tools/check_openings.py).
 */
class OpeningLibrary(val categories: List<OpeningCategory>, val openings: List<Opening>) {
    private val byId = openings.associateBy { it.id }
    private val linesById = openings.flatMap { it.lines }.associateBy { it.id }

    val allLines: List<OpeningLine> get() = linesById.values.toList()

    fun opening(id: String): Opening? = byId[id]
    fun line(id: String): OpeningLine? = linesById[id]
    fun openingOf(line: OpeningLine): Opening? = byId[line.openingId]
    fun inCategory(categoryId: String): List<Opening> = openings.filter { it.categoryId == categoryId }

    /**
     * Names the opening played so far from the lines sharing the longest start with [sans].
     * When several openings match equally, their common name (e.g. "Sicilian") is used.
     * Traps are skipped because their names describe a blunder, not an opening.
     */
    fun identify(sans: List<String>): String? {
        if (sans.size < 2) return null
        val played = sans.map { strip(it) }
        var bestLen = 0
        val best = ArrayList<Pair<Opening, OpeningLine>>()
        for (op in openings) {
            if (op.categoryId == "traps") continue
            for (line in op.lines) {
                var n = 0
                while (n < played.size && n < line.moves.size && strip(line.moves[n]) == played[n]) n++
                // The game must not have left the line before the line ends.
                if (n < 2 || (n < played.size && n < line.moves.size)) continue
                if (n > bestLen) { bestLen = n; best.clear() }
                if (n == bestLen) best.add(op to line)
            }
        }
        if (best.isEmpty()) return generic(played)
        val ops = best.map { it.first }.distinct()
        return when {
            best.size == 1 && bestLen >= 6 -> "${best[0].first.name} — ${best[0].second.name}"
            ops.size == 1 -> ops[0].name
            else -> {
                val words = ops.map { it.name.split(' ') }
                val prefix = ArrayList<String>()
                for ((i, w) in words[0].withIndex()) {
                    if (words.all { it.getOrNull(i) == w }) prefix.add(w) else break
                }
                val common = prefix.joinToString(" ")
                val broad = generic(played)
                when {
                    prefix.isEmpty() -> broad
                    broad != null && broad.startsWith(common) -> broad
                    else -> common
                }
            }
        }
    }

    /** Broad names for the first moves, used when no single opening fits yet. */
    private fun generic(played: List<String>): String? {
        var name: String? = null
        for (n in 1..minOf(4, played.size)) {
            GENERIC_NAMES[played.subList(0, n).joinToString(" ")]?.let { name = it }
        }
        return name
    }

    private fun strip(s: String) = s.trimEnd('+', '#', '!', '?')

    companion object {
        private val GENERIC_NAMES = mapOf(
            "e4" to "King's Pawn Opening",
            "e4 e5" to "King's Pawn Game",
            "e4 e5 Nf3" to "King's Knight Opening",
            "e4 e5 Nf3 Nc6" to "King's Knight Opening",
            "e4 c5" to "Sicilian Defence",
            "e4 e6" to "French Defence",
            "e4 c6" to "Caro-Kann Defence",
            "d4" to "Queen's Pawn Opening",
            "d4 d5" to "Queen's Pawn Game",
            "d4 d5 c4" to "Queen's Gambit",
            "d4 Nf6" to "Indian Defence",
            "d4 Nf6 c4" to "Indian Defence",
            "c4" to "English Opening",
            "Nf3" to "Réti Opening"
        )

        fun load(context: Context): OpeningLibrary {
            val text = context.assets.open("openings.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parse(text)
        }

        fun parse(json: String): OpeningLibrary {
            val root = JSONObject(json)
            val cats = root.getJSONArray("categories").let { arr ->
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    OpeningCategory(o.getString("id"), o.getString("name"), o.optString("blurb"))
                }
            }
            val ops = root.getJSONArray("openings").let { arr ->
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val id = o.getString("id")
                    val ideasArr = o.optJSONArray("ideas")
                    val ideas = if (ideasArr == null) emptyList() else (0 until ideasArr.length()).map { ideasArr.getString(it) }
                    val linesArr = o.getJSONArray("lines")
                    val lines = (0 until linesArr.length()).map { j ->
                        val l = linesArr.getJSONObject(j)
                        OpeningLine(
                            id = l.getString("id"),
                            name = l.getString("name"),
                            moves = l.getString("moves").trim().split(Regex("\\s+")),
                            note = l.optString("note"),
                            openingId = id
                        )
                    }
                    Opening(
                        id = id,
                        name = o.getString("name"),
                        eco = o.optString("eco"),
                        categoryId = o.getString("category"),
                        side = if (o.optString("side") == "black") Piece.BLACK else Piece.WHITE,
                        summary = o.optString("summary"),
                        ideas = ideas,
                        lines = lines
                    )
                }
            }
            return OpeningLibrary(cats, ops)
        }
    }
}
