package com.berna.openchess.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.berna.openchess.chess.Game
import com.berna.openchess.chess.Piece
import com.berna.openchess.data.LineProgress
import com.berna.openchess.data.Opening
import com.berna.openchess.data.SpeechScript
import com.berna.openchess.ui.Navigator
import com.berna.openchess.ui.Screen
import com.berna.openchess.ui.board.ChessBoard
import com.berna.openchess.ui.components.AudioCheckboxes
import com.berna.openchess.ui.components.ListenButton
import com.berna.openchess.ui.components.ScreenHeader
import com.berna.openchess.ui.components.SpeakIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpeningsScreen(app: OpenChessApp, nav: Navigator) {
    val lib = app.openings
    val progress by app.progress.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }

    val dueLines = lib.allLines.filter { progress[it.id]?.let { p -> p.learned && p.isDue() } == true }
    val newLines = lib.allLines.filter { progress[it.id]?.learned != true }
    val shown = lib.openings.filter { op ->
        (category == null || op.categoryId == category) &&
            (query.isBlank() || op.name.contains(query, ignoreCase = true) || op.eco.contains(query, ignoreCase = true) ||
                op.lines.any { it.name.contains(query, ignoreCase = true) })
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Openings", onBack = { nav.back() })
        LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Practice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        dueLines.isNotEmpty() -> "${dueLines.size} line${if (dueLines.size == 1) " is" else "s are"} due for review."
                                        progress.isEmpty() -> "Pick an opening below, study its lines, then drill them. Lines you know well come back less often."
                                        else -> "Nothing due right now. Learn a new line or come back later."
                                    },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            if (dueLines.isNotEmpty()) {
                                Button(onClick = { nav.go(Screen.Drill(dueLines.shuffled().map { it.id }, "Review")) }) {
                                    Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Review")
                                }
                            } else if (newLines.isNotEmpty() && progress.isNotEmpty()) {
                                FilledTonalButton(onClick = {
                                    nav.go(Screen.Drill(newLines.shuffled().take(5).map { it.id }, "New lines"))
                                }) { Text("5 new lines") }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        placeholder = { Text("Search by name or ECO code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = category == null, onClick = { category = null }, label = { Text("All") })
                        for (c in lib.categories) {
                            FilterChip(selected = category == c.id, onClick = { category = if (category == c.id) null else c.id },
                                label = { Text(c.name) })
                        }
                    }
                    category?.let { id ->
                        lib.categories.firstOrNull { it.id == id }?.let {
                            Text(it.blurb, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(shown, key = { it.id }) { op ->
                OpeningCard(app, op, progress) { nav.go(Screen.OpeningDetail(op.id)) }
            }
        }
    }
}

@Composable
private fun OpeningCard(app: OpenChessApp, op: Opening, progress: Map<String, LineProgress>, onClick: () -> Unit) {
    val settings by app.settings.state.collectAsState()
    val board = remember(op.id) {
        val g = Game()
        for (m in op.lines.first().moves.take(6)) if (!g.playSan(m)) break
        g.position.board.copyOf()
    }
    val mastered = op.lines.count { progress[it.id]?.mastered == true }
    val learned = op.lines.count { progress[it.id]?.learned == true }
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ChessBoard(
                board = board,
                flipped = op.side == Piece.BLACK,
                theme = settings.board,
                pieces = settings.pieces,
                showCoordinates = false,
                interactive = false,
                modifier = Modifier.size(96.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(op.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${op.eco} · as ${if (op.side == Piece.WHITE) "White" else "Black"} · ${op.lines.size} line${if (op.lines.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { if (op.lines.isEmpty()) 0f else (mastered + learned) / (2f * op.lines.size) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (learned == 0) "Not started" else "$learned learned · $mastered mastered",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpeningDetailScreen(app: OpenChessApp, openingId: String, nav: Navigator) {
    val op = app.openings.opening(openingId) ?: return
    val progress by app.progress.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(op.name, onBack = { nav.back() })
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("ECO ${op.eco}") })
                AssistChip(onClick = {}, label = { Text("You play ${if (op.side == Piece.WHITE) "White" else "Black"}") })
                app.openings.categories.firstOrNull { it.id == op.categoryId }?.let {
                    AssistChip(onClick = {}, label = { Text(it.name) })
                }
            }
            Text(op.summary, style = MaterialTheme.typography.bodyLarge)
            AudioCheckboxes(app, games = false)
            if (op.ideas.isNotEmpty()) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Key ideas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        for (idea in op.ideas) Text("•  $idea", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ListenButton(app.narrator) { SpeechScript.opening(op) }
                Button(onClick = { nav.go(Screen.Drill(op.lines.map { it.id }, op.name)) }) {
                    Icon(Icons.Filled.School, null); Spacer(Modifier.width(6.dp)); Text("Drill all lines")
                }
            }
            Text("Lines", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            for (line in op.lines) {
                val p = progress[line.id] ?: LineProgress()
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(line.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            SpeakIcon(app.narrator, "Read this line aloud") { SpeechScript.line(line) }
                            BoxDots(p)
                        }
                        Text(movesText(line.moves), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (line.note.isNotBlank()) Text(line.note, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { nav.go(Screen.Study(line.id)) }) { Text("Study") }
                            FilledTonalButton(onClick = { nav.go(Screen.Drill(listOf(line.id), line.name)) }) { Text("Drill") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Five dots showing the Leitner box of a line. */
@Composable
fun BoxDots(p: LineProgress) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 1..5) {
            Box(
                Modifier
                    .size(9.dp)
                    .background(
                        if (p.learned && p.box >= i) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        CircleShape
                    )
            )
        }
    }
}

/** "1. e4 e5 2. Nf3 Nc6" */
fun movesText(moves: List<String>): String {
    val sb = StringBuilder()
    for ((i, m) in moves.withIndex()) {
        if (i % 2 == 0) sb.append(i / 2 + 1).append(". ")
        sb.append(m).append(' ')
    }
    return sb.toString().trim()
}
