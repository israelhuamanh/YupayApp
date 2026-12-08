package com.yupay.app.feature.orders.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yupay.app.core.utils.MoneyError
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.repository.NewOrderLine
import com.yupay.app.domain.repository.OrderRepository
import com.yupay.app.domain.repository.ProductRepository
import com.yupay.app.domain.repository.WorkerRepository
import java.math.BigDecimal
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OrdersViewModel(
    private val orderRepository: OrderRepository,
    private val productRepository: ProductRepository,
    private val workerRepository: WorkerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrdersUiState())
    val uiState: StateFlow<OrdersUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                orderRepository.observeOrders(),
                productRepository.observeProducts(),
                workerRepository.observeSelectedWorker(),
            ) { orders, products, activeWorker ->
                Triple(orders, products, activeWorker)
            }.collect { (orders, products, activeWorker) ->
                val activeSorted = products
                    .filter { it.isActive }
                    .sortedBy { it.name.lowercase(Locale.ROOT) }
                val productsById = products.associateBy { it.id }

                _uiState.update { current ->
                    val reconciledDraft = current.draft?.let { draft ->
                        val updatedLines = draft.lines.map { line ->
                            val latest = productsById[line.productId]
                            if (latest == null || !latest.isActive) {
                                line.copy(isProductAvailable = false)
                            } else {
                                // Preserve user's manual amountInput untouched; update catalog reference info
                                line.copy(
                                    productName = latest.name,
                                    unit = latest.unit,
                                    referencePrice = latest.price,
                                    isProductAvailable = true,
                                )
                            }
                        }
                        val workerChanged = draft.startedByWorkerId != null &&
                            activeWorker?.id != draft.startedByWorkerId
                        recalculateTotals(
                            draft.copy(
                                lines = updatedLines,
                                workerChangedDuringDraft = workerChanged,
                                isConfirmationVisible = if (workerChanged) false else draft.isConfirmationVisible,
                            ),
                        )
                    }

                    current.copy(
                        isLoading = false,
                        orders = orders,
                        activeProducts = activeSorted,
                        activeWorker = activeWorker,
                        draft = reconciledDraft,
                    )
                }
            }
        }
    }

    // --- Draft lifecycle ---

    fun onStartNewOrder() {
        val worker = _uiState.value.activeWorker
        _uiState.update {
            it.copy(
                draft = OrderDraftState(
                    startedByWorkerId = worker?.id,
                    startedByWorkerName = worker?.displayName,
                ),
                lastCreatedOrderId = null,
                errorMessage = null,
            )
        }
    }

    fun onCancelDraft() {
        _uiState.update { it.copy(draft = null) }
    }

    fun onAcknowledgeWorkerChange() {
        val worker = _uiState.value.activeWorker ?: return
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(
                draft = draft.copy(
                    startedByWorkerId = worker.id,
                    startedByWorkerName = worker.displayName,
                    workerChangedDuringDraft = false,
                    submitError = null,
                ),
            )
        }
    }

    fun onDraftSearchChanged(query: String) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(searchQuery = query))
        }
    }

    fun onClearDraftSearch() {
        onDraftSearchChanged("")
    }

    fun onAddProductToDraft(product: Product) {
        if (!product.isActive) return
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            if (draft.lines.any { it.productId == product.id }) return@update state

            val newLine = OrderDraftLine(
                productId = product.id,
                productName = product.name,
                unit = product.unit,
                referencePrice = product.price,
            )
            state.copy(
                draft = recalculateTotals(
                    draft.copy(
                        lines = draft.lines + newLine,
                        submitError = null,
                    ),
                ),
            )
        }
    }

    fun onRemoveProductFromDraft(productId: String) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            val updated = draft.lines.filterNot { it.productId == productId }
            state.copy(
                draft = recalculateTotals(
                    draft.copy(
                        lines = updated,
                        submitError = null,
                    ),
                ),
            )
        }
    }

    fun onLineAmountChanged(productId: String, rawInput: String) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            val updatedLines = draft.lines.map { line ->
                if (line.productId != productId) {
                    line
                } else if (rawInput.isBlank()) {
                    line.copy(
                        amountInput = rawInput,
                        parsedAmount = null,
                        amountError = null,
                    )
                } else {
                    when (val result = MoneyUtils.parse(rawInput)) {
                        is MoneyValidationResult.Valid -> line.copy(
                            amountInput = rawInput,
                            parsedAmount = result.amount,
                            amountError = null,
                        )
                        is MoneyValidationResult.Invalid -> line.copy(
                            amountInput = rawInput,
                            parsedAmount = null,
                            amountError = result.error.toOrderLineMessage(),
                        )
                    }
                }
            }
            state.copy(
                draft = recalculateTotals(
                    draft.copy(
                        lines = updatedLines,
                        submitError = null,
                    ),
                ),
            )
        }
    }

    fun onRequestConfirmOrder() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (!draft.canSubmit(state.activeWorker)) return
        _uiState.update {
            it.copy(draft = draft.copy(isConfirmationVisible = true, submitError = null))
        }
    }

    fun onDismissConfirmOrder() {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            state.copy(draft = draft.copy(isConfirmationVisible = false))
        }
    }

    fun onConfirmCreateOrder() {
        val state = _uiState.value
        val worker = state.activeWorker ?: return
        val draft = state.draft ?: return
        if (!draft.canSubmit(worker)) return

        val orderLines = draft.lines.mapNotNull { line ->
            val validAmount = line.parsedAmount ?: return@mapNotNull null
            NewOrderLine(productId = line.productId, lineAmount = validAmount)
        }
        if (orderLines.size != draft.lines.size) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    draft = draft.copy(
                        isSubmitting = true,
                        isConfirmationVisible = false,
                        submitError = null,
                    ),
                )
            }

            val result = orderRepository.createOrder(
                workerId = worker.id,
                lines = orderLines,
            )

            result.fold(
                onSuccess = { created ->
                    _uiState.update {
                        it.copy(
                            draft = null,
                            lastCreatedOrderId = created.id,
                            errorMessage = null,
                        )
                    }
                },
                onFailure = { error ->
                    val message = when (error) {
                        is OrderValidationException -> error.message ?: "No se pudo registrar el pedido."
                        else -> error.message?.takeIf { it.isNotBlank() } ?: "No se pudo registrar el pedido."
                    }
                    _uiState.update { current ->
                        current.copy(
                            draft = current.draft?.copy(
                                isSubmitting = false,
                                isConfirmationVisible = false,
                                submitError = message,
                            ),
                        )
                    }
                },
            )
        }
    }

    fun onConsumeLastCreatedOrder() {
        _uiState.update { it.copy(lastCreatedOrderId = null) }
    }

    // --- Historical detail ---

    fun onLoadOrderDetail(orderId: String) {
        viewModelScope.launch {
            orderRepository.getOrderById(orderId).fold(
                onSuccess = { order ->
                    _uiState.update {
                        it.copy(
                            selectedOrderDetail = order,
                            detailNotFound = order == null,
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            selectedOrderDetail = null,
                            detailNotFound = true,
                        )
                    }
                },
            )
        }
    }

    fun onClearOrderDetail() {
        _uiState.update { it.copy(selectedOrderDetail = null, detailNotFound = false) }
    }

    private fun recalculateTotals(draft: OrderDraftState): OrderDraftState {
        val validAmounts = draft.lines.mapNotNull { it.parsedAmount }
        return when (val sumResult = MoneyUtils.sum(validAmounts)) {
            is MoneyValidationResult.Valid -> draft.copy(
                totalAmount = sumResult.amount,
                totalExceedsMax = false,
            )
            is MoneyValidationResult.Invalid -> {
                val exceeds = sumResult.error == MoneyError.ExceedsMaximum
                draft.copy(
                    totalAmount = validAmounts.fold(BigDecimal.ZERO) { acc, v -> acc.add(v) },
                    totalExceedsMax = exceeds,
                )
            }
        }
    }

    class Factory(
        private val orderRepository: OrderRepository,
        private val productRepository: ProductRepository,
        private val workerRepository: WorkerRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(OrdersViewModel::class.java))
            return OrdersViewModel(orderRepository, productRepository, workerRepository) as T
        }
    }
}
