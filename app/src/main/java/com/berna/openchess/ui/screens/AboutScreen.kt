package com.berna.openchess.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.berna.openchess.data.PieceSets
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.components.ScreenHeader

@Composable
fun AboutScreen(nav: Navigator) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("About OpenChess", onBack = { nav.back() })
        Column(
            Modifier
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "OpenChess is a free, open-source chess app: play the built-in engine at ten levels, " +
                    "play a friend on one device, and learn openings with spaced repetition.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text("Licence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("The app is released under the GNU General Public License v3.0.", style = MaterialTheme.typography.bodyMedium)
            Text("Piece sets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            for (set in PieceSets.all) {
                Text("${set.name}: ${set.author} (${set.license})", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "The Classic, Merida, Chessnut and Fantasy sets come from the lichess.org repository, " +
                    "where their authors published them under the licences above. The physicist pieces were drawn for OpenChess.",
                style = MaterialTheme.typography.bodySmall
            )
            Text("Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "A small alpha-beta engine written for this app. Its piece-square tables follow Tomasz " +
                    "Michniewski's \"Simplified Evaluation Function\" from the Chess Programming Wiki.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Openings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "The opening descriptions were written for OpenChess. Opening moves themselves are common chess knowledge.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
