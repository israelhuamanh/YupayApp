package com.yupay.app.feature.prices.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayIcons
import com.yupay.app.core.components.yupayNavBarBottomClearance
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing

/**
 * Phase 2 placeholder for the Precios destination.
 * Product catalog and inline price editing will be implemented in Phase 3.
 */
@Composable
fun PricesPlaceholderScreen(
    activeWorkerName: String,
    onSwitchWorkerClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(AppSpacing.Md),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = AppSpacing.Lg,
                bottom = yupayNavBarBottomClearance(),
            ),
    ) {
        DestinationHeader(
            title = "Precios",
            activeWorkerName = activeWorkerName,
            onSwitchWorkerClick = onSwitchWorkerClick,
        )
        YupayDivider()
        Text(
            text = "Destino principal de gestión de precios y productos.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun DestinationHeader(
    title: String,
    activeWorkerName: String,
    onSwitchWorkerClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            onClick = onSwitchWorkerClick,
            shape = YupayShapes.Small,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .defaultMinSize(minWidth = AppSpacing.MinTouchTarget, minHeight = AppSpacing.MinTouchTarget)
                .semantics {
                    contentDescription = "Trabajador activo: $activeWorkerName. Tocar para cambiar."
                },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                modifier = Modifier.padding(horizontal = AppSpacing.Sm, vertical = AppSpacing.Xs),
            ) {
                Icon(
                    imageVector = YupayIcons.Worker,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = activeWorkerName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
