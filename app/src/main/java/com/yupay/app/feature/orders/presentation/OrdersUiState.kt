package com.yupay.app.feature.orders.presentation

import com.yupay.app.core.utils.MoneyError
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.Worker
import java.math.BigDecimal
import java.util.Locale

data class OrderDraftLine(
    val productId: String,
    val productName: String,
    val unit: ProductUnit,
    val referencePrice: BigDecimal,
    val amountInput: String = "",
    val parsedAmount: BigDecimal? = null,
    val amountError: String? = null,
    val isProductAvailable: Boolean = true,
) {
    val isValidForSubmit: Boolean
        get() = isProductAvailable && parsedAmount != null && amountError == null
}

data class OrderDraftState(
    val startedByWorkerId: String?,
    val startedByWorkerName: String?,
    val workerChangedDuringDraft: Boolean = false,
    val searchQuery: String = "",
    val lines: List<OrderDraftLine> = emptyList(),
    val totalAmount: BigDecimal = MoneyUtils.MIN_AMOUNT,
    val totalExceedsMax: Boolean = false,
    val isConfirmationVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val submitError: String? = null,
) {
    val selectedProductIds: Set<String>
        get() = lines.mapTo(HashSet()) { it.productId }

    val hasUnavailableProducts: Boolean
        get() = lines.any { !it.isProductAvailable }

    val hasInvalidOrEmptyLines: Boolean
        get() = lines.any { !it.isValidForSubmit }

    fun canSubmit(activeWorker: Worker?): Boolean =
        activeWorker != null &&
            !workerChangedDuringDraft &&
            lines.isNotEmpty() &&
            !hasUnavailableProducts &&
            !hasInvalidOrEmptyLines &&
            !totalExceedsMax &&
            !isSubmitting
}

data class OrdersUiState(
    val isLoading: Boolean = true,
    val orders: List<Order> = emptyList(),
    val activeProducts: List<Product> = emptyList(),
    val activeWorker: Worker? = null,
    val draft: OrderDraftState? = null,
    val selectedOrderDetail: Order? = null,
    val detailNotFound: Boolean = false,
    val errorMessage: String? = null,
    val lastCreatedOrderId: String? = null,
) {
    val filteredAvailableProducts: List<Product>
        get() {
            val selectedIds = draft?.selectedProductIds ?: emptySet()
            val query = draft?.searchQuery?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return activeProducts
                .filter { it.id !in selectedIds }
                .filter { query.isEmpty() || it.name.lowercase(Locale.ROOT).contains(query) }
        }
}

internal fun MoneyError.toOrderLineMessage(): String = when (this) {
    MoneyError.Empty -> "Ingresa el importe."
    MoneyError.InvalidFormat -> "Importe inválido."
    MoneyError.Negative -> "No puede ser negativo."
    MoneyError.TooManyDecimals -> "Máximo dos decimales (ej. 8.50)."
    MoneyError.ExceedsMaximum -> "Supera el máximo permitido."
}
