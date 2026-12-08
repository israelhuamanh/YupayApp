package com.yupay.app.feature.orders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayEmptyState
import com.yupay.app.core.components.YupayPriceText
import com.yupay.app.core.components.YupaySecondaryButton
import com.yupay.app.core.components.YupayUnitLabel
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.core.design.typography.YupayTypography
import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.OrderItem

/**
 * Read-only historical order detail screen.
 * Displays immutable snapshots stored in [Order] and [OrderItem] without querying the live catalog.
 */
@Composable
fun OrderDetailScreen(
    order: Order?,
    notFound: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                horizontal = AppSpacing.ScreenHorizontal,
                vertical = AppSpacing.Md,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
        ) {
            item(key = "top_bar") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.defaultMinSize(
                            minWidth = AppSpacing.MinTouchTarget,
                            minHeight = AppSpacing.MinTouchTarget,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a Pedidos",
                        )
                    }
                    Text(
                        text = "Detalle del pedido",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            when {
                notFound -> {
                    item(key = "not_found") {
                        YupayEmptyState(
                            title = "Pedido no encontrado",
                            subtitle = "El pedido solicitado no está disponible en el historial.",
                            action = {
                                YupaySecondaryButton(
                                    text = "Volver al historial",
                                    onClick = onBack,
                                    modifier = Modifier.padding(top = AppSpacing.Xs),
                                )
                            },
                        )
                    }
                }

                order == null -> {
                    item(key = "loading") {
                        com.yupay.app.core.components.YupayInlineLoadingIndicator(
                            label = "Cargando detalle del pedido…",
                            modifier = Modifier.padding(vertical = AppSpacing.Lg),
                        )
                    }
                }

                else -> {
                    item(key = "meta") {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs)) {
                            Text(
                                text = formatOrderTimestamp(order.createdAt),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Registrado por: ${order.workerNameSnapshot}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        YupayDivider(modifier = Modifier.padding(top = AppSpacing.Sm))
                    }

                    items(items = order.items, key = { it.id }) { item ->
                        OrderDetailLineRow(item = item)
                        YupayDivider()
                    }

                    item(key = "total") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AppSpacing.Sm),
                        ) {
                            Text(
                                text = "Total del pedido",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            YupayPriceText(
                                amount = order.totalAmount,
                                style = YupayTypography.PriceLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderDetailLineRow(item: OrderItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.Xs),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = item.productNameSnapshot,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            YupayUnitLabel(unit = item.unitSnapshot)
        }
        YupayPriceText(amount = item.lineAmount)
    }
}
