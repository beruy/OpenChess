package com.berna.openchess.data

import com.berna.openchess.chess.Piece
import com.berna.openchess.chess.SpokenMoves

/** One piece of speech. The app plays a recorded Kokoro clip for it when one exists. */
sealed interface Say {
    /** A sentence; its clip key is "text:" + text. */
    data class Text(val text: String) : Say

    /** A move in SAN; key "move:" + san, or built from move fragments. */
    data class MoveSan(val san: String) : Say

    /** A move number; key "num:" + n. */
    data class Num(val n: Int) : Say
}

/**
 * What the app says, as lists of [Say]. The texts here must match tools/make_voice.py,
 * which records them; anything without a recording is read by the device's voice.
 */
object SpeechScript {
    const val KEY_IDEAS = "Key ideas."
    const val CORRECT = "Correct."
    const val WRONG = "Not this move. Try again."
    const val WRONG_SHOWN = "Not this move. The arrow shows the right one."
    const val THE_MOVE_IS = "The move is"
    const val PERFECT = "Perfect! Line complete."
    const val WITH_MISTAKES = "Line complete with mistakes. It will come back soon."
    const val WELCOME = "Welcome to OpenChess."

    fun cleanName(name: String): String = name.replace(" (", ", ").replace("(", "").replace(")", "")

    fun linesCount(n: Int): String = if (n == 1) "This opening has one line." else "This opening has $n lines."

    fun opening(op: Opening): List<Say> {
        val out = ArrayList<Say>()
        out.add(Say.Text(cleanName(op.name)))
        out.add(Say.Text(if (op.side == Piece.WHITE) "You play White." else "You play Black."))
        out.add(Say.Text(op.summary))
        if (op.ideas.isNotEmpty()) {
            out.add(Say.Text(KEY_IDEAS))
            for (idea in op.ideas) out.add(Say.Text(idea))
        }
        out.add(Say.Text(linesCount(op.lines.size)))
        return out
    }

    /** Moves [from] until [to] (plies, from 0), with a number before each White move. */
    fun moves(moves: List<String>, from: Int = 0, to: Int = moves.size): List<Say> {
        val out = ArrayList<Say>()
        for (i in from until to.coerceAtMost(moves.size)) {
            if (i % 2 == 0) out.add(Say.Num(i / 2 + 1))
            out.add(Say.MoveSan(moves[i]))
        }
        return out
    }

    fun line(line: OpeningLine): List<Say> {
        val out = ArrayList<Say>()
        out.add(Say.Text(line.name))
        out.addAll(moves(line.moves))
        if (line.note.isNotBlank()) out.add(Say.Text(line.note))
        return out
    }

    /** Said when Study reaches position [n] (1-based): that move, and the note after the last one. */
    fun studyStep(line: OpeningLine, n: Int): List<Say> {
        val out = ArrayList(moves(line.moves, n - 1, n))
        if (n == line.moves.size && line.note.isNotBlank()) out.add(Say.Text(line.note))
        return out
    }

    fun text(vararg t: String): List<Say> = t.map { Say.Text(it) }

    /** The same speech as plain text, for the device's own voice. */
    fun plain(items: List<Say>): String = items.joinToString(" ") {
        when (it) {
            is Say.Text -> it.text.let { t -> if (t.endsWith(".") || t.endsWith("!") || t.endsWith("?")) t else "$t." }
            is Say.MoveSan -> SpokenMoves.san(it.san) + "."
            is Say.Num -> "${it.n}."
        }
    }
}
