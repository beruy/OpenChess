package com.berna.openchess.data

import android.content.Context
import com.berna.openchess.tri.TriRules
import org.json.JSONArray
import org.json.JSONObject

data class SavedTriGame(
    val rules: TriRules,
    val mode: GameMode,
    val humanColor: Int,
    val level: Int,
    val moves: List<Int>,
    val flipped: Boolean,
    val resignedBy: Int
)

/** The Tri-Level game in progress and the choices made in its new-game dialog. */
class TriGameStore(context: Context) {
    private val prefs = context.getSharedPreferences("tri_game", Context.MODE_PRIVATE)

    fun save(g: SavedTriGame) {
        val o = JSONObject()
            .put("rules", g.rules.name)
            .put("mode", g.mode.name)
            .put("human", g.humanColor)
            .put("level", g.level)
            .put("moves", JSONArray(g.moves))
            .put("flipped", g.flipped)
            .put("resigned", g.resignedBy)
        prefs.edit().putString("game", o.toString()).apply()
    }

    fun load(): SavedTriGame? {
        val text = prefs.getString("game", null) ?: return null
        return try {
            val o = JSONObject(text)
            val arr = o.getJSONArray("moves")
            SavedTriGame(
                rules = TriRules.valueOf(o.getString("rules")),
                mode = GameMode.valueOf(o.getString("mode")),
                humanColor = o.getInt("human"),
                level = o.getInt("level"),
                moves = (0 until arr.length()).map { arr.getInt(it) },
                flipped = o.optBoolean("flipped"),
                resignedBy = o.optInt("resigned", -1)
            )
        } catch (e: Exception) {
            null
        }
    }

    var lastRules: TriRules
        get() = runCatching { TriRules.valueOf(prefs.getString("lastRules", null) ?: "") }.getOrDefault(TriRules.FEDERATION)
        set(v) = prefs.edit().putString("lastRules", v.name).apply()

    var lastLevel: Int
        get() = prefs.getInt("lastLevel", 3)
        set(v) = prefs.edit().putInt("lastLevel", v).apply()

    var lastColor: Int
        get() = prefs.getInt("lastColor", 0)
        set(v) = prefs.edit().putInt("lastColor", v).apply()

    /** The 3D view in the middle (playable), with the flat levels small at the side. */
    var main3d: Boolean
        get() = prefs.getBoolean("main3d", false)
        set(v) = prefs.edit().putBoolean("main3d", v).apply()
}
