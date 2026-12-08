package com.yupay.app.feature.orders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.yupayNavBarBottomClearance
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.feature.prices.presentation.DestinationHeader

/**
 * Phase 2 placeholder for the Pedidos destination.
 * Order creation and history will be implemented in Phase 4.
 */
@Composable
fun OrdersPlaceholderScreen(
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
            title = "Pedidos",
            activeWorkerName = activeWorkerName,
            onSwitchWorkerClick = onSwitchWorkerClick,
        )
        YupayDivider()
        Text(
            text = "Destino principal de registro y consulta de pedidos.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
