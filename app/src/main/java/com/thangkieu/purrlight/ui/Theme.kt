package com.thangkieu.purrlight.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The Purr apps' colours. Clay is Purrlight's own. */
enum class AppColor(val key: String, val label: String, val seed: Color) {
    CLAY("clay", "Clay", Color(0xFFA4502A)),
    OCEAN("ocean", "Ocean", Color(0xFF1D6B86)),
    FOREST("forest", "Forest", Color(0xFF2F6B3F)),
    PLUM("plum", "Plum", Color(0xFF6B4C9A)),
    ROSE("rose", "Rose", Color(0xFFA3385E)),
    SLATE("slate", "Slate", Color(0xFF3F5560));

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: CLAY
    }
}

/** The same colours as the prototype: warm off-white, white cards, and one accent. */
data class Palette(
    val bg: Color,
    val card: Color,
    val ink: Color,
    val sub: Color,
    val line: Color,
    val line2: Color,
    val accent: Color,
    val accentDark: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val onAccentSub: Color,
    val mark: Color,
    val body2: Color,
    val dark: Boolean,
)

fun palette(seed: Color, dark: Boolean): Palette = if (!dark) Palette(
    bg = lerp(Color(0xFFF3F1EC), seed, .04f),
    card = Color.White,
    ink = Color(0xFF17191C),
    sub = Color(0xFF5B6066),
    line = lerp(Color(0xFFE6E3DC), seed, .04f),
    line2 = lerp(Color(0xFFD6D3CC), seed, .06f),
    accent = seed,
    accentDark = lerp(seed, Color.Black, .45f),
    accentSoft = lerp(seed, Color.White, .86f),
    onAccent = Color.White,
    onAccentSub = lerp(seed, Color.White, .8f),
    mark = Color(0xFFFCE7A8),
    body2 = Color(0xFF3F444B),
    dark = false,
) else Palette(
    bg = lerp(Color(0xFF121416), seed, .06f),
    card = lerp(Color(0xFF1D2023), seed, .05f),
    ink = Color(0xFFECEDEA),
    sub = Color(0xFFA3A9AE),
    line = Color(0xFF2C3035),
    line2 = Color(0xFF3A3F44),
    accent = lerp(seed, Color.White, .45f),
    accentDark = lerp(seed, Color.White, .8f),
    accentSoft = lerp(seed, Color(0xFF121416), .55f),
    onAccent = lerp(seed, Color.Black, .72f),
    onAccentSub = lerp(seed, Color.Black, .5f),
    mark = Color(0x47FCE7A8),
    body2 = Color(0xFFC8CDD1),
    dark = true,
)

val LocalPalette = staticCompositionLocalOf { palette(AppColor.CLAY.seed, false) }

val QuoteFont = FontFamily.Serif

@Composable
fun isDark(theme: String): Boolean = when (theme) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun PurrlightTheme(theme: String, color: String, content: @Composable () -> Unit) {
    val p = palette(AppColor.of(color).seed, isDark(theme))
    val scheme = if (p.dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentSoft, onPrimaryContainer = p.accentDark,
        secondaryContainer = p.accentSoft, onSecondaryContainer = p.accentDark,
        background = p.bg, onBackground = p.ink, surface = p.card, onSurface = p.ink, surfaceVariant = p.line,
        onSurfaceVariant = p.sub, outline = p.line2, outlineVariant = p.line, surfaceContainer = p.card,
        surfaceContainerHigh = p.card, surfaceContainerLow = p.bg, error = Color(0xFFFFB4A0),
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentSoft, onPrimaryContainer = p.accentDark,
        secondaryContainer = p.accentSoft, onSecondaryContainer = p.accentDark,
        background = p.bg, onBackground = p.ink, surface = p.card, onSurface = p.ink, surfaceVariant = p.line,
        onSurfaceVariant = p.sub, outline = p.line2, outlineVariant = p.line, surfaceContainer = p.card,
        surfaceContainerHigh = p.card, surfaceContainerLow = p.bg, error = Color(0xFFB3261E),
    )
    val base = Typography()
    val type = base.copy(
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 28.sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

val quoteStyle = TextStyle(fontFamily = QuoteFont, fontSize = 22.sp, lineHeight = 31.sp)
