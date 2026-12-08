package com.mambamusic.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Mamba {
    val Black = Color(0xFF070C09)
    val Surface = Color(0xFF101A14)
    val Card = Color(0xFF16241B)
    val Green = Color(0xFF3CEB7E)
    val Lime = Color(0xFFD4FF4F)
    val Deep = Color(0xFF0FA85A)
    val Gold = Color(0xFFFFC83D)
    val Text = Color(0xFFEFF7F1)
    val Muted = Color(0xFF8FA597)
}

@Composable
fun MambaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mamba.Green,
            onPrimary = Mamba.Black,
            secondary = Mamba.Lime,
            tertiary = Mamba.Gold,
            background = Mamba.Black,
            onBackground = Mamba.Text,
            surface = Mamba.Surface,
            onSurface = Mamba.Text,
            surfaceVariant = Mamba.Card,
            onSurfaceVariant = Mamba.Muted,
        ),
        content = content,
    )
}
