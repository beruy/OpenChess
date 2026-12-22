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
    val duelMen: List<String> = Duel.DEFAULT_MEN,
    /** Nobel laureates series: who stands for king, queen, rook, bishop, knight and super queen. */
    val nobelWhite: List<String> = Nobel.DEFAULT_WHITE,
    val nobelBlack: List<String> = Nobel.DEFAULT_BLACK,
    /** Games won against the computer at each level (index 0 = level 1). */
    val levelWins: List<Int> = List(10) { 0 },
    /** Debug builds only: every level and the Nobel series open. */
    val unlockAll: Boolean = false,
    /** Stockholm board: draw its frame with gold stars and laurels (the squares get smaller). */
    val stockholmFrame: Boolean = false
) {
    val preset: ThemePreset? get() = ThemePresets.byId(presetId)
    val board: BoardTheme get() = BoardThemes.byId(boardId)
    val pieces: PieceSet
        get() = when {
            piecesId == Nobel.PIECES_ID -> if (nobelUnlocked) Nobel.forSettings(this) else PieceSets.byId("classic")
            piecesId.startsWith("duel") -> Duel.forSettings(this)
            else -> PieceSets.resolve(piecesId, curieQueen)
        }

    fun winsAt(level: Int): Int = levelWins.getOrElse(level - 1) { 0 }

    /** The highest level that may be played: each level opens after [WINS_TO_PASS] wins at the one before. */
    val maxLevel: Int
        get() = if (unlockAll) 10 else (1..9).firstOrNull { winsAt(it) < WINS_TO_PASS } ?: 10

    /** The Nobel laureates series opens after [WINS_TO_PASS] wins at level [NOBEL_LEVEL]. */
    val nobelUnlocked: Boolean get() = unlockAll || winsAt(NOBEL_LEVEL) >= WINS_TO_PASS

    companion object {
        const val WINS_TO_PASS = 3
        const val NOBEL_LEVEL = 5
    }
}

/** What a win against the computer changed, for the result dialog. */
data class ProgressNews(val level: Int, val wins: Int, val levelOpened: Int?, val nobelOpened: Boolean) {
    val text: String
        get() = when {
            nobelOpened -> "Level $level passed. The Nobel laureates pieces are now open: choose them in Settings."
            levelOpened != null -> "Level $level passed. Level $levelOpened is now open."
            wins < AppSettings.WINS_TO_PASS -> "Win $wins of ${AppSettings.WINS_TO_PASS} at level $level."
            else -> "$wins wins at level $level."
        }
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
            duelMen = Duel.parseCast(prefs.getString("duelmen", null), women = false),
            nobelWhite = Nobel.parseCast(prefs.getString("nobelwhite", null), white = true),
            nobelBlack = Nobel.parseCast(prefs.getString("nobelblack", null), white = false),
            levelWins = parseWins(prefs.getString("levelwins", null)),
            unlockAll = prefs.getBoolean("unlockall", false),
            stockholmFrame = prefs.getBoolean("stockholmframe", false)
        )
    }

    private fun parseWins(text: String?): List<Int> {
        val n = text?.split(',')?.map { it.toIntOrNull() ?: 0 } ?: emptyList()
        return List(10) { n.getOrElse(it) { 0 }.coerceAtLeast(0) }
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
            .putString("nobelwhite", s.nobelWhite.joinToString(","))
            .putString("nobelblack", s.nobelBlack.joinToString(","))
            .putString("levelwins", s.levelWins.joinToString(","))
            .putBoolean("unlockall", s.unlockAll)
            .putBoolean("stockholmframe", s.stockholmFrame)
            .apply()
    }

    /** Counts a win against the computer at [level] and says what it opened. */
    fun recordWin(level: Int): ProgressNews {
        val before = _state.value
        val n = level.coerceIn(1, 10)
        update { s -> s.copy(levelWins = s.levelWins.mapIndexed { i, w -> if (i == n - 1) w + 1 else w }) }
        val after = _state.value
        return ProgressNews(
            level = n,
            wins = after.winsAt(n),
            levelOpened = if (after.maxLevel > before.maxLevel) after.maxLevel else null,
            nobelOpened = after.nobelUnlocked && !before.nobelUnlocked
        )
    }

    fun resetProgress() = update { s ->
        val locked = s.copy(levelWins = List(10) { 0 })
        // Without the Nobel series, fall back to the classic pieces.
        if (s.piecesId == Nobel.PIECES_ID && !locked.nobelUnlocked) locked.copy(piecesId = "classic", presetId = "classic") else locked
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
