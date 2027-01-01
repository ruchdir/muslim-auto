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
    canvas = Color(0xFF0B2526),
    surfaceBase = Color(0xFF0F2D2E),
    surfaceElevated = Color(0xFF123233),
    surfaceInteractive = Color(0xFF17393A),
    borderSubtle = Color(0xFF2F5250),
    borderStrong = Color(0xFFAFC3BD),
    outline = Color(0xFF3F6561),
    textPrimary = Color(0xFFE8E4D8),
    textItem = Color(0xFFCFD6CD),
    textSecondary = Color(0xFFAFC3BD),
    textFaint = Color(0xFF93ACA5),
    // Brass: what is on, next or being recited.
    accent = Color(0xFFC2A56D),
    onAccent = Color(0xFF071A1B),
    statusGreen = Color(0xFF4ADE80),
    statusAmber = Color(0xFFFBBF24),
    statusRed = Color(0xFFF87171),
    gold = Color(0xFFE6C47E)
)

internal val LightPalette = MuslimAutoPalette(
    canvas = Color(0xFFEDF2F0),
    surfaceBase = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE4ECE9),
    surfaceInteractive = Color(0xFFD8E3DF),
    borderSubtle = Color(0xFFC3D3CE),
    borderStrong = Color(0xFF3C5756),
    outline = Color(0xFF8AA5A0),
    textPrimary = Color(0xFF0B2526),
    textItem = Color(0xFF1F3B3C),
    textSecondary = Color(0xFF3C5756),
    textFaint = Color(0xFF47605F),
    accent = Color(0xFF6E5420),
    onAccent = Color(0xFFFFFFFF),
    statusGreen = Color(0xFF166534),
    statusAmber = Color(0xFF854009),
    statusRed = Color(0xFFA51B1B),
    gold = Color(0xFF6E5420)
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

/** Headings. */
val TavirajFontFamily = FontFamily(
    Font(R.font.taviraj_extralight, FontWeight.ExtraLight),
    Font(R.font.taviraj_light, FontWeight.Light)
)

/** Large figures. */
val CormorantFontFamily = FontFamily(Font(R.font.cormorant_garamond_medium, FontWeight.Medium))

val AmiriFontFamily = FontFamily(
    Font(R.font.amiri_quran_regular, FontWeight.Normal),
    Font(R.font.amiri_quran_regular, FontWeight.Bold)
)

private val MuslimAutoDarkColorScheme = darkColorScheme(
    primary = DarkPalette.accent,
    onPrimary = DarkPalette.onAccent,
    primaryContainer = DarkPalette.surfaceInteractive,
    onPrimaryContainer = DarkPalette.textPrimary,
    secondary = DarkPalette.textItem,
    onSecondary = DarkPalette.onAccent,
    secondaryContainer = DarkPalette.surfaceInteractive,
    onSecondaryContainer = DarkPalette.textPrimary,
    tertiary = DarkPalette.textItem,
    onTertiary = DarkPalette.onAccent,
    background = DarkPalette.canvas,
    onBackground = DarkPalette.textPrimary,
    surface = DarkPalette.surfaceBase,
    onSurface = DarkPalette.textPrimary,
    surfaceVariant = DarkPalette.surfaceElevated,
    onSurfaceVariant = DarkPalette.textSecondary,
    // Draws the border of a text field and the thumb of a switch that is off, so 3:1.
    outline = DarkPalette.textFaint,
    outlineVariant = DarkPalette.borderSubtle,
    error = DarkPalette.statusRed,
    onError = Color(0xFF450A0A)
)

private val MuslimAutoLightColorScheme = lightColorScheme(
    primary = LightPalette.accent,
    onPrimary = LightPalette.onAccent,
    primaryContainer = LightPalette.surfaceInteractive,
    onPrimaryContainer = LightPalette.textPrimary,
    secondary = LightPalette.textItem,
    onSecondary = LightPalette.onAccent,
    secondaryContainer = LightPalette.surfaceInteractive,
    onSecondaryContainer = LightPalette.textPrimary,
    tertiary = LightPalette.statusAmber,
    onTertiary = LightPalette.onAccent,
    background = LightPalette.canvas,
    onBackground = LightPalette.textPrimary,
    surface = LightPalette.surfaceBase,
    onSurface = LightPalette.textPrimary,
    surfaceVariant = LightPalette.surfaceElevated,
    onSurfaceVariant = LightPalette.textSecondary,
    outline = Color(0xFF64807C),
    outlineVariant = LightPalette.borderSubtle,
    error = LightPalette.statusRed,
    onError = Color(0xFFFFFFFF)
)

private val MuslimAutoTypography = Typography(
    displayLarge = TextStyle(fontFamily = TavirajFontFamily, fontWeight = FontWeight.ExtraLight, fontSize = 38.sp, lineHeight = 52.sp),
    headlineMedium = TextStyle(fontFamily = TavirajFontFamily, fontWeight = FontWeight.Light, fontSize = 26.sp, lineHeight = 38.sp),
    titleLarge = TextStyle(
        fontFamily = TavirajFontFamily,
        fontSize = 23.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Light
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
