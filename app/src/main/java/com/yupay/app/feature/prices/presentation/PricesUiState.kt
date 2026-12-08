package com.yupay.app.feature.prices.presentation

import com.yupay.app.core.utils.MoneyError
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import java.math.BigDecimal
import java.util.Locale

data class InlinePriceEditState(
    val productId: String,
    val expectedVersion: Long,
    val originalPrice: BigDecimal,
    val draftInput: String,
    val priceError: String? = null,
    val isSaving: Boolean = false,
    val externalUpdatedProduct: Product? = null,
)

data class ProductEditorSheetState(
    val editingProductId: String? = null,
    val expectedVersion: Long? = null,
    val nameInput: String = "",
    val unit: ProductUnit = ProductUnit.KG,
    val priceInput: String = "",
    val nameError: String? = null,
    val priceError: String? = null,
    val isSaving: Boolean = false,
) {
    val isEditMode: Boolean
        get() = editingProductId != null
}

enum class ConflictSource {
    INLINE,
    EDITOR_SHEET,
}

data class PriceConflictState(
    val source: ConflictSource,
    val currentProduct: Product,
    val draftPriceInput: String,
)

data class PricesUiState(
    val isLoading: Boolean = true,
    val products: List<Product> = emptyList(),
    val searchQuery: String = "",
    val showInactive: Boolean = false,
    val inlineEdit: InlinePriceEditState? = null,
    val editorSheet: ProductEditorSheetState? = null,
    val pendingDeactivateProduct: Product? = null,
    val conflict: PriceConflictState? = null,
    val errorMessage: String? = null,
    val isMutating: Boolean = false,
) {
    val activeProducts: List<Product>
        get() = products.filter { it.isActive }.sortedBy { it.name.lowercase(Locale.ROOT) }

    val inactiveProducts: List<Product>
        get() = products.filter { !it.isActive }.sortedBy { it.name.lowercase(Locale.ROOT) }

    val visibleProducts: List<Product>
        get() {
            val base = if (showInactive) inactiveProducts else activeProducts
            val q = searchQuery.trim().lowercase(Locale.ROOT)
            if (q.isEmpty()) return base
            return base.filter { it.name.lowercase(Locale.ROOT).contains(q) }
        }

    val isSearchActive: Boolean
        get() = searchQuery.isNotBlank()
}

internal fun MoneyError.toUserMessage(): String = when (this) {
    MoneyError.Empty -> "Ingresa un precio."
    MoneyError.InvalidFormat -> "Ingresa un importe numérico válido."
    MoneyError.Negative -> "El precio no puede ser negativo."
    MoneyError.TooManyDecimals -> "Usa como máximo dos decimales (ej. 10.50)."
    MoneyError.ExceedsMaximum -> "El importe supera el máximo permitido (S/ 9,999,999,999.99)."
}
