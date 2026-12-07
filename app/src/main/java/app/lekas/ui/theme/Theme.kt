package app.lekas.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import app.lekas.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

enum class ThemeMode(@StringRes val label: Int) { System(R.string.theme_system), Light(R.string.theme_light), Dark(R.string.theme_dark) }

/** Ukuran teks; dikalikan dengan ukuran huruf sistem. Juga dipakai widget. */
enum class TextScale(@StringRes val label: Int, val factor: Float) {
    Small(R.string.text_small, 0.9f), Default(R.string.text_default, 1f),
    Large(R.string.text_large, 1.12f), Larger(R.string.text_larger, 1.25f),
}

/** Token warna Lekas. Semua UI memakai ini, bukan warna langsung. */
@Immutable
data class LekasColors(
    val bg: Color,
    val surface: Color,
    val sheet: Color,
    val sheetBorder: Color,
    val scrim: Color,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val over: Color,
    val fab: Color,
    val fabInk: Color,
    val isDark: Boolean,
) {
    val accentSoft: Color get() = accent.copy(alpha = 0.16f)
}

fun lekasColors(dark: Boolean, accent: AccentColor): LekasColors =
    if (dark) LekasColors(
        bg = Color(0xFF111110), surface = Color(0xFF191918), sheet = Color(0xFF222220),
        sheetBorder = Color(0xFF3A3835), scrim = Color.Black.copy(alpha = 0.72f),
        ink = Color(0xFFEDEBE6), ink2 = Color(0xFFB5B3AC), muted = Color(0xFF7D7B75),
        line = Color(0xFF262523), accent = accent.dark, over = Color(0xFFE07A6C),
        fab = Color(0xFFEDEBE6), fabInk = Color(0xFF191918), isDark = true,
    ) else LekasColors(
        bg = Color(0xFFFAFAF7), surface = Color(0xFFFFFFFF), sheet = Color(0xFFFFFFFF),
        sheetBorder = Color(0xFFDFDCD4), scrim = Color.Black.copy(alpha = 0.45f),
        ink = Color(0xFF1B1B1A), ink2 = Color(0xFF55554F), muted = Color(0xFF9A9993),
        line = Color(0xFFECEAE4), accent = accent.light, over = Color(0xFFB04A3E),
        fab = Color(0xFF1B1B1A), fabInk = Color(0xFFF4EFE6), isDark = false,
    )

val LocalLekasColors = staticCompositionLocalOf { lekasColors(false, AccentColor.Brass) }

object Lekas {
    val colors: LekasColors
        @Composable @ReadOnlyComposable get() = LocalLekasColors.current
}

val SerifTitle = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 38.sp)

@Composable
fun LekasTheme(theme: ThemeMode, accent: AccentColor, textScale: TextScale = TextScale.Default, content: @Composable () -> Unit) {
    val dark = when (theme) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val c = lekasColors(dark, accent)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = c.accent, onPrimary = c.bg,
        primaryContainer = c.accentSoft, onPrimaryContainer = c.ink,
        secondaryContainer = c.accentSoft, onSecondaryContainer = c.ink,
        tertiary = c.accent,
        background = c.bg, onBackground = c.ink,
        surface = c.sheet, onSurface = c.ink, onSurfaceVariant = c.ink2,
        surfaceContainerLowest = c.sheet, surfaceContainerLow = c.sheet, surfaceContainer = c.sheet,
        surfaceContainerHigh = c.sheet, surfaceContainerHighest = c.line,
        outline = c.muted, outlineVariant = c.line, error = c.over,
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalLekasColors provides c,
        LocalDensity provides Density(density.density, density.fontScale * textScale.factor),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
