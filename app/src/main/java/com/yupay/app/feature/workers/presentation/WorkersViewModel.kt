package com.yupay.app.feature.workers.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yupay.app.domain.model.WorkerValidationException
import com.yupay.app.domain.repository.WorkerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WorkersViewModel(
    private val workerRepository: WorkerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorkersUiState())
    val uiState: StateFlow<WorkersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                workerRepository.observeWorkers(),
                workerRepository.observeSelectedWorker(),
            ) { workers, selected ->
                workers to selected
            }.collect { (workers, selected) ->
                _uiState.update { current ->
                    val validPendingId = when {
                        current.pendingWorkerId != null && workers.any { it.id == current.pendingWorkerId } ->
                            current.pendingWorkerId
                        selected != null -> selected.id
                        else -> null
                    }
                    current.copy(
                        isLoading = false,
                        workers = workers,
                        selectedWorker = selected,
                        pendingWorkerId = validPendingId,
                    )
                }
            }
        }
    }

    fun onPendingWorkerClick(workerId: String) {
        _uiState.update { it.copy(pendingWorkerId = workerId, inputError = null) }
    }

    fun onConfirmInitialSelection() {
        val workerId = _uiState.value.pendingWorkerId ?: return
        viewModelScope.launch {
            workerRepository.selectWorker(workerId)
        }
    }

    fun onSwitchWorkerSelected(workerId: String) {
        viewModelScope.launch {
            workerRepository.selectWorker(workerId)
            _uiState.update {
                it.copy(
                    isSwitchSheetOpen = false,
                    newWorkerNameInput = "",
                    inputError = null,
                )
            }
        }
    }

    fun onNewWorkerNameChanged(value: String) {
        _uiState.update {
            it.copy(
                newWorkerNameInput = value,
                inputError = null,
            )
        }
    }

    fun onCreateAndSelectWorker(closeSheetOnSuccess: Boolean = false) {
        if (_uiState.value.isCreatingWorker) return
        val rawName = _uiState.value.newWorkerNameInput
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingWorker = true, inputError = null) }
            val result = workerRepository.createWorker(rawName)
            result.fold(
                onSuccess = { created ->
                    workerRepository.selectWorker(created.id)
                    _uiState.update {
                        it.copy(
                            isCreatingWorker = false,
                            newWorkerNameInput = "",
                            inputError = null,
                            pendingWorkerId = created.id,
                            isSwitchSheetOpen = if (closeSheetOnSuccess) false else it.isSwitchSheetOpen,
                        )
                    }
                },
                onFailure = { error ->
                    val mapped = when (error) {
                        is WorkerValidationException.EmptyName -> WorkerInputError.Empty
                        is WorkerValidationException.TooShort -> WorkerInputError.TooShort
                        is WorkerValidationException.TooLong -> WorkerInputError.TooLong
                        is WorkerValidationException.DuplicateName -> WorkerInputError.Duplicate(error.normalizedName)
                        else -> WorkerInputError.Unexpected(error.message ?: "No se pudo registrar el trabajador.")
                    }
                    _uiState.update {
                        it.copy(
                            isCreatingWorker = false,
                            inputError = mapped,
                        )
                    }
                },
            )
        }
    }

    fun onOpenSwitchSheet() {
        _uiState.update { it.copy(isSwitchSheetOpen = true, inputError = null) }
    }

    fun onDismissSwitchSheet() {
        _uiState.update {
            it.copy(
                isSwitchSheetOpen = false,
                newWorkerNameInput = "",
                inputError = null,
            )
        }
    }

    class Factory(
        private val workerRepository: WorkerRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(WorkersViewModel::class.java))
            return WorkersViewModel(workerRepository) as T
        }
    }
}
