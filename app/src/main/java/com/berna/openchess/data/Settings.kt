package com.berna.openchess.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DarkMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    /** A [ThemePreset] id, or "custom" once board or pieces were changed by hand. */
    val presetId: String = "classic",
    val boardId: String = "wood",
    val piecesId: String = "classic",
    val darkMode: DarkMode = DarkMode.SYSTEM,
    val showLegalMoves: Boolean = true,
    val showCoordinates: Boolean = true,
    val highlightLastMove: Boolean = true,
    val sound: Boolean = true,
    val animateMoves: Boolean = true,
    val autoFlip: Boolean = false,
    /** Read lessons aloud: opening descriptions, study and drill moves, feedback. */
    val narration: Boolean = true,
    /** Say the computer's moves (and every move in two-player games). */
    val speakMoves: Boolean = false,
    val speechRate: Float = 1f,
    val lastLevel: Int = 3,
    /** 0 = white, 1 = black, 2 = random. */
    val lastColor: Int = 0,
    /** Last game started with super queens (queen + knight) instead of queens. */
    val lastSuperQueen: Boolean = false,
    /** Women in Physics: Marie Curie as the queen and Chien-Shiung Wu as the knight. */
    val curieQueen: Boolean = false,
    /** Physicists' duel: the women play White (light pieces) or Black. */
    val duelWomenWhite: Boolean = true,
    /** Physicists' duel: who stands for king, queen, rook, bishop, knight and super queen. */
    val duelWomen: List<String> = Duel.DEFAULT_WOMEN,
    val duelMen: List<String> = Duel.DEFAULT_MEN
) {
    val preset: ThemePreset? get() = ThemePresets.byId(presetId)
    val board: BoardTheme get() = BoardThemes.byId(boardId)
    val pieces: PieceSet
        get() = if (piecesId.startsWith("duel")) Duel.forSettings(this) else PieceSets.resolve(piecesId, curieQueen)
}

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private fun load(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            presetId = prefs.getString("preset", d.presetId) ?: d.presetId,
            boardId = prefs.getString("board", d.boardId) ?: d.boardId,
            piecesId = prefs.getString("pieces", d.piecesId) ?: d.piecesId,
            darkMode = DarkMode.entries.getOrElse(prefs.getInt("dark", 0)) { DarkMode.SYSTEM },
            showLegalMoves = prefs.getBoolean("legal", d.showLegalMoves),
            showCoordinates = prefs.getBoolean("coords", d.showCoordinates),
            highlightLastMove = prefs.getBoolean("last", d.highlightLastMove),
            sound = prefs.getBoolean("sound", d.sound),
            animateMoves = prefs.getBoolean("animate", d.animateMoves),
            autoFlip = prefs.getBoolean("autoflip", d.autoFlip),
            narration = prefs.getBoolean("narration", d.narration),
            speakMoves = prefs.getBoolean("speakmoves", d.speakMoves),
            speechRate = prefs.getFloat("speechrate", d.speechRate),
            lastLevel = prefs.getInt("level", d.lastLevel),
            lastColor = prefs.getInt("color", d.lastColor),
            lastSuperQueen = prefs.getBoolean("superqueen", d.lastSuperQueen),
            curieQueen = prefs.getBoolean("curiequeen", d.curieQueen),
            duelWomenWhite = prefs.getBoolean("duelwomenwhite", d.duelWomenWhite),
            duelWomen = Duel.parseCast(prefs.getString("duelwomen", null), women = true),
            duelMen = Duel.parseCast(prefs.getString("duelmen", null), women = false)
        )
    }

    fun update(change: (AppSettings) -> AppSettings) {
        val s = change(_state.value)
        _state.value = s
        prefs.edit()
            .putString("preset", s.presetId)
            .putString("board", s.boardId)
            .putString("pieces", s.piecesId)
            .putInt("dark", s.darkMode.ordinal)
            .putBoolean("legal", s.showLegalMoves)
            .putBoolean("coords", s.showCoordinates)
            .putBoolean("last", s.highlightLastMove)
            .putBoolean("sound", s.sound)
            .putBoolean("animate", s.animateMoves)
            .putBoolean("autoflip", s.autoFlip)
            .putBoolean("narration", s.narration)
            .putBoolean("speakmoves", s.speakMoves)
            .putFloat("speechrate", s.speechRate)
            .putInt("level", s.lastLevel)
            .putInt("color", s.lastColor)
            .putBoolean("superqueen", s.lastSuperQueen)
            .putBoolean("curiequeen", s.curieQueen)
            .putBoolean("duelwomenwhite", s.duelWomenWhite)
            .putString("duelwomen", s.duelWomen.joinToString(","))
            .putString("duelmen", s.duelMen.joinToString(","))
            .apply()
    }

    fun applyPreset(p: ThemePreset) = update { it.copy(presetId = p.id, boardId = p.boardId, piecesId = p.piecesId) }

    fun setBoard(id: String) = update { s ->
        val preset = ThemePresets.all.firstOrNull { it.boardId == id && it.piecesId == s.piecesId }
        s.copy(boardId = id, presetId = preset?.id ?: "custom")
    }

    fun setPieces(id: String) = update { s ->
        val preset = ThemePresets.all.firstOrNull { it.boardId == s.boardId && it.piecesId == id }
        s.copy(piecesId = id, presetId = preset?.id ?: "custom")
    }
}
