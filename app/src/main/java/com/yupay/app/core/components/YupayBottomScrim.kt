package com.yupay.app.core.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SCRIM_BASE_HEIGHT = 112.dp
private val NAV_BAR_VISUAL_HEIGHT = 64.dp
private val NAV_BAR_BOTTOM_MARGIN = 12.dp
private val NAV_BAR_EXTRA_CLEARANCE = 20.dp

/**
 * Total bottom content padding required on scrollable main screens so the final item
 * never hides behind [YupayFloatingNavBar] or the system navigation bar.
 */
@Composable
fun yupayNavBarBottomClearance(): Dp {
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return navBarInset + NAV_BAR_BOTTOM_MARGIN + NAV_BAR_VISUAL_HEIGHT + NAV_BAR_EXTRA_CLEARANCE
}

/**
 * Subtle bottom fade scrim placed behind [YupayFloatingNavBar] so scrolling content
 * transitions cleanly into the background without harsh clipping.
 */
@Composable
fun YupayBottomScrim(
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.background,
) {
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val brush = remember(backgroundColor) {
        Brush.verticalGradient(
            0.0f to backgroundColor.copy(alpha = 0.0f),
            0.35f to backgroundColor.copy(alpha = 0.35f),
            0.70f to backgroundColor.copy(alpha = 0.80f),
            1.0f to backgroundColor.copy(alpha = 0.98f),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(navBarInset + SCRIM_BASE_HEIGHT)
            .background(brush),
    )
}
