package com.berna.openchess.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import com.berna.openchess.OpenChessApp
import com.berna.openchess.audio.Narrator
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.Say
import com.berna.openchess.data.PieceSet

@Composable
fun PieceImage(pieces: PieceSet, piece: Int, size: Dp, modifier: Modifier = Modifier) {
    val res = LocalContext.current.resources
    val bitmap = remember(pieces.id, piece) { PieceBitmaps.get(res, pieces, piece) }
    Image(
        bitmap = bitmap,
        contentDescription = pieceName(piece),
        modifier = modifier.size(size),
        filterQuality = FilterQuality.High
    )
}

fun pieceName(piece: Int): String {
    val color = if (Piece.color(piece) == Piece.WHITE) "White" else "Black"
    val type = when (Piece.type(piece)) {
        Piece.PAWN -> "pawn"
        Piece.KNIGHT -> "knight"
        Piece.BISHOP -> "bishop"
        Piece.ROOK -> "rook"
        Piece.QUEEN -> "queen"
        Piece.KING -> "king"
        Piece.AMAZON -> "super queen"
        else -> ""
    }
    return "$color $type"
}

/** A row with a back arrow, a title and optional actions on the right. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}

/** Small row of captured pieces with a "+N" material count. */
@Composable
fun CapturedRow(pieces: PieceSet, color: Int, types: List<Int>, advantage: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
        for (t in types) PieceImage(pieces, Piece.make(color, t), 20.dp)
        if (advantage > 0) {
            Spacer(Modifier.width(10.dp))
            Text("+$advantage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PromotionDialog(pieces: PieceSet, color: Int, onChoose: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Promote to") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (t in listOf(Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onChoose(t) }
                    ) {
                        PieceImage(pieces, Piece.make(color, t), 64.dp, Modifier.padding(6.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** "Listen" reads [text] aloud; while anything is being read the button becomes "Stop". */
@Composable
fun ListenButton(narrator: Narrator, label: String = "Listen", modifier: Modifier = Modifier, text: () -> List<Say>) {
    val status by narrator.status.collectAsState()
    val speaking by narrator.speaking.collectAsState()
    FilledTonalButton(
        onClick = { if (speaking) narrator.stop() else narrator.speak(text()) },
        enabled = status == Narrator.Status.READY,
        modifier = modifier
    ) {
        Icon(if (speaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (speaking) "Stop" else label)
    }
}

/** A small speaker icon that reads [text] aloud. */
@Composable
fun SpeakIcon(narrator: Narrator, description: String, text: () -> List<Say>) {
    val status by narrator.status.collectAsState()
    IconButton(onClick = { narrator.speak(text()) }, enabled = status == Narrator.Status.READY) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = description)
    }
}

/** A checkbox with its label; the whole row is clickable. */
@Composable
fun CheckLabel(label: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onChange(!checked) }
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * "Speech" and "Sound effects" checkboxes. In games, Speech means announcing moves;
 * elsewhere it means reading lessons aloud.
 */
@Composable
fun AudioCheckboxes(app: OpenChessApp, games: Boolean, modifier: Modifier = Modifier) {
    val s by app.settings.state.collectAsState()
    val speech = if (games) s.speakMoves else s.narration
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CheckLabel("Speech", speech) { v ->
            app.settings.update { if (games) it.copy(speakMoves = v) else it.copy(narration = v) }
            if (!v) app.narrator.stop()
        }
        CheckLabel("Sound effects", s.sound) { v -> app.settings.update { it.copy(sound = v) } }
    }
}
