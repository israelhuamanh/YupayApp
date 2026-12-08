package com.yupay.app.feature.prices.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yupay.app.core.components.StatusTone
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayEmptyState
import com.yupay.app.core.components.YupayIcons
import com.yupay.app.core.components.YupayInlineLoadingIndicator
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupayStatusBanner
import com.yupay.app.core.components.yupayNavBarBottomClearance
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.feature.prices.presentation.components.InactiveProductRow
import com.yupay.app.feature.prices.presentation.components.ProductEditorSheet
import com.yupay.app.feature.prices.presentation.components.ProductRow

@Composable
fun PricesScreen(
    state: PricesUiState,
    activeWorkerId: String,
    activeWorkerName: String,
    onSwitchWorkerClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onShowInactiveChanged: (Boolean) -> Unit,
    onStartInlineEdit: (com.yupay.app.domain.model.Product) -> Unit,
    onInlineDraftChanged: (String) -> Unit,
    onSaveInlineEdit: (String) -> Unit,
    onCancelInlineEdit: () -> Unit,
    onOpenCreateProduct: () -> Unit,
    onOpenEditProduct: (com.yupay.app.domain.model.Product) -> Unit,
    onDismissEditorSheet: () -> Unit,
    onEditorNameChanged: (String) -> Unit,
    onEditorUnitChanged: (com.yupay.app.domain.model.ProductUnit) -> Unit,
    onEditorPriceChanged: (String) -> Unit,
    onSaveEditorSheet: (String) -> Unit,
    onRequestDeactivate: (com.yupay.app.domain.model.Product) -> Unit,
    onCancelDeactivate: () -> Unit,
    onConfirmDeactivate: (String) -> Unit,
    onReactivateProduct: (com.yupay.app.domain.model.Product, String) -> Unit,
    onDiscardConflictDraft: () -> Unit,
    onContinueEditingAfterConflict: () -> Unit,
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
                    title = "Precios",
                    activeWorkerName = activeWorkerName,
                    onSwitchWorkerClick = onSwitchWorkerClick,
                )

                // Search bar
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text("Buscar producto…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (state.isSearchActive) {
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

                // Filter & Add action row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FilterChipButton(
                        label = "Activos (${state.activeProducts.size})",
                        isSelected = !state.showInactive,
                        onClick = { onShowInactiveChanged(false) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChipButton(
                        label = "Inactivos (${state.inactiveProducts.size})",
                        isSelected = state.showInactive,
                        onClick = { onShowInactiveChanged(true) },
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = onOpenCreateProduct,
                        shape = YupayShapes.Small,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.defaultMinSize(
                            minWidth = AppSpacing.MinTouchTarget,
                            minHeight = AppSpacing.MinTouchTarget,
                        ),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = AppSpacing.Sm),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Agregar producto",
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }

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
                        label = "Cargando productos…",
                        modifier = Modifier.padding(vertical = AppSpacing.Lg),
                    )
                }
            }

            state.visibleProducts.isEmpty() -> {
                item(key = "empty") {
                    when {
                        state.isSearchActive -> YupayEmptyState(
                            title = "Sin coincidencias",
                            subtitle = "No encontramos productos para \"${state.searchQuery.trim()}\".",
                        )
                        state.showInactive -> YupayEmptyState(
                            title = "No hay productos inactivos",
                            subtitle = "Los productos que desactives aparecerán aquí para poder reactivarlos.",
                        )
                        else -> YupayEmptyState(
                            title = "Aún no hay productos",
                            subtitle = "Agrega tu primer producto para empezar a gestionar precios.",
                            action = {
                                YupayPrimaryButton(
                                    text = "Agregar producto",
                                    onClick = onOpenCreateProduct,
                                    modifier = Modifier.padding(top = AppSpacing.Xs),
                                )
                            },
                        )
                    }
                }
            }

            state.showInactive -> {
                items(items = state.visibleProducts, key = { it.id }) { product ->
                    InactiveProductRow(
                        product = product,
                        isMutating = state.isMutating,
                        onReactivate = { onReactivateProduct(product, activeWorkerId) },
                    )
                    YupayDivider()
                }
            }

            else -> {
                items(items = state.visibleProducts, key = { it.id }) { product ->
                    ProductRow(
                        product = product,
                        inlineEdit = state.inlineEdit,
                        onStartInlineEdit = { onStartInlineEdit(product) },
                        onInlineDraftChanged = onInlineDraftChanged,
                        onSaveInlineEdit = { onSaveInlineEdit(activeWorkerId) },
                        onCancelInlineEdit = onCancelInlineEdit,
                        onEditFullProduct = { onOpenEditProduct(product) },
                        onRequestDeactivate = { onRequestDeactivate(product) },
                    )
                    YupayDivider()
                }
            }
        }
    }

    // Create / Edit product sheet
    state.editorSheet?.let { sheetState ->
        ProductEditorSheet(
            state = sheetState,
            onNameChanged = onEditorNameChanged,
            onUnitChanged = onEditorUnitChanged,
            onPriceChanged = onEditorPriceChanged,
            onSave = { onSaveEditorSheet(activeWorkerId) },
            onDismiss = onDismissEditorSheet,
        )
    }

    // Logical deactivation confirmation dialog
    state.pendingDeactivateProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { if (!state.isMutating) onCancelDeactivate() },
            title = { Text("Desactivar ${product.name}") },
            text = {
                Text(
                    "Este producto dejará de aparecer en el catálogo activo. " +
                        "No se eliminará permanentemente y podrás reactivarlo cuando quieras.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirmDeactivate(activeWorkerId) },
                    enabled = !state.isMutating,
                ) {
                    Text("Desactivar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelDeactivate,
                    enabled = !state.isMutating,
                ) {
                    Text("Cancelar")
                }
            },
        )
    }

    // Optimistic concurrency conflict dialog
    state.conflict?.let { conflict ->
        AlertDialog(
            onDismissRequest = onContinueEditingAfterConflict,
            title = { Text("Conflicto de actualización") },
            text = {
                Text(
                    "\"${conflict.currentProduct.name}\" fue actualizado recientemente a " +
                        "${MoneyUtils.formatPen(conflict.currentProduct.price)} (${conflict.currentProduct.unit.code}).\n\n" +
                        "Tu borrador (${conflict.draftPriceInput}) se ha conservado. " +
                        "¿Deseas descartar tu borrador o revisar y volver a guardar sobre la nueva versión?",
                )
            },
            confirmButton = {
                TextButton(onClick = onContinueEditingAfterConflict) {
                    Text("Revisar mi borrador")
                }
            },
            dismissButton = {
                TextButton(onClick = onDiscardConflictDraft) {
                    Text("Descartar borrador")
                }
            },
        )
    }
}

@Composable
private fun FilterChipButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = YupayShapes.Small,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
            .semantics { selected = isSelected },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = AppSpacing.Xs),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
