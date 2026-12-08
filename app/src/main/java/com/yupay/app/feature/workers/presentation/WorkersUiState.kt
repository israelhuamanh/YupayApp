package com.yupay.app.feature.workers.presentation

import com.yupay.app.domain.model.Worker

sealed interface WorkerInputError {
    data object Empty : WorkerInputError
    data object TooShort : WorkerInputError
    data object TooLong : WorkerInputError
    data class Duplicate(val normalizedName: String) : WorkerInputError
    data class Unexpected(val message: String) : WorkerInputError
}

/**
 * Immutable UI state for worker selection, creation, and switching.
 */
data class WorkersUiState(
    val isLoading: Boolean = true,
    val workers: List<Worker> = emptyList(),
    val selectedWorker: Worker? = null,
    val pendingWorkerId: String? = null,
    val newWorkerNameInput: String = "",
    val isCreatingWorker: Boolean = false,
    val inputError: WorkerInputError? = null,
    val isSwitchSheetOpen: Boolean = false,
) {
    val isEmpty: Boolean
        get() = !isLoading && workers.isEmpty()

    val canConfirmInitialSelection: Boolean
        get() = pendingWorkerId != null && workers.any { it.id == pendingWorkerId }
}
