package com.gifframe.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private val Coral = Color(0xFFFF6B8B)
private val Sun = Color(0xFFFFC857)
private val Aqua = Color(0xFF5EEAD4)
private val Night = Color(0xFF1A1430)
private val Plum = Color(0xFF2A2149)
private val Snow = Color(0xFFF5F0FF)

/** The "frame" gradient: used on the preview border and the start button. */
val FrameBrush = Brush.linearGradient(listOf(Coral, Sun, Aqua))

@Composable
fun GifFrameTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Coral, onPrimary = Night,
        secondaryContainer = Aqua, onSecondaryContainer = Night,
        background = Night, onBackground = Snow,
        surface = Night, onSurface = Snow,
        surfaceVariant = Plum, onSurfaceVariant = Color(0xFFC9BFE6),
        error = Sun,
    ),
    content = content
)
