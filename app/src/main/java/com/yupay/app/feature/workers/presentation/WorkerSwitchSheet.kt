package com.yupay.app.feature.workers.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yupay.app.core.components.YupayDivider
import com.yupay.app.core.components.YupayPrimaryButton
import com.yupay.app.core.components.YupayTextField
import com.yupay.app.core.design.spacing.AppSpacing

/**
 * Modal bottom sheet to switch active worker or add a new worker without leaving
 * the current navigation destination.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerSwitchSheet(
    state: WorkersUiState,
    onSelectWorker: (String) -> Unit,
    onNewWorkerNameChanged: (String) -> Unit,
    onCreateWorker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = "Cambiar trabajador",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            state.selectedWorker?.let { active ->
                Text(
                    text = "Activo ahora: ${active.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs)) {
                state.workers.forEach { worker ->
                    WorkerOptionRow(
                        worker = worker,
                        isSelected = worker.id == state.selectedWorker?.id,
                        onClick = { onSelectWorker(worker.id) },
                    )
                }
            }

            YupayDivider()

            Text(
                text = "Registrar otro trabajador",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            YupayTextField(
                value = state.newWorkerNameInput,
                onValueChange = onNewWorkerNameChanged,
                label = "Nombre del trabajador",
                placeholder = "Ej. Jorge",
                errorText = state.inputError?.toUserMessage(),
                enabled = !state.isCreatingWorker,
            )

            YupayPrimaryButton(
                text = if (state.isCreatingWorker) "Guardando…" else "Agregar y usar",
                onClick = onCreateWorker,
                enabled = !state.isCreatingWorker,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
