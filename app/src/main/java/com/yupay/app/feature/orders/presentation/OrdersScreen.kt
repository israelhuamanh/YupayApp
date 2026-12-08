package com.yupay.app.feature.orders.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.yupay.app.core.components.StatusTone
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayEmptyState
import com.yupay.app.core.components.YupayInlineLoadingIndicator
import com.yupay.app.core.components.YupayPriceText
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupayStatusBanner
import com.yupay.app.core.components.yupayNavBarBottomClearance
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.domain.model.Order
import com.yupay.app.feature.prices.presentation.DestinationHeader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ORDER_DATE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm", Locale.getDefault())

internal fun formatOrderTimestamp(instant: Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(ORDER_DATE_TIME_FORMATTER)

@Composable
fun OrdersScreen(
    state: OrdersUiState,
    activeWorkerName: String,
    onSwitchWorkerClick: () -> Unit,
    onNewOrderClick: () -> Unit,
    onOrderClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = AppSpacing.ScreenHorizontal,
            end = AppSpacing.ScreenHorizontal,
            top = AppSpacing.Lg,
            bottom = yupayNavBarBottomClearance(),
        ),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Md)) {
                DestinationHeader(
                    title = "Pedidos",
                    activeWorkerName = activeWorkerName,
                    onSwitchWorkerClick = onSwitchWorkerClick,
                )

                YupayPrimaryButton(
                    text = "Nuevo pedido",
                    onClick = onNewOrderClick,
                    modifier = Modifier.fillMaxWidth(),
                )

                state.errorMessage?.let { error ->
                    YupayStatusBanner(tone = StatusTone.Error, message = error)
                }

                YupayDivider()
            }
        }

        when {
            state.isLoading -> {
                item(key = "loading") {
                    YupayInlineLoadingIndicator(
                        label = "Cargando pedidos…",
                        modifier = Modifier.padding(vertical = AppSpacing.Lg),
                    )
                }
            }

            state.orders.isEmpty() -> {
                item(key = "empty") {
                    YupayEmptyState(
                        title = "Aún no hay pedidos registrados",
                        subtitle = "Crea un nuevo pedido seleccionando productos activos e ingresando sus importes.",
                    )
                }
            }

            else -> {
                items(items = state.orders, key = { it.id }) { order ->
                    OrderHistoryRow(
                        order = order,
                        onClick = { onOrderClick(order.id) },
                    )
                    YupayDivider()
                }
            }
        }
    }
}

@Composable
private fun OrderHistoryRow(
    order: Order,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = AppSpacing.Sm),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = formatOrderTimestamp(order.createdAt),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val countLabel = if (order.items.size == 1) "1 producto" else "${order.items.size} productos"
            Text(
                text = "${order.workerNameSnapshot} · $countLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        YupayPriceText(amount = order.totalAmount)
    }
}
