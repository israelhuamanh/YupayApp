package com.yupay.app.feature.orders.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yupay.app.core.components.StatusTone
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayEmptyState
import com.yupay.app.core.components.YupayMoneyTextField
import com.yupay.app.core.components.YupayPriceText
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupaySecondaryButton
import com.yupay.app.core.components.YupayStatusBanner
import com.yupay.app.core.components.YupayUnitLabel
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.core.design.typography.YupayTypography
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.domain.model.Product

@Composable
fun CreateOrderScreen(
    state: OrdersUiState,
    onBack: () -> Unit,
    onAcknowledgeWorkerChange: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onAddProduct: (Product) -> Unit,
    onRemoveProduct: (String) -> Unit,
    onLineAmountChanged: (String, String) -> Unit,
    onRequestConfirm: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft ?: return
    val canSubmit = draft.canSubmit(state.activeWorker)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = AppSpacing.ScreenHorizontal,
                            vertical = AppSpacing.Sm,
                        ),
                ) {
                    if (draft.totalExceedsMax) {
                        YupayStatusBanner(
                            tone = StatusTone.Error,
                            message = "El total supera el máximo permitido (S/ 9,999,999,999.99).",
                        )
                    } else if (draft.lines.isNotEmpty() && draft.hasInvalidOrEmptyLines && !draft.hasUnavailableProducts) {
                        Text(
                            text = "Completa importes válidos en todos los productos para registrar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            val countText = if (draft.lines.size == 1) "1 producto" else "${draft.lines.size} productos"
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            YupayPriceText(
                                amount = draft.totalAmount,
                                style = YupayTypography.PriceLarge,
                            )
                        }

                        YupayPrimaryButton(
                            text = if (draft.isSubmitting) "Registrando…" else "Registrar pedido",
                            onClick = onRequestConfirm,
                            enabled = canSubmit,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding),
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nuevo pedido",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        state.activeWorker?.let { worker ->
                            Text(
                                text = "Trabajador: ${worker.displayName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (draft.workerChangedDuringDraft) {
                item(key = "worker_changed_warning") {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                        YupayStatusBanner(
                            tone = StatusTone.Conflict,
                            message = "El trabajador activo cambió durante este pedido. Confirma si deseas registrarlo con ${state.activeWorker?.displayName ?: "el trabajador actual"}.",
                        )
                        YupaySecondaryButton(
                            text = "Continuar con ${state.activeWorker?.displayName ?: "trabajador actual"}",
                            onClick = onAcknowledgeWorkerChange,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            draft.submitError?.let { error ->
                item(key = "submit_error") {
                    YupayStatusBanner(tone = StatusTone.Error, message = error)
                }
            }

            // Selected draft lines
            if (draft.lines.isNotEmpty()) {
                item(key = "selected_header") {
                    Text(
                        text = "Productos en el pedido",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                items(items = draft.lines, key = { "line_${it.productId}" }) { line ->
                    DraftLineItem(
                        line = line,
                        onAmountChanged = { onLineAmountChanged(line.productId, it) },
                        onRemove = { onRemoveProduct(line.productId) },
                    )
                    YupayDivider()
                }
            }

            // Active product picker
            item(key = "picker_header") {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                    Text(
                        text = "Agregar productos activos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    OutlinedTextField(
                        value = draft.searchQuery,
                        onValueChange = onSearchChanged,
                        placeholder = { Text("Buscar producto activo…") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Buscar",
                            )
                        },
                        trailingIcon = {
                            if (draft.searchQuery.isNotBlank()) {
                                IconButton(
                                    onClick = onClearSearch,
                                    modifier = Modifier.defaultMinSize(
                                        minWidth = AppSpacing.MinTouchTarget,
                                        minHeight = AppSpacing.MinTouchTarget,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Limpiar búsqueda",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = YupayShapes.Small,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val available = state.filteredAvailableProducts
            if (available.isEmpty()) {
                item(key = "no_available") {
                    YupayEmptyState(
                        title = if (state.activeProducts.isEmpty()) {
                            "No hay productos activos en el catálogo"
                        } else if (draft.searchQuery.isNotBlank()) {
                            "Sin coincidencias"
                        } else {
                            "Todos los productos activos ya fueron agregados"
                        },
                        subtitle = if (state.activeProducts.isEmpty()) {
                            "Registra productos activos en Precios para poder crear pedidos."
                        } else {
                            "Puedes ajustar los importes arriba o retirar productos."
                        },
                    )
                }
            } else {
                items(items = available, key = { "pick_${it.id}" }) { product ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
                            .padding(vertical = AppSpacing.Xs),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                            ) {
                                YupayUnitLabel(unit = product.unit)
                                Text(
                                    text = "Ref: ${MoneyUtils.formatPen(product.price)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        IconButton(
                            onClick = { onAddProduct(product) },
                            modifier = Modifier.defaultMinSize(
                                minWidth = AppSpacing.MinTouchTarget,
                                minHeight = AppSpacing.MinTouchTarget,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Agregar ${product.name}",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    YupayDivider()
                }
            }
        }
    }

    if (draft.isConfirmationVisible) {
        val countText = if (draft.lines.size == 1) "1 producto" else "${draft.lines.size} productos"
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = { Text("Confirmar pedido") },
            text = {
                Text(
                    "Registrar pedido con $countText por un total de ${MoneyUtils.formatPen(draft.totalAmount)} " +
                        "a nombre de ${state.activeWorker?.displayName ?: ""}.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmCreate,
                    enabled = !draft.isSubmitting,
                ) {
                    Text("Registrar")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text("Cancelar")
                }
            },
        )
    }
}

@Composable
private fun DraftLineItem(
    line: OrderDraftLine,
    onAmountChanged: (String) -> Unit,
    onRemove: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.Xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.productName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                ) {
                    YupayUnitLabel(unit = line.unit)
                    Text(
                        text = "Precio de referencia: ${MoneyUtils.formatPen(line.referencePrice)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.defaultMinSize(
                    minWidth = AppSpacing.MinTouchTarget,
                    minHeight = AppSpacing.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Retirar ${line.productName}",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (!line.isProductAvailable) {
            YupayStatusBanner(
                tone = StatusTone.Error,
                message = "Este producto fue desactivado. Retíralo para poder registrar el pedido.",
            )
        }

        YupayMoneyTextField(
            value = line.amountInput,
            onValueChange = onAmountChanged,
            label = "Importe del pedido",
            errorText = line.amountError,
            enabled = line.isProductAvailable,
        )
    }
}
