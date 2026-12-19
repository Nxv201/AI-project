@file:Suppress("MatchingDeclarationName")

package com.nxv.fundmate.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Colours that Material 3's ColorScheme has no slot for. Read via [FundMateTheme.colors]. */
@Immutable
data class FundMateColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    /** Readable text in the warning hue, e.g. "Gần vượt ngân sách". */
    val warningText: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
    /** Text/icon colour to use on the hero gradient. */
    val onHero: Color
)

internal val LightFundMateColors = FundMateColors(
    income = Color(0xFF12A150),
    expense = Color(0xFFE5484D),
    warning = Color(0xFFF5A524),
    warningText = Color(0xFF9A6200),
    heroGradientStart = Color(0xFF0B6E4F),
    heroGradientEnd = Color(0xFF149E6C),
    onHero = Color.White
)

internal val DarkFundMateColors = FundMateColors(
    income = Color(0xFF6EE7A0),
    expense = Color(0xFFFF8A8D),
    warning = Color(0xFFFFC75F),
    warningText = Color(0xFFFFC75F),
    heroGradientStart = Color(0xFF0F5A42),
    heroGradientEnd = Color(0xFF118560),
    onHero = Color.White
)

internal val LocalFundMateColors = staticCompositionLocalOf { LightFundMateColors }

internal val CategoryOrange = Color(0xFFFF8A3D)
internal val CategoryBlue = Color(0xFF3B82F6)
internal val CategoryPink = Color(0xFFEC4899)
internal val CategoryPurple = Color(0xFF8B5CF6)
internal val CategoryYellow = Color(0xFFEAB308)
internal val CategoryRed = Color(0xFFEF4444)
internal val CategoryTeal = Color(0xFF14B8A6)
internal val CategoryGreen = Color(0xFF22C55E)
internal val CategoryIndigo = Color(0xFF6366F1)
internal val CategorySlate = Color(0xFF64748B)

/** Ten category colours; [categoryVisual] maps categories onto these. */
val CategoryPalette: List<Color> = listOf(
    CategoryOrange,
    CategoryBlue,
    CategoryPink,
    CategoryPurple,
    CategoryYellow,
    CategoryRed,
    CategoryTeal,
    CategoryGreen,
    CategoryIndigo,
    CategorySlate
)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF0E8A5F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF3E2),
    onPrimaryContainer = Color(0xFF00382A),
    secondary = Color(0xFF4D6357),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0E8D9),
    onSecondaryContainer = Color(0xFF0A2016),
    tertiary = Color(0xFF3B6470),
    onTertiary = Color.White,
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF171D1A),
    surface = Color.White,
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFE3EAE6),
    onSurfaceVariant = Color(0xFF414945),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F8F7),
    surfaceContainer = Color(0xFFEFF3F1),
    surfaceContainerHigh = Color(0xFFE9EEEB),
    surfaceContainerHighest = Color(0xFFE3EAE6),
    outline = Color(0xFF707974),
    outlineVariant = Color(0xFFC0C9C3),
    error = Color(0xFFE5484D),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF410006)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF5FD9A6),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF0B5A42),
    onPrimaryContainer = Color(0xFFCFF3E2),
    secondary = Color(0xFFB4CCBD),
    onSecondary = Color(0xFF203529),
    secondaryContainer = Color(0xFF364B3F),
    onSecondaryContainer = Color(0xFFD0E8D9),
    tertiary = Color(0xFFA3CDDA),
    onTertiary = Color(0xFF043641),
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFDFE4E0),
    surface = Color(0xFF1A211E),
    onSurface = Color(0xFFDFE4E0),
    surfaceVariant = Color(0xFF2A322E),
    onSurfaceVariant = Color(0xFFC0C9C3),
    surfaceContainerLowest = Color(0xFF0B100E),
    surfaceContainerLow = Color(0xFF151B18),
    surfaceContainer = Color(0xFF1A211E),
    surfaceContainerHigh = Color(0xFF242B28),
    surfaceContainerHighest = Color(0xFF2F3633),
    outline = Color(0xFF8A938E),
    outlineVariant = Color(0xFF414945),
    error = Color(0xFFFF8A8D),
    onError = Color(0xFF68000F),
    errorContainer = Color(0xFF93000F),
    onErrorContainer = Color(0xFFFFDAD9)
)

/** Gradient of the group fund card (teal); both ends keep white text above 4.5:1. */
val LightGroupGradient = listOf(Color(0xFF0F766E), Color(0xFF0D8379))
val DarkGroupGradient = listOf(Color(0xFF0C4F49), Color(0xFF11756C))

private const val DARK_BACKGROUND_LUMINANCE = 0.5f

/** Group fund gradient for the current theme. */
@Composable
fun groupFundGradient(): List<Color> =
    if (MaterialTheme.colorScheme.background.luminance() < DARK_BACKGROUND_LUMINANCE) {
        DarkGroupGradient
    } else {
        LightGroupGradient
    }
