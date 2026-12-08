package com.yupay.app.core.design.color

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Fresh Market — Minimal Editorial color palette.
 *
 * Contrast pairs verified for WCAG AA:
 * - ForestGreen (#1E5631) on WarmCream (#FAF8F3): ~8.4:1
 * - OnPrimary (#FFFFFF) on ForestGreen (#1E5631): ~8.8:1
 * - InkPrimary (#1B1E1A) on WarmCream (#FAF8F3): ~15.8:1
 * - InkSecondary (#525A51) on WarmCream (#FAF8F3): ~6.6:1
 * - TerracottaError (#B33A2B) on WarmCream (#FAF8F3): ~5.6:1
 */
object YupayColors {
    // Light — Warm market paper surfaces
    val WarmCream = Color(0xFFFAF8F3)
    val SoftSand = Color(0xFFF3EFE6)
    val CrispPaper = Color(0xFFFFFFFF)
    val HairlineDivider = Color(0xFFE3DDD0)
    val SubtleOutline = Color(0xFFCFC7B8)

    // Light — Ink hierarchy
    val InkPrimary = Color(0xFF1B1E1A)
    val InkSecondary = Color(0xFF525A51)
    val InkMuted = Color(0xFF6E766C)

    // Brand — Forest green reserved for primary actions & active state
    val ForestGreen = Color(0xFF1E5631)
    val ForestGreenPressed = Color(0xFF174326)
    val SageWash = Color(0xFFE4EFE7)
    val OnSageWash = Color(0xFF143B21)

    // Natural semantic accents
    val HarvestAmber = Color(0xFF8A5A00)
    val HarvestAmberContainer = Color(0xFFFDF2DC)
    val TerracottaError = Color(0xFFB33A2B)
    val TerracottaContainer = Color(0xFFFBE9E7)
    val SlateOffline = Color(0xFF475569)
    val SlateOfflineContainer = Color(0xFFECEFF3)

    // Dark — Softened charcoal surfaces with high readability
    val DarkBackground = Color(0xFF141614)
    val DarkSurface = Color(0xFF1C201C)
    val DarkSurfaceHigh = Color(0xFF252A25)
    val DarkOutline = Color(0xFF3A413A)
    val DarkInkPrimary = Color(0xFFF2F0EA)
    val DarkInkSecondary = Color(0xFFB8BEB6)
    val DarkForestPrimary = Color(0xFF7AD096)
    val DarkOnForestPrimary = Color(0xFF0B2B16)
    val DarkSageContainer = Color(0xFF1F3B28)
    val DarkOnSageContainer = Color(0xFFC8EBD2)
    val DarkError = Color(0xFFF28B82)
    val DarkOnError = Color(0xFF410E0B)
    val DarkErrorContainer = Color(0xFF5A1D17)
}

internal val YupayLightColorScheme = lightColorScheme(
    primary = YupayColors.ForestGreen,
    onPrimary = Color.White,
    primaryContainer = YupayColors.SageWash,
    onPrimaryContainer = YupayColors.OnSageWash,
    secondary = YupayColors.InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = YupayColors.SoftSand,
    onSecondaryContainer = YupayColors.InkPrimary,
    tertiary = YupayColors.HarvestAmber,
    onTertiary = Color.White,
    tertiaryContainer = YupayColors.HarvestAmberContainer,
    onTertiaryContainer = YupayColors.InkPrimary,
    background = YupayColors.WarmCream,
    onBackground = YupayColors.InkPrimary,
    surface = YupayColors.WarmCream,
    onSurface = YupayColors.InkPrimary,
    surfaceVariant = YupayColors.SoftSand,
    onSurfaceVariant = YupayColors.InkSecondary,
    surfaceContainerLowest = YupayColors.CrispPaper,
    surfaceContainerLow = YupayColors.WarmCream,
    surfaceContainer = YupayColors.SoftSand,
    surfaceContainerHigh = YupayColors.CrispPaper,
    outline = YupayColors.SubtleOutline,
    outlineVariant = YupayColors.HairlineDivider,
    error = YupayColors.TerracottaError,
    onError = Color.White,
    errorContainer = YupayColors.TerracottaContainer,
    onErrorContainer = YupayColors.TerracottaError,
)

internal val YupayDarkColorScheme = darkColorScheme(
    primary = YupayColors.DarkForestPrimary,
    onPrimary = YupayColors.DarkOnForestPrimary,
    primaryContainer = YupayColors.DarkSageContainer,
    onPrimaryContainer = YupayColors.DarkOnSageContainer,
    secondary = YupayColors.DarkInkSecondary,
    onSecondary = YupayColors.DarkBackground,
    secondaryContainer = YupayColors.DarkSurfaceHigh,
    onSecondaryContainer = YupayColors.DarkInkPrimary,
    tertiary = Color(0xFFE8B963),
    onTertiary = Color(0xFF332000),
    tertiaryContainer = Color(0xFF473009),
    onTertiaryContainer = Color(0xFFFDF2DC),
    background = YupayColors.DarkBackground,
    onBackground = YupayColors.DarkInkPrimary,
    surface = YupayColors.DarkBackground,
    onSurface = YupayColors.DarkInkPrimary,
    surfaceVariant = YupayColors.DarkSurface,
    onSurfaceVariant = YupayColors.DarkInkSecondary,
    surfaceContainerLowest = YupayColors.DarkBackground,
    surfaceContainerLow = YupayColors.DarkSurface,
    surfaceContainer = YupayColors.DarkSurface,
    surfaceContainerHigh = YupayColors.DarkSurfaceHigh,
    outline = YupayColors.DarkOutline,
    outlineVariant = Color(0xFF2B312B),
    error = YupayColors.DarkError,
    onError = YupayColors.DarkOnError,
    errorContainer = YupayColors.DarkErrorContainer,
    onErrorContainer = YupayColors.DarkError,
)
