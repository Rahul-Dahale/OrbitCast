package com.orbitcast.app.ui.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.orbitcast.app.R

/** Brand constants, plus the dark values used by TV and the full-screen players. */
object OrbitColors {
    val Obsidian = Color(0xFF0B0D18)
    val Glass = Color(0xD1171A2C)
    val Indigo = Color(0xFF6C5CE7)
    val Violet = Color(0xFF9B8CFF)
    val Cyan = Color(0xFF00CEC9)
    val TextPrimary = Color(0xFFF3F4FF)
    val TextMuted = Color(0xFF9CA1BF)
}

/** Colours that change between light and dark mode. */
data class OrbitPalette(
    val isDark: Boolean,
    val background: Color,
    val backgroundMid: Color,
    val surface: Color,
    val card: Color,
    val border: Color,
    val ink: Color,
    val muted: Color,
    /** Indigo tuned to stay readable as text and icons on this background. */
    val accent: Color,
    /** Cyan tuned to stay readable as text and icons on this background. */
    val signal: Color,
    /** Tint of the frosted navigation bar, drawn over the blurred content. */
    val glassTint: Color,
)

val DarkPalette = OrbitPalette(
    isDark = true,
    background = Color(0xFF0B0D18),
    backgroundMid = Color(0xFF12152A),
    surface = Color(0xFF171A2C),
    card = Color(0xCC171A2C),
    border = Color(0x1FFFFFFF),
    ink = Color(0xFFF3F4FF),
    muted = Color(0xFF9CA1BF),
    accent = Color(0xFF9B8CFF),
    signal = Color(0xFF2EE6D6),
    glassTint = Color(0x8C1B1F36),
)

val LightPalette = OrbitPalette(
    isDark = false,
    background = Color(0xFFF4F5FB),
    backgroundMid = Color(0xFFE9EAFA),
    surface = Color(0xFFFFFFFF),
    card = Color(0xE6FFFFFF),
    border = Color(0x17141A3C),
    ink = Color(0xFF14162B),
    muted = Color(0xFF565B7A),
    accent = Color(0xFF5443CF),
    signal = Color(0xFF007874),
    glassTint = Color(0x99FFFFFF),
)

val LocalOrbitPalette = staticCompositionLocalOf { DarkPalette }

object OrbitTheme {
    val colors: OrbitPalette
        @Composable get() = LocalOrbitPalette.current
}

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** The person's theme choice, remembered across launches. */
class ThemeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("orbitcast_ui", Context.MODE_PRIVATE)

    var mode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: ThemeMode.SYSTEM,
    )
        private set

    fun select(value: ThemeMode) {
        mode = value
        prefs.edit().putString(KEY, value.name).apply()
    }

    private companion object {
        const val KEY = "theme_mode"
    }
}

val LocalThemeStore = staticCompositionLocalOf<ThemeStore> { error("No ThemeStore provided") }

private val Outfit = FontFamily(
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
)

private val OrbitTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontFamily = Outfit, fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = Outfit, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontFamily = Outfit, fontWeight = FontWeight.SemiBold),
    )
}

private val OrbitShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun OrbitCastTheme(dark: Boolean, content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = if (dark) OrbitColors.Violet else p.accent,
        onPrimary = if (dark) OrbitColors.Obsidian else Color.White,
        secondary = p.signal,
        background = p.background,
        onBackground = p.ink,
        surface = p.surface,
        onSurface = p.ink,
        surfaceVariant = p.surface,
        onSurfaceVariant = p.muted,
        surfaceContainer = p.surface,
        surfaceContainerHigh = p.surface,
        outline = p.muted,
        outlineVariant = p.border,
    )
    CompositionLocalProvider(LocalOrbitPalette provides p) {
        MaterialTheme(colorScheme = scheme, shapes = OrbitShapes, typography = OrbitTypography, content = content)
    }
}
