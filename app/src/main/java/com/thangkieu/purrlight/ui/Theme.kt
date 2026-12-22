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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.thangkieu.purrlight.R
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

/** The same colours as the prototype: a light tint of the colour you pick, white cards, and that colour as the accent. */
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
    val red: Color,
    val redLine: Color,
    val heart: Color,
    val dark: Boolean,
)

fun palette(seed: Color, dark: Boolean): Palette = if (!dark) Palette(
    bg = lerp(seed, Color.White, .9f),
    card = Color.White,
    ink = Color(0xFF17191C),
    sub = Color(0xFF5B6066),
    line = lerp(seed, Color.White, .84f),
    line2 = lerp(seed, Color.White, .74f),
    accent = seed,
    accentDark = lerp(seed, Color.Black, .45f),
    accentSoft = lerp(seed, Color.White, .8f),
    onAccent = Color.White,
    onAccentSub = lerp(seed, Color.White, .8f),
    mark = Color(0xFFFCE7A8),
    body2 = Color(0xFF3F444B),
    red = Color(0xFFA1271B),
    redLine = Color(0xFFE9C3BD),
    heart = Color(0xFFB45309),
    dark = false,
) else Palette(
    bg = lerp(Color(0xFF121416), seed, .14f),
    card = lerp(Color(0xFF1D2023), seed, .08f),
    ink = Color(0xFFECEDEA),
    sub = Color(0xFFA3A9AE),
    line = lerp(Color(0xFF2C3035), seed, .1f),
    line2 = lerp(Color(0xFF3A3F44), seed, .1f),
    accent = lerp(seed, Color.White, .45f),
    accentDark = lerp(seed, Color.White, .8f),
    accentSoft = lerp(seed, Color(0xFF121416), .55f),
    onAccent = lerp(seed, Color.Black, .72f),
    onAccentSub = lerp(seed, Color.Black, .5f),
    mark = Color(0x47FCE7A8),
    body2 = Color(0xFFC8CDD1),
    red = Color(0xFFF2A69C),
    redLine = Color(0xFF6B3A34),
    heart = Color(0xFFF0A35E),
    dark = true,
)

val LocalPalette = staticCompositionLocalOf { palette(AppColor.CLAY.seed, false) }

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold), Font(R.font.inter_bold, FontWeight.Bold),
)
val Display = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium), Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)
val QuoteFont = FontFamily(Font(R.font.source_serif_regular, FontWeight.Normal), Font(R.font.source_serif_medium, FontWeight.Medium))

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
        surfaceContainerHigh = p.card, surfaceContainerLow = p.bg, error = p.red,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentSoft, onPrimaryContainer = p.accentDark,
        secondaryContainer = p.accentSoft, onSecondaryContainer = p.accentDark,
        background = p.bg, onBackground = p.ink, surface = p.card, onSurface = p.ink, surfaceVariant = p.line,
        onSurfaceVariant = p.sub, outline = p.line2, outlineVariant = p.line, surfaceContainer = p.card,
        surfaceContainerHigh = p.card, surfaceContainerLow = p.bg, error = p.red,
    )
    val base = Typography()
    fun TextStyle.inter() = copy(fontFamily = Inter)
    val type = Typography(
        displayLarge = base.displayLarge.inter(), displayMedium = base.displayMedium.inter(), displaySmall = base.displaySmall.inter(),
        headlineLarge = base.headlineLarge.inter(), headlineMedium = h2, headlineSmall = base.headlineSmall.inter(),
        titleLarge = base.titleLarge.inter(), titleMedium = base.titleMedium.inter(), titleSmall = base.titleSmall.inter(),
        bodyLarge = TextStyle(fontFamily = Inter, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
        labelSmall = TextStyle(fontFamily = Inter, fontSize = 12.sp),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}

val quoteStyle = TextStyle(fontFamily = QuoteFont, fontSize = 22.sp, lineHeight = 32.sp)

/** Screen titles: Space Grotesk, bold, 28. */
val h2 = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 31.sp, letterSpacing = (-0.56).sp)

/** The book tile colours in the library. */
val Tints = listOf(Color(0xFFF6E6DC), Color(0xFFE2ECEA), Color(0xFFE6E8F3), Color(0xFFF1E3E0), Color(0xFFE9EEDD))
