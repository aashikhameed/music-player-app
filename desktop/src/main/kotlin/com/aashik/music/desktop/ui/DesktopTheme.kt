package com.aashik.music.desktop.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

// ─── OBSIDIAN FLUID PURE DARK PALETTE (STRICTLY ZERO RED, ELEGANT SLATE & ICE CYAN) ───
val DarkAccent = Color(0xFF00E5FF)       // Crisp Ice Cyan
val DarkAccentSubtle = Color(0xFF00B4D8)
val DarkBg = Color(0xFF07090E)           // Deep Obsidian Canvas
val DarkSidebar = Color(0xFF0E121A)      // Translucent Charcoal Glass
val DarkSurface = Color(0xFF141824)      // Translucent Acrylic Surface
val DarkSurfaceVariant = Color(0xFF1B2232)
val DarkCard = Color(0xFF171E2C)
val DarkBorder = Color(0xFF222B3D)
val DarkBorderSubtle = Color(0xFF1B2332)

val DarkTextPrimary = Color(0xFFF8FAFC)  // Pure White
val DarkTextSecondary = Color(0xFF94A3B8)// Slate Gray
val DarkTextTertiary = Color(0xFF64748B) // Dimmed Slate
val DarkFavorite = Color(0xFF00E5FF)     // Favorite Accent (Ice Cyan, NEVER red)
val DarkPlayingGreen = Color(0xFF00E676) // On Air / Live Green

// Standard desktop macOS shapes
val DesktopCardShape = RoundedCornerShape(16.dp)
val DesktopArtShape = RoundedCornerShape(16.dp)
val DesktopPillShape = RoundedCornerShape(24.dp)
val DesktopCapsuleShape = RoundedCornerShape(32.dp)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAccent,
    secondary = DarkAccentSubtle,
    background = DarkBg,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onPrimary = Color(0xFF07090E),
    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    onSurfaceVariant = DarkTextSecondary
)

@Composable
fun DesktopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
