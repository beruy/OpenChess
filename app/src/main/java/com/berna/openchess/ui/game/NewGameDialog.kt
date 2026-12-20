package com.berna.openchess.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.berna.openchess.data.GameMode
import com.berna.openchess.engine.Levels
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameDialog(
    initialMode: GameMode,
    initialLevel: Int,
    initialColor: Int,
    initialSuperQueen: Boolean,
    onDismiss: () -> Unit,
    onStart: (mode: GameMode, color: Int, level: Int, superQueen: Boolean) -> Unit
) {
    var superQueen by remember { mutableStateOf(initialSuperQueen) }
    var mode by remember { mutableStateOf(initialMode) }
    var color by remember { mutableIntStateOf(initialColor.coerceIn(0, 2)) }
    var level by remember { mutableFloatStateOf(initialLevel.coerceIn(1, 10).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New game") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == GameMode.COMPUTER, onClick = { mode = GameMode.COMPUTER },
                        label = { Text("Computer") })
                    FilterChip(selected = mode == GameMode.TWO_PLAYERS, onClick = { mode = GameMode.TWO_PLAYERS },
                        label = { Text("Two players") })
                }
                Text("Pieces", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !superQueen, onClick = { superQueen = false }, label = { Text("Standard") })
                    FilterChip(selected = superQueen, onClick = { superQueen = true }, label = { Text("Super queen") })
                }
                if (superQueen) {
                    Text(
                        "Each queen is replaced by a super queen, which moves like a queen and like a knight. " +
                            "In the Physics theme she is Emmy Noether.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (mode == GameMode.COMPUTER) {
                    Text("Your colour", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("White", "Random", "Black").forEachIndexed { i, label ->
                            val value = when (i) { 0 -> 0; 1 -> 2; else -> 1 }
                            FilterChip(selected = color == value, onClick = { color = value }, label = { Text(label) })
                        }
                    }
                    val lv = Levels.get(level.roundToInt())
                    Text(
                        "Level ${lv.number}: ${lv.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = level,
                        onValueChange = { level = it },
                        valueRange = 1f..10f,
                        steps = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        levelDescription(lv.number),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "White and Black take turns on this device. Turn on \"Flip board after each move\" " +
                            "in Settings to face each player in turn.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onStart(mode, color, level.roundToInt(), superQueen) }) { Text("Start") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun levelDescription(n: Int): String = when (n) {
    1 -> "Makes many random moves. Good for learning how the pieces move."
    2 -> "Sees one move ahead and often misses threats."
    3 -> "Looks two moves ahead but still blunders now and then."
    4 -> "Plays sensibly and punishes loose pieces."
    5 -> "A steady opponent for improving players."
    6 -> "Rarely blunders; calculates short tactics."
    7 -> "Plays the best move it finds, about five moves deep."
    8 -> "Strong tactical play with a few seconds of thought."
    9 -> "Thinks deeply; hard to beat."
    else -> "Full strength with the longest thinking time."
}
