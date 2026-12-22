package com.berna.openchess.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.ui.draw.alpha
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.Nobel
import com.berna.openchess.engine.Levels
import com.berna.openchess.OpenChessApp
import com.berna.openchess.audio.Narrator
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.SpeechScript
import com.berna.openchess.data.BoardStyle
import com.berna.openchess.data.BoardTheme
import com.berna.openchess.data.BoardThemes
import com.berna.openchess.data.DarkMode
import com.berna.openchess.data.PieceSets
import com.berna.openchess.data.ThemePreset
import com.berna.openchess.data.ThemePresets
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.components.CheckLabel
import com.berna.openchess.ui.components.ListenButton
import com.berna.openchess.ui.components.PieceImage
import com.berna.openchess.ui.components.ScreenHeader
import com.berna.openchess.ui.components.WhoIsWho
import com.berna.openchess.ui.components.hasWhoIsWho

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: OpenChessApp, nav: Navigator) {
    val s by app.settings.state.collectAsState()
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }
    var confirmProgressReset by remember { mutableStateOf(false) }
    var confirmFrame by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Themes and settings", onBack = { nav.back() })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Section("Themes")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (p in ThemePresets.all) {
                    val locked = p.piecesId == Nobel.PIECES_ID && !s.nobelUnlocked
                    PresetCard(p, s.presetId == p.id, locked) { if (!locked) app.settings.applyPreset(p) }
                }
            }
            if (s.presetId == "custom") {
                Text("Custom mix of board and pieces.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Section("Board")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (b in BoardThemes.all) BoardSwatch(b, s.boardId == b.id) { app.settings.setBoard(b.id) }
            }
            if (s.board.style == BoardStyle.STOCKHOLM) {
                Toggle("Show the Stockholm frame (gold stars and laurels)", s.stockholmFrame) { v ->
                    if (v) confirmFrame = true else app.settings.update { it.copy(stockholmFrame = false) }
                }
            }

            Section("Pieces")
            for (set in PieceSets.all) {
                val chosen = s.piecesId == set.id
                val locked = set.id == Nobel.PIECES_ID && !s.nobelUnlocked
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    border = if (chosen) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !locked) { app.settings.setPieces(set.id) }
                ) {
                    Column(Modifier.padding(12.dp).alpha(if (locked) 0.55f else 1f)) {
                        Text(set.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (locked) LockedNote(s)
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                            for (t in listOf(Piece.KING, Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT, Piece.PAWN, Piece.AMAZON)) {
                                PieceImage(set, Piece.make(Piece.WHITE, t), 48.dp)
                            }
                            Spacer(Modifier.width(8.dp))
                            for (t in listOf(Piece.KING, Piece.QUEEN, Piece.KNIGHT)) {
                                PieceImage(set, Piece.make(Piece.BLACK, t), 48.dp)
                            }
                        }
                        Text("${set.author} · ${set.license}", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (hasWhoIsWho(s.piecesId)) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Who is who", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        WhoIsWho(app)
                    }
                }
            }

            Section("Appearance")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((mode, label) in listOf(DarkMode.SYSTEM to "System", DarkMode.LIGHT to "Light", DarkMode.DARK to "Dark")) {
                    FilterChip(selected = s.darkMode == mode, onClick = { app.settings.update { it.copy(darkMode = mode) } },
                        label = { Text(label) })
                }
            }

            Section("Board options")
            Toggle("Show legal moves", s.showLegalMoves) { v -> app.settings.update { it.copy(showLegalMoves = v) } }
            Toggle("Show coordinates", s.showCoordinates) { v -> app.settings.update { it.copy(showCoordinates = v) } }
            Toggle("Highlight the last move", s.highlightLastMove) { v -> app.settings.update { it.copy(highlightLastMove = v) } }
            Toggle("Animate moves", s.animateMoves) { v -> app.settings.update { it.copy(animateMoves = v) } }
            Toggle("Flip board after each move (two players)", s.autoFlip) { v -> app.settings.update { it.copy(autoFlip = v) } }

            Section("Speech and sound effects")
            val voiceStatus by app.narrator.status.collectAsState()
            CheckLabel("Speech in lessons (openings, study and drills)", s.narration) { v ->
                app.settings.update { it.copy(narration = v) }
                if (!v) app.narrator.stop()
            }
            CheckLabel("Speech in games (announce moves and results)", s.speakMoves) { v ->
                app.settings.update { it.copy(speakMoves = v) }
                if (!v) app.narrator.stop()
            }
            CheckLabel("Sound effects (pieces, captures, check, end of game)", s.sound) { v ->
                app.settings.update { it.copy(sound = v) }
            }
            Text("Speaking speed", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((rate, label) in listOf(0.8f to "Slow", 1f to "Normal", 1.25f to "Fast")) {
                    FilterChip(
                        selected = s.speechRate == rate,
                        onClick = { app.settings.update { it.copy(speechRate = rate) }; app.narrator.rate = rate },
                        label = { Text(label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ListenButton(app.narrator, "Test the voice") {
                    SpeechScript.text(SpeechScript.WELCOME) + SpeechScript.moves(listOf("e4", "e5", "Nf3", "Nc6", "Bb5"))
                }
                OutlinedButton(onClick = {
                    try {
                        context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Voice settings") }
            }
            Text(
                when (voiceStatus) {
                    Narrator.Status.READY -> if (app.narrator.hasRecordings)
                        "Lessons use a recorded natural voice (Kokoro). Anything without a recording, such as " +
                            "unusual moves, is read by the device's own voice, which you can change in Voice settings."
                    else "The device's own text-to-speech voice is used; it works offline."
                    Narrator.Status.STARTING -> "Starting the voice…"
                    Narrator.Status.UNAVAILABLE -> "No English text-to-speech voice was found. Install one in Voice settings " +
                        "(for example Speech Services by Google), then restart the app."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Section("Progress against the computer")
            ProgressTable(s)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirmProgressReset = true }) { Text("Reset level progress") }
            }
            val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (debuggable) {
                Toggle("Open every level and the Nobel pieces (debug builds only)", s.unlockAll) { v ->
                    app.settings.update { it.copy(unlockAll = v) }
                }
            }

            Section("Opening practice")
            OutlinedButton(onClick = { confirmReset = true }) { Text("Reset opening progress") }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmFrame) {
        AlertDialog(
            onDismissRequest = { confirmFrame = false },
            title = { Text("Show the Stockholm frame?") },
            text = {
                Text(
                    "A night-blue frame with gold stars and laurel branches is drawn around the board. " +
                        "It takes about 16% of the board's width, so the squares and pieces get smaller. " +
                        "You can turn it off here at any time."
                )
            },
            confirmButton = {
                Button(onClick = { app.settings.update { it.copy(stockholmFrame = true) }; confirmFrame = false }) { Text("Show the frame") }
            },
            dismissButton = { TextButton(onClick = { confirmFrame = false }) { Text("Cancel") } }
        )
    }

    if (confirmProgressReset) {
        AlertDialog(
            onDismissRequest = { confirmProgressReset = false },
            title = { Text("Reset level progress?") },
            text = { Text("All wins are forgotten: only level 1 stays open, and the Nobel laureates pieces lock again.") },
            confirmButton = { Button(onClick = { app.settings.resetProgress(); confirmProgressReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmProgressReset = false }) { Text("Cancel") } }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset opening progress?") },
            text = { Text("All lines go back to \"not started\". This cannot be undone.") },
            confirmButton = { Button(onClick = { app.progress.reset(); confirmReset = false }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Section(title: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        HorizontalDivider(Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!value) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@Composable
private fun MiniBoard(theme: BoardTheme, modifier: Modifier) {
    Canvas(modifier) {
        val sq = size.width / 4f
        val rows = (size.height / sq).toInt().coerceAtLeast(1)
        for (y in 0 until rows) for (x in 0 until 4) {
            drawRect(if ((x + y) % 2 == 0) theme.light else theme.dark, Offset(x * sq, y * sq), Size(sq, sq))
        }
    }
}

@Composable
private fun PresetCard(p: ThemePreset, chosen: Boolean, locked: Boolean, onClick: () -> Unit) {
    val board = BoardThemes.byId(p.boardId)
    val pieces = PieceSets.byId(p.piecesId)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        border = if (chosen) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .widthIn(min = 150.dp, max = 220.dp)
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(10.dp).alpha(if (locked) 0.55f else 1f)) {
            Box(Modifier.size(width = 196.dp, height = 98.dp)) {
                MiniBoard(board, Modifier.size(196.dp, 98.dp).background(board.dark, RoundedCornerShape(8.dp)))
                Row(Modifier.padding(top = 25.dp, start = 4.dp)) {
                    PieceImage(pieces, Piece.make(Piece.WHITE, Piece.KING), 46.dp)
                    PieceImage(pieces, Piece.make(Piece.WHITE, Piece.QUEEN), 46.dp)
                    PieceImage(pieces, Piece.make(Piece.BLACK, Piece.KNIGHT), 46.dp)
                    PieceImage(pieces, Piece.make(Piece.BLACK, Piece.PAWN), 46.dp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(p.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(196.dp))
            if (locked) Text("🔒 Locked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun LockedNote(s: AppSettings) {
    val need = AppSettings.WINS_TO_PASS
    Text(
        "🔒 Opens after $need wins against the computer at level ${AppSettings.NOBEL_LEVEL} " +
            "(${minOf(s.winsAt(AppSettings.NOBEL_LEVEL), need)} of $need so far).",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/** Each level with its wins: passed, open, or still locked. */
@Composable
private fun ProgressTable(s: AppSettings) {
    val need = AppSettings.WINS_TO_PASS
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Each level opens after $need wins at the level before. $need wins at level ${AppSettings.NOBEL_LEVEL} " +
                "also open the Nobel laureates pieces. Wins in ordinary chess and in Tri-Level Chess both count.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        for (lv in Levels.all) {
            val wins = s.winsAt(lv.number)
            val state = when {
                lv.number > s.maxLevel -> "🔒 locked"
                wins >= need -> "✓ passed · $wins wins"
                else -> "open · $wins of $need wins"
            }
            Row(Modifier.fillMaxWidth()) {
                Text("Level ${lv.number}: ${lv.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(state, style = MaterialTheme.typography.bodyMedium,
                    color = if (lv.number > s.maxLevel) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
            }
        }
        Text(
            if (s.nobelUnlocked) "Nobel laureates pieces: open." else "Nobel laureates pieces: 🔒 locked.",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun BoardSwatch(b: BoardTheme, chosen: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(96.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(if (chosen) 3.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        ) {
            MiniBoard(b, Modifier.size(80.dp))
        }
        Text(b.name, style = MaterialTheme.typography.labelSmall, maxLines = 2,
            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
    }
}
