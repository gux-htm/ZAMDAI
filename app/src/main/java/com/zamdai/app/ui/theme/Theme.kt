package com.zamdai.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zamdai.app.data.preferences.ThemeMode

@Immutable
data class ZamdaiExtendedColors(
    val inkBorder: Color,
    val hardShadow: Color,
    val paperDot: Color,
    val composerBackground: Color,
    val hairline: Color,
    val userBubble: Color,
    val codeSurface: Color,
    val codeHeader: Color,
    val thinkingSurface: Color,
    val success: Color,
    val warning: Color,
    val accentSoft: Color,
    val blush: Color,
    val blushSoft: Color,
    val butterSoft: Color,
    val isDark: Boolean,
)

private val LightExtendedColors = ZamdaiExtendedColors(
    inkBorder = InkBlack,
    hardShadow = InkBlack,
    paperDot = Color(0xFFD5D1C5),
    composerBackground = SketchCardSurface,
    hairline = Color(0xFFDDD9CC),
    userBubble = BlushTintLight,
    codeSurface = Color(0xFFF6F5EE),
    codeHeader = SketchMugGray,
    thinkingSurface = Color(0xFFF2F6F1),
    success = SageDeep,
    warning = AmberMarkerLight,
    accentSoft = SageTintLight,
    blush = BlushCheek,
    blushSoft = BlushTintLight,
    butterSoft = ButterStickerLight,
    isDark = false,
)

private val DarkExtendedColors = ZamdaiExtendedColors(
    inkBorder = ChalkInk,
    hardShadow = ChalkHardShadow,
    paperDot = Color(0xFF33332E),
    composerBackground = ChalkRaisedSurface,
    hairline = Color(0xFF3B3B35),
    userBubble = BlushTintDark,
    codeSurface = Color(0xFF141412),
    codeHeader = Color(0xFF282824),
    thinkingSurface = Color(0xFF1F2820),
    success = SageDoodleDark,
    warning = AmberMarkerDark,
    accentSoft = SageTintDark,
    blush = BlushCheekDark,
    blushSoft = BlushTintDark,
    butterSoft = ButterStickerDark,
    isDark = true,
)

val LocalZamdaiColors = staticCompositionLocalOf { LightExtendedColors }

private val ZamdaiLightColorScheme = lightColorScheme(
    primary = SageDoodle,
    onPrimary = InkBlack,
    primaryContainer = SageTintLight,
    onPrimaryContainer = InkBlack,
    secondary = BlushCheek,
    onSecondary = InkBlack,
    secondaryContainer = BlushTintLight,
    onSecondaryContainer = InkBlack,
    tertiary = ButterStickerLight,
    onTertiary = InkBlack,
    background = SketchPaperBg,
    onBackground = InkBlack,
    surface = SketchCardSurface,
    onSurface = InkBlack,
    surfaceVariant = SketchMugGray,
    onSurfaceVariant = GraphiteMuted,
    outline = InkBlack,
    outlineVariant = SketchShadowGray,
    error = CoralMarkerLight,
    onError = Color.White,
    errorContainer = CoralTintLight,
    onErrorContainer = Color(0xFF7B2118),
)

private val ZamdaiDarkColorScheme = darkColorScheme(
    primary = SageDoodleDark,
    onPrimary = Color(0xFF111912),
    primaryContainer = SageTintDark,
    onPrimaryContainer = ChalkInk,
    secondary = BlushCheekDark,
    onSecondary = Color(0xFF251218),
    secondaryContainer = BlushTintDark,
    onSecondaryContainer = ChalkInk,
    tertiary = ButterStickerDark,
    onTertiary = ChalkInk,
    background = ChalkboardBg,
    onBackground = ChalkInk,
    surface = ChalkCardSurface,
    onSurface = ChalkInk,
    surfaceVariant = ChalkRaisedSurface,
    onSurfaceVariant = ChalkMuted,
    outline = ChalkInk,
    outlineVariant = Color(0xFF3A3A34),
    error = CoralMarkerDark,
    onError = Color(0xFF28100E),
    errorContainer = CoralTintDark,
    onErrorContainer = Color(0xFFFAD0CB),
)

private val ZamdaiShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ZamdaiTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.WARM_LIGHT -> false
        ThemeMode.WARM_DARK -> true
    }
    val colorScheme = if (darkTheme) ZamdaiDarkColorScheme else ZamdaiLightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalZamdaiColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZamdaiTypography,
            shapes = ZamdaiShapes,
            content = content,
        )
    }
}
