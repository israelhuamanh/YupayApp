package com.yupay.app.feature.workers.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayEmptyState
import com.yupay.app.core.components.YupayInlineLoadingIndicator
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupayTextField
import com.yupay.app.core.design.shape.YupayShapes
import com.yupay.app.core.design.spacing.AppSpacing
import com.yupay.app.domain.model.Worker

/**
 * First-use worker selection screen.
 * Allows selecting an existing worker or creating a new one without traditional login.
 */
@Composable
fun WorkerSelectionScreen(
    state: WorkersUiState,
    onWorkerClick: (String) -> Unit,
    onConfirmSelection: () -> Unit,
    onNewWorkerNameChanged: (String) -> Unit,
    onCreateWorker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Md),
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = AppSpacing.Xl),
        ) {
            Text(
                text = "¿Quién está atendiendo?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Elige tu nombre o regístralo para identificar tus actualizaciones de precios y pedidos.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            YupayDivider()

            when {
                state.isLoading -> {
                    YupayInlineLoadingIndicator(label = "Cargando trabajadores…")
                }

                state.isEmpty -> {
                    YupayEmptyState(
                        title = "Aún no hay trabajadores registrados",
                        subtitle = "Escribe tu nombre abajo para comenzar.",
                    )
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                        state.workers.forEach { worker ->
                            WorkerOptionRow(
                                worker = worker,
                                isSelected = worker.id == state.pendingWorkerId,
                                onClick = { onWorkerClick(worker.id) },
                            )
                        }
                    }

                    Spacer(Modifier.height(AppSpacing.Xxs))

                    YupayPrimaryButton(
                        text = "Continuar",
                        onClick = onConfirmSelection,
                        enabled = state.canConfirmInitialSelection && !state.isCreatingWorker,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(Modifier.height(AppSpacing.Xs))
            YupayDivider()

            Text(
                text = "Agregar trabajador nuevo",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            YupayTextField(
                value = state.newWorkerNameInput,
                onValueChange = onNewWorkerNameChanged,
                label = "Nombre del trabajador",
                placeholder = "Ej. María",
                errorText = state.inputError?.toUserMessage(),
                enabled = !state.isCreatingWorker,
            )

            YupayPrimaryButton(
                text = if (state.isCreatingWorker) "Guardando…" else "Registrar y continuar",
                onClick = onCreateWorker,
                enabled = !state.isCreatingWorker,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun WorkerOptionRow(
    worker: Worker,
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
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppSpacing.MinTouchTarget)
            .semantics { selected = isSelected },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.Md, vertical = AppSpacing.Sm),
        ) {
            Text(
                text = worker.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Seleccionado",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

internal fun WorkerInputError.toUserMessage(): String = when (this) {
    WorkerInputError.Empty -> "Ingresa un nombre para continuar."
    WorkerInputError.TooShort -> "El nombre debe tener al menos 2 caracteres."
    WorkerInputError.TooLong -> "El nombre no puede superar los 60 caracteres."
    is WorkerInputError.Duplicate -> "Ya existe un trabajador llamado \"$normalizedName\"."
    is WorkerInputError.Unexpected -> message
}
