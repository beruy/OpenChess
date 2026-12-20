package com.berna.openchess.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.berna.openchess.OpenChessApp
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.Duel
import com.berna.openchess.data.DuelPerson
import com.berna.openchess.data.physicsLegend

fun roleName(type: Int): String = when (type) {
    Piece.KING -> "King"
    Piece.QUEEN -> "Queen"
    Piece.ROOK -> "Rook"
    Piece.BISHOP -> "Bishop"
    Piece.KNIGHT -> "Knight"
    Piece.PAWN -> "Pawn"
    Piece.AMAZON -> "Super queen"
    else -> ""
}

/** True when the chosen piece set has scientists to explain. */
fun hasWhoIsWho(piecesId: String): Boolean = physicsLegend(piecesId) != null || piecesId.startsWith("duel")

/**
 * Which scientist each piece is, with both colours of the piece and a line about their
 * work. In Women in Physics, two checkboxes choose who is the queen and who the knight.
 */
@Composable
fun WhoIsWho(app: OpenChessApp, modifier: Modifier = Modifier) {
    val s by app.settings.state.collectAsState()
    if (s.piecesId.startsWith("duel")) {
        DuelSetup(app, s, modifier)
        return
    }
    val legend = physicsLegend(s.piecesId, s.curieQueen) ?: return
    val pieces = s.pieces
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (s.piecesId.startsWith("physw") || s.piecesId.startsWith("colwomen")) {
            Text("Queen and knight", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            CheckLabel("Chien-Shiung Wu as the queen, Marie Curie as the knight", !s.curieQueen) { v ->
                app.settings.update { it.copy(curieQueen = !v) }
            }
            CheckLabel("Marie Curie as the queen, Chien-Shiung Wu as the knight", s.curieQueen) { v ->
                app.settings.update { it.copy(curieQueen = v) }
            }
        }
        for (e in legend) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PieceImage(pieces, Piece.make(Piece.WHITE, e.type), 52.dp)
                PieceImage(pieces, Piece.make(Piece.BLACK, e.type), 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${roleName(e.type)}: ${e.who}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(e.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            "Each piece also carries its chess symbol, so the type is always clear.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun WhoIsWhoDialog(app: OpenChessApp, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Who is who") },
        text = {
            WhoIsWho(app, Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()))
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/**
 * Physicists' duel: which colour the women play, and who stands for each piece on each side
 * (women only on the women's side, men only on the men's side).
 */
@Composable
private fun DuelSetup(app: OpenChessApp, s: AppSettings, modifier: Modifier) {
    val pieces = s.pieces
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Sides", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        CheckLabel("Women play White (light pieces), men play Black", s.duelWomenWhite) { v ->
            app.settings.update { it.copy(duelWomenWhite = v) }
        }
        CheckLabel("Men play White (light pieces), women play Black", !s.duelWomenWhite) { v ->
            app.settings.update { it.copy(duelWomenWhite = !v) }
        }
        for (women in listOf(true, false)) {
            val color = if (women == s.duelWomenWhite) Piece.WHITE else Piece.BLACK
            val style = Duel.styleOf(s.piecesId)
            val cast = Duel.effectiveCast(if (women) s.duelWomen else s.duelMen, style, women)
            val pool = Duel.pool(women, style)
            Spacer(Modifier.height(4.dp))
            Text(
                (if (women) "Women" else "Men") + " — " + (if (color == Piece.WHITE) "White" else "Black"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            for ((index, type) in Duel.ROLES.withIndex()) {
                val person = Duel.person(cast[index])
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PieceImage(pieces, Piece.make(color, type), 52.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(roleName(type), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PersonPicker(person, pool) { chosen ->
                            app.settings.update {
                                if (women) it.copy(duelWomen = Duel.withRole(cast, index, chosen.id))
                                else it.copy(duelMen = Duel.withRole(cast, index, chosen.id))
                            }
                        }
                        Text(person.about, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PieceImage(pieces, Piece.make(color, Piece.PAWN), 52.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (women) "Pawns: stars marked H — Cecilia Payne-Gaposchkin showed that stars are mostly hydrogen."
                    else "Pawns: atoms — small, many, and full of potential.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text(
            "Choosing someone who already has a piece swaps the two. The super queen only plays in the Super queen game.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PersonPicker(current: DuelPerson, pool: List<DuelPerson>, onPick: (DuelPerson) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(current.name)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (p in pool) {
                DropdownMenuItem(
                    text = { Text(p.name, fontWeight = if (p.id == current.id) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { open = false; onPick(p) }
                )
            }
        }
    }
}
