package com.yupay.app.feature.prices.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yupay.app.core.components.YupayMoneyTextField
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupaySecondaryButton
import com.yupay.app.core.components.YupayTextField
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.feature.prices.presentation.ProductEditorSheetState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductEditorSheet(
    state: ProductEditorSheetState,
    onNameChanged: (String) -> Unit,
    onUnitChanged: (ProductUnit) -> Unit,
    onPriceChanged: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Md),
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = AppSpacing.ScreenHorizontal,
                    end = AppSpacing.ScreenHorizontal,
                    bottom = AppSpacing.Xl,
                ),
        ) {
            Text(
                text = if (state.isEditMode) "Modificar producto" else "Nuevo producto",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            YupayTextField(
                value = state.nameInput,
                onValueChange = onNameChanged,
                label = "Nombre del producto",
                placeholder = "Ej. Papa amarilla",
                errorText = state.nameError,
                enabled = !state.isSaving,
            )

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                Text(
                    text = "Unidad de venta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ProductUnit.entries.forEach { unit ->
                        val isSelected = state.unit == unit
                        Surface(
                            onClick = { if (!state.isSaving) onUnitChanged(unit) },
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
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
                                .semantics { selected = isSelected },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(AppSpacing.Sm),
                            ) {
                                Text(
                                    text = "${unit.displayLabel} (${unit.code})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }

            YupayMoneyTextField(
                value = state.priceInput,
                onValueChange = onPriceChanged,
                label = "Precio de referencia",
                errorText = state.priceError,
                enabled = !state.isSaving,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                YupaySecondaryButton(
                    text = "Cancelar",
                    onClick = onDismiss,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f),
                )
                YupayPrimaryButton(
                    text = if (state.isSaving) "Guardando…" else "Guardar",
                    onClick = onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
