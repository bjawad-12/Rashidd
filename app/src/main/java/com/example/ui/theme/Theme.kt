package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val RasheedLightColorScheme = lightColorScheme(
    primary = ScholarlyInk,
    onPrimary = Color.White,
    primaryContainer = ParchmentSurface,
    onPrimaryContainer = ScholarlyInk,
    secondary = EmeraldJurisprudence,
    onSecondary = Color.White,
    secondaryContainer = EmeraldSoft,
    onSecondaryContainer = EmeraldJurisprudence,
    tertiary = ManuscriptGold,
    onTertiary = Color.White,
    tertiaryContainer = ManuscriptGoldSoft,
    onTertiaryContainer = Color(0xFF4A350B),
    background = ParchmentCream,
    onBackground = ScholarlyInk,
    surface = WarmPaper,
    onSurface = ScholarlyInk,
    surfaceVariant = ParchmentSurface,
    onSurfaceVariant = SlateMuted,
    outline = OutlineStone,
    error = CrimsonAlert,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonAlert
)

private val RasheedDarkColorScheme = darkColorScheme(
    primary = DarkGoldAccent,
    onPrimary = DarkLibraryBg,
    primaryContainer = DarkLibrarySurfaceHigh,
    onPrimaryContainer = DarkInkText,
    secondary = DarkEmeraldAccent,
    onSecondary = DarkLibraryBg,
    secondaryContainer = Color(0xFF15382C),
    onSecondaryContainer = DarkEmeraldAccent,
    tertiary = DarkGoldAccent,
    onTertiary = DarkLibraryBg,
    tertiaryContainer = Color(0xFF3A2D14),
    onTertiaryContainer = ManuscriptGoldSoft,
    background = DarkLibraryBg,
    onBackground = DarkInkText,
    surface = DarkLibrarySurface,
    onSurface = DarkInkText,
    surfaceVariant = DarkLibrarySurfaceHigh,
    onSurfaceVariant = Color(0xFFA6B4C2),
    outline = DarkOutlineStone,
    error = Color(0xFFE57373),
    onError = DarkLibraryBg,
    errorContainer = Color(0xFF4B1D1E),
    onErrorContainer = CrimsonSoft
)

val RasheedShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RasheedTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RasheedDarkColorScheme else RasheedLightColorScheme

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RasheedTypography,
            shapes = RasheedShapes,
            content = content
        )
    }
}
