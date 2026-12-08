package com.yupay.app.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.yupay.app.core.design.color.YupayDarkColorScheme
import com.yupay.app.core.design.color.YupayLightColorScheme
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.typography.YupayTypography

/**
 * Root theme for YupayApp (Fresh Market — Minimal Editorial).
 * Dynamic Color is intentionally disabled by default to preserve brand identity and contrast.
 */
@Composable
fun YupayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) YupayDarkColorScheme else YupayLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = YupayTypography.MaterialTypography,
        shapes = YupayShapes.MaterialShapes,
        content = content,
    )
}
