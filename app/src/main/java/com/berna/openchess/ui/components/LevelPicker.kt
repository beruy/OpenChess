package com.berna.openchess.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.berna.openchess.data.AppSettings
import com.berna.openchess.engine.Levels
import kotlin.math.roundToInt

/**
 * The computer's level, limited to the levels opened so far: each level opens after three
 * wins at the one before, and three wins at level 5 open the Nobel laureates pieces.
 */
@Composable
fun LevelPicker(level: Int, onChange: (Int) -> Unit, settings: AppSettings, describe: ((Int) -> String)? = null) {
    val max = settings.maxLevel
    val shown = level.coerceIn(1, max)
    val lv = Levels.get(shown)
    val need = AppSettings.WINS_TO_PASS
    Column {
        Text("Level ${lv.number}: ${lv.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (max > 1) {
            Slider(
                value = shown.toFloat(),
                onValueChange = { onChange(it.roundToInt().coerceIn(1, max)) },
                valueRange = 1f..max.toFloat(),
                steps = (max - 2).coerceAtLeast(0),
                modifier = Modifier.fillMaxWidth()
            )
        }
        describe?.let {
            Text(it(shown), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val wins = settings.winsAt(shown)
        val progress = when {
            settings.unlockAll -> "All levels are open (debug build)."
            shown == max && max < 10 -> "Wins at this level: ${minOf(wins, need)} of $need. $need wins open level ${max + 1}."
            wins >= need -> "Level passed ($wins wins)."
            else -> "Wins at this level: $wins."
        }
        Text(progress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        if (!settings.nobelUnlocked) {
            Text(
                "$need wins at level ${AppSettings.NOBEL_LEVEL} open the Nobel laureates pieces " +
                    "(${minOf(settings.winsAt(AppSettings.NOBEL_LEVEL), need)} of $need so far).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
