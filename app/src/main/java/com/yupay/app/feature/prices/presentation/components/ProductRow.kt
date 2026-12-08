package com.yupay.app.feature.prices.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.yupay.app.core.components.StatusTone
import com.yupay.app.core.components.YupayMoneyTextField
import com.yupay.app.core.components.YupayPriceText
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupaySecondaryButton
import com.yupay.app.core.components.YupayStatusBanner
import com.yupay.app.core.components.YupayUnitLabel
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.domain.model.Product
import com.yupay.app.feature.prices.presentation.InlinePriceEditState

@Composable
internal fun ProductRow(
    product: Product,
    inlineEdit: InlinePriceEditState?,
    onStartInlineEdit: () -> Unit,
    onInlineDraftChanged: (String) -> Unit,
    onSaveInlineEdit: () -> Unit,
    onCancelInlineEdit: () -> Unit,
    onEditFullProduct: () -> Unit,
    onRequestDeactivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (inlineEdit != null && inlineEdit.productId == product.id) {
        InlinePriceEditor(
            product = product,
            editState = inlineEdit,
            onDraftChanged = onInlineDraftChanged,
            onSave = onSaveInlineEdit,
            onCancel = onCancelInlineEdit,
            modifier = modifier,
        )
    } else {
        var menuExpanded by remember { mutableStateOf(false) }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
            modifier = modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
                .padding(vertical = AppSpacing.Sm),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                YupayUnitLabel(unit = product.unit)
            }

            YupayPriceText(amount = product.price)

            IconButton(
                onClick = onStartInlineEdit,
                modifier = Modifier.defaultMinSize(
                    minWidth = AppSpacing.MinTouchTarget,
                    minHeight = AppSpacing.MinTouchTarget,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Editar precio de ${product.name}",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.defaultMinSize(
                        minWidth = AppSpacing.MinTouchTarget,
                        minHeight = AppSpacing.MinTouchTarget,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Más opciones para ${product.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Modificar producto") },
                        onClick = {
                            menuExpanded = false
                            onEditFullProduct()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Desactivar",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRequestDeactivate()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun InlinePriceEditor(
    product: Product,
    editState: InlinePriceEditState,
    onDraftChanged: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.Sm),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            YupayUnitLabel(unit = product.unit)
        }

        editState.externalUpdatedProduct?.let { updated ->
            YupayStatusBanner(
                tone = StatusTone.Conflict,
                message = "Este producto cambió recientemente a ${MoneyUtils.formatPen(updated.price)}. Tu borrador se conserva.",
            )
        }

        YupayMoneyTextField(
            value = editState.draftInput,
            onValueChange = onDraftChanged,
            label = "Nuevo precio",
            errorText = editState.priceError,
            enabled = !editState.isSaving,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            YupaySecondaryButton(
                text = "Cancelar",
                onClick = onCancel,
                enabled = !editState.isSaving,
                modifier = Modifier.weight(1f),
            )
            YupayPrimaryButton(
                text = if (editState.isSaving) "Guardando…" else "Guardar",
                onClick = onSave,
                enabled = !editState.isSaving,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun InactiveProductRow(
    product: Product,
    isMutating: Boolean,
    onReactivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Sm),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
            .padding(vertical = AppSpacing.Sm),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Xxs),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
            ) {
                YupayUnitLabel(unit = product.unit)
                Text(
                    text = "Inactivo · ${MoneyUtils.formatPen(product.price)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        YupaySecondaryButton(
            text = "Reactivar",
            onClick = onReactivate,
            enabled = !isMutating,
        )
    }
}
