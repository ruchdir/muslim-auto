package com.ruchdir.muslimauto.ui.theme

import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.DisposableEffect
import android.content.ContextWrapper
import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.state.AppThemeMode

/** The colours a screen is drawn with, one set for each theme. */
data class MuslimAutoPalette(
    val canvas: Color,
    val surfaceBase: Color,
    val surfaceElevated: Color,
    val surfaceInteractive: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val outline: Color,
    val textPrimary: Color,
    val textItem: Color,
    val textSecondary: Color,
    val textFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val statusGreen: Color,
    val statusAmber: Color,
    val statusRed: Color,
    val gold: Color
)

/** Every text colour here reaches 4.5:1 on the surfaces of its own theme. */
internal val DarkPalette = MuslimAutoPalette(
    canvas = Color(0xFF000000),
    surfaceBase = Color(0xFF0E0E10),
    surfaceElevated = Color(0xFF141417),
    surfaceInteractive = Color(0xFF1B1B1F),
    borderSubtle = Color(0xFF222226),
    borderStrong = Color(0xFFB4B5BB),
    outline = Color(0xFF3A3A41),
    textPrimary = Color(0xFFE4E4E8),
    textItem = Color(0xFFC9C9CF),
    textSecondary = Color(0xFFA1A1A8),
    textFaint = Color(0xFF85858D),
    // Primary neutral highlight in Black/Gray Dark Theme
    accent = Color(0xFFB4B5BB),
    onAccent = Color(0xFF000000),
    statusGreen = Color(0xFF22C55E),
    statusAmber = Color(0xFFF59E0B),
    statusRed = Color(0xFFF87171),
    gold = Color(0xFFD4AF37)
)

internal val LightPalette = MuslimAutoPalette(
    canvas = Color(0xFFF4F4F5),
    surfaceBase = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEFEFF1),
    surfaceInteractive = Color(0xFFE4E4E7),
    borderSubtle = Color(0xFFD4D4D8),
    borderStrong = Color(0xFF52525B),
    outline = Color(0xFFA1A1AA),
    textPrimary = Color(0xFF18181B),
    textItem = Color(0xFF3F3F46),
    textSecondary = Color(0xFF52525B),
    textFaint = Color(0xFF5F5F68),
    accent = Color(0xFF3F3F46),
    onAccent = Color(0xFFFFFFFF),
    statusGreen = Color(0xFF166534),
    statusAmber = Color(0xFF92400E),
    statusRed = Color(0xFFB91C1C),
    gold = Color(0xFF7A5C00)
)

private val LocalMuslimAutoPalette = staticCompositionLocalOf { DarkPalette }

/** The current theme's colours. */
object MuslimAutoColors {
    private val palette: MuslimAutoPalette
        @Composable @ReadOnlyComposable get() = LocalMuslimAutoPalette.current

    val Canvas: Color @Composable @ReadOnlyComposable get() = palette.canvas
    val SurfaceBase: Color @Composable @ReadOnlyComposable get() = palette.surfaceBase
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = palette.surfaceElevated
    val SurfaceInteractive: Color @Composable @ReadOnlyComposable get() = palette.surfaceInteractive
    val BorderSubtle: Color @Composable @ReadOnlyComposable get() = palette.borderSubtle
    val BorderStrong: Color @Composable @ReadOnlyComposable get() = palette.borderStrong
    val Outline: Color @Composable @ReadOnlyComposable get() = palette.outline
    val TextPrimary: Color @Composable @ReadOnlyComposable get() = palette.textPrimary
    val TextItem: Color @Composable @ReadOnlyComposable get() = palette.textItem
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = palette.textSecondary
    val TextFaint: Color @Composable @ReadOnlyComposable get() = palette.textFaint
    val AccentCyan: Color @Composable @ReadOnlyComposable get() = palette.accent
    val OnAccent: Color @Composable @ReadOnlyComposable get() = palette.onAccent
    val StatusGreen: Color @Composable @ReadOnlyComposable get() = palette.statusGreen
    val StatusAmber: Color @Composable @ReadOnlyComposable get() = palette.statusAmber
    val StatusRed: Color @Composable @ReadOnlyComposable get() = palette.statusRed
    val Gold: Color @Composable @ReadOnlyComposable get() = palette.gold

    /** The delete behind a swiped row, the same in both themes. */
    val Danger = Color(0xFFB91C1C)
    val OnDanger = Color(0xFFFFFFFF)
}

val MuslimAutoFontFamily = FontFamily(
    Font(R.font.ibm_plex_sans_thai_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_thai_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_thai_semibold, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_thai_bold, FontWeight.Bold)
)

val AmiriFontFamily = FontFamily(
    Font(R.font.amiri_quran_regular, FontWeight.Normal),
    Font(R.font.amiri_quran_regular, FontWeight.Bold)
)

private val MuslimAutoDarkColorScheme = darkColorScheme(
    primary = Color(0xFFB4B5BB),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1B1B1F),
    onPrimaryContainer = Color(0xFFE4E4E8),
    secondary = Color(0xFFC9C9CF),
    onSecondary = Color(0xFF000000),
    secondaryContainer = DarkPalette.surfaceInteractive,
    onSecondaryContainer = DarkPalette.textPrimary,
    tertiary = Color(0xFFC9C9CF),
    onTertiary = Color(0xFF000000),
    background = DarkPalette.canvas,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.surfaceBase,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.surfaceElevated,
    onSurfaceVariant = DarkPalette.textSecondary,
    // Draws the border of a text field and the thumb of a switch that is off, so 3:1.
    outline = DarkPalette.textFaint,
    outlineVariant = Color(0xFF1B1B1F),
    error = DarkPalette.statusRed,
    onError = Color(0xFF450A0A)
)

private val MuslimAutoLightColorScheme = lightColorScheme(
    primary = Color(0xFF18181B),
    onPrimary = Color(0xFFFAFAFA),
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF09090B),
    secondary = Color(0xFF3F3F46),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE4E4E7),
    onSecondaryContainer = Color(0xFF18181B),
    tertiary = Color(0xFFB45309),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F4F5),
    onBackground = Color(0xFF09090B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFE4E4E7),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFF71717A),
    outlineVariant = Color(0xFFE4E4E7),
    error = LightPalette.statusRed,
    onError = Color(0xFFFFFFFF)
)

private val MuslimAutoTypography = Typography(
    displayLarge = TextStyle(fontFamily = MuslimAutoFontFamily, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 44.sp),
    headlineMedium = TextStyle(fontFamily = MuslimAutoFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontFamily = MuslimAutoFontFamily,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun DashBridgeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    CompositionLocalProvider(LocalMuslimAutoPalette provides if (isDark) DarkPalette else LightPalette) {
        MaterialTheme(
            colorScheme = if (isDark) MuslimAutoDarkColorScheme else MuslimAutoLightColorScheme,
            typography = MuslimAutoTypography,
            content = content
        )
    }
}

/** For what stays dark in both themes: video, the car preview and the full-screen karaoke. */
@Composable
fun MuslimAutoDark(content: @Composable () -> Unit) {
    DashBridgeTheme(AppThemeMode.DARK) {
        CompositionLocalProvider(LocalContentColor provides DarkPalette.textPrimary, content = content)
    }
}

/**
 * Picks dark or light status and navigation bar icons to suit what is behind them, for as long as
 * this call stays in the composition.
 */
@Composable
fun SystemBarIcons(onLightBackground: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, onLightBackground) {
        val window = generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()
            ?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = bars?.let { it.isAppearanceLightStatusBars to it.isAppearanceLightNavigationBars }
        bars?.isAppearanceLightStatusBars = onLightBackground
        bars?.isAppearanceLightNavigationBars = onLightBackground
        onDispose {
            if (before != null) {
                bars.isAppearanceLightStatusBars = before.first
                bars.isAppearanceLightNavigationBars = before.second
            }
        }
    }
}
