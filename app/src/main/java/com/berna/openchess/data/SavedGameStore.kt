package com.berna.openchess.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class GameMode { COMPUTER, TWO_PLAYERS }

data class SavedGame(
    val mode: GameMode,
    val humanColor: Int,
    val level: Int,
    val startFen: String,
    /** Moves in UCI notation (e2e4, e7e8q). */
    val moves: List<String>,
    val flipped: Boolean,
    val resignedBy: Int
)

/** Keeps the game in progress so it can be continued after the app is closed. */
class SavedGameStore(context: Context) {
    private val prefs = context.getSharedPreferences("saved_game", Context.MODE_PRIVATE)

    fun save(g: SavedGame) {
        val o = JSONObject()
            .put("mode", g.mode.name)
            .put("human", g.humanColor)
            .put("level", g.level)
            .put("fen", g.startFen)
            .put("moves", JSONArray(g.moves))
            .put("flipped", g.flipped)
            .put("resigned", g.resignedBy)
        prefs.edit().putString("game", o.toString()).apply()
    }

    fun load(): SavedGame? {
        val text = prefs.getString("game", null) ?: return null
        return try {
            val o = JSONObject(text)
            val arr = o.getJSONArray("moves")
            SavedGame(
                mode = GameMode.valueOf(o.getString("mode")),
                humanColor = o.getInt("human"),
                level = o.getInt("level"),
                startFen = o.getString("fen"),
                moves = (0 until arr.length()).map { arr.getString(it) },
                flipped = o.optBoolean("flipped"),
                resignedBy = o.optInt("resigned", -1)
            )
        } catch (e: Exception) {
            null
        }
    }

    fun clear() {
        prefs.edit().remove("game").apply()
    }
}
