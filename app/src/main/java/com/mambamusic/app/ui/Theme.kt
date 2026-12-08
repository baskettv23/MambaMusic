package com.mambamusic.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mambamusic.app.data.AppSettings

/** Colores al estilo Spotify, con el acento que el usuario escoja. */
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val card: Color,
    val elevated: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
)

fun paletteFor(s: AppSettings): Palette {
    val accent = Color(s.accent)
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0A0A0A) else Color.White
    return if (s.dark) Palette(
        dark = true,
        bg = Color(0xFF121212),
        surface = Color(0xFF181818),
        card = Color(0xFF242424),
        elevated = Color(0xFF2A2A2A),
        text = Color.White,
        muted = Color(0xFFB3B3B3),
        accent = accent,
        onAccent = onAccent,
    ) else Palette(
        dark = false,
        bg = Color(0xFFFFFFFF),
        surface = Color(0xFFF5F5F5),
        card = Color(0xFFEBEBEB),
        elevated = Color(0xFFE2E2E2),
        text = Color(0xFF121212),
        muted = Color(0xFF6A6A6A),
        accent = accent,
        onAccent = onAccent,
    )
}

val LocalPalette = staticCompositionLocalOf { paletteFor(AppSettings()) }

/** Colores preparados, como en el selector de Ajustes. */
val AccentPresets = listOf(
    0xFF3CEB7E, // verde mamba
    0xFFC3EC52, // lima
    0xFF22D3EE, // cian
    0xFF60A5FA, // azul
    0xFFA78BFA, // violeta
    0xFFF472B6, // rosa
    0xFFFB7C5B, // coral
    0xFFFBBF24, // oro
)

@Composable
fun MambaTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val p = paletteFor(settings)
    val scheme = if (p.dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.card, onSurfaceVariant = p.muted,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.card, onSurfaceVariant = p.muted,
    )
    CompositionLocalProvider(
        LocalPalette provides p,
        LocalTxt provides if (settings.lang == "en") English else Espanol,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
