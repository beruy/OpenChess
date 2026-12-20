package com.berna.openchess.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Spaced-repetition state of one opening line (Leitner boxes 0–5). */
data class LineProgress(val box: Int = 0, val dueAt: Long = 0L, val reviews: Int = 0) {
    val learned: Boolean get() = reviews > 0
    val mastered: Boolean get() = box >= 4
    fun isDue(now: Long = System.currentTimeMillis()): Boolean = !learned || now >= dueAt
}

/**
 * Stores progress per line. A clean run moves a line up one box, a run with mistakes
 * sends it back to box 0. Higher boxes come back after longer intervals.
 */
class OpeningProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("opening_progress", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Map<String, LineProgress>> = _state.asStateFlow()

    private fun load(): Map<String, LineProgress> {
        val out = HashMap<String, LineProgress>()
        for ((key, value) in prefs.all) {
            val parts = (value as? String)?.split(',') ?: continue
            if (parts.size < 3) continue
            out[key] = LineProgress(parts[0].toIntOrNull() ?: 0, parts[1].toLongOrNull() ?: 0L, parts[2].toIntOrNull() ?: 0)
        }
        return out
    }

    fun get(lineId: String): LineProgress = _state.value[lineId] ?: LineProgress()

    fun record(lineId: String, mistakes: Int, now: Long = System.currentTimeMillis()) {
        val old = get(lineId)
        val box = if (mistakes == 0) (old.box + 1).coerceAtMost(5) else 0
        val p = LineProgress(box, now + INTERVALS_MS[box], old.reviews + 1)
        _state.value = _state.value + (lineId to p)
        prefs.edit().putString(lineId, "${p.box},${p.dueAt},${p.reviews}").apply()
    }

    fun reset() {
        prefs.edit().clear().apply()
        _state.value = emptyMap()
    }

    companion object {
        private const val MIN = 60_000L
        private const val DAY = 24 * 60 * MIN

        /** Box 0 comes back after 10 minutes, then 1, 3, 7, 16 and 35 days. */
        val INTERVALS_MS = longArrayOf(10 * MIN, DAY, 3 * DAY, 7 * DAY, 16 * DAY, 35 * DAY)
    }
}
