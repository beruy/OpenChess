package com.berna.openchess.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.berna.openchess.data.AppSettings
import com.berna.openchess.data.DarkMode
import com.berna.openchess.data.ThemePresets

val WinGreen = Color(0xFF3FA66B)
val LossRed = Color(0xFFD9534F)
val HintBlue = Color(0xCC2E8BFF)
val CorrectGreen = Color(0xCC2EA85A)
val WrongRed = Color(0xCCE0453A)

@Composable
fun OpenChessTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.darkMode) {
        DarkMode.SYSTEM -> isSystemInDarkTheme()
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }
    val preset = settings.preset
        ?: ThemePresets.all.firstOrNull { it.piecesId == settings.piecesId }
        ?: ThemePresets.all.firstOrNull { it.boardId == settings.boardId }
        ?: ThemePresets.all.first()
    val physics = settings.boardId == "blackboard" || settings.piecesId.startsWith("phys") || settings.piecesId.startsWith("duel")

    val scheme = if (dark) {
        val accent = preset.accentDark
        val bg = if (physics) Color(0xFF0F1C16) else Color(0xFF141416)
        val surface = if (physics) Color(0xFF16271F) else Color(0xFF1C1C20)
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF1A1A1A),
            primaryContainer = lerp(surface, accent, 0.28f),
            onPrimaryContainer = Color(0xFFF2F2F2),
            secondary = lerp(accent, Color.White, 0.25f),
            onSecondary = Color(0xFF1A1A1A),
            secondaryContainer = lerp(surface, accent, 0.18f),
            onSecondaryContainer = Color(0xFFEDEDED),
            background = bg,
            onBackground = Color(0xFFEDEDED),
            surface = surface,
            onSurface = Color(0xFFEDEDED),
            surfaceVariant = lerp(surface, Color.White, 0.06f),
            onSurfaceVariant = Color(0xFFC9C9C9),
            surfaceContainer = lerp(surface, Color.White, 0.03f),
            surfaceContainerHigh = lerp(surface, Color.White, 0.06f),
            surfaceContainerHighest = lerp(surface, Color.White, 0.09f),
            outline = Color(0xFF6B6B6B)
        )
    } else {
        val accent = preset.accent
        val bg = if (physics) Color(0xFFF3F6F1) else Color(0xFFFAF7F2)
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = lerp(Color.White, accent, 0.18f),
            onPrimaryContainer = Color(0xFF1E1E1E),
            secondary = lerp(accent, Color.Black, 0.2f),
            onSecondary = Color.White,
            secondaryContainer = lerp(Color.White, accent, 0.12f),
            onSecondaryContainer = Color(0xFF1E1E1E),
            background = bg,
            onBackground = Color(0xFF1E1E1E),
            surface = Color.White,
            onSurface = Color(0xFF1E1E1E),
            surfaceVariant = lerp(bg, accent, 0.06f),
            onSurfaceVariant = Color(0xFF4A4A4A),
            surfaceContainer = lerp(Color.White, accent, 0.04f),
            surfaceContainerHigh = lerp(Color.White, accent, 0.07f),
            surfaceContainerHighest = lerp(Color.White, accent, 0.1f),
            outline = Color(0xFF8A8A8A)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
