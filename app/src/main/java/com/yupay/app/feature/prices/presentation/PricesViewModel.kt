package com.yupay.app.feature.prices.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.ProductValidationException
import com.yupay.app.domain.repository.ProductRepository
import java.math.BigDecimal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PricesViewModel(
    private val productRepository: ProductRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PricesUiState())
    val uiState: StateFlow<PricesUiState> = _uiState.asStateFlow()

    init {
        observeCatalog()
    }

    private fun observeCatalog() {
        viewModelScope.launch {
            productRepository.observeProducts().collect { products ->
                _uiState.update { current ->
                    val updatedInline = current.inlineEdit?.let { edit ->
                        val latest = products.firstOrNull { it.id == edit.productId }
                        if (latest != null && latest.version != edit.expectedVersion) {
                            // Preserve user's draftInput without overwriting it; surface remote update
                            edit.copy(externalUpdatedProduct = latest)
                        } else {
                            edit
                        }
                    }
                    current.copy(
                        isLoading = false,
                        products = products,
                        inlineEdit = updatedInline,
                    )
                }
            }
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            productRepository.refresh().onFailure {
                _uiState.update { state ->
                    state.copy(errorMessage = "No se pudo actualizar el catálogo.")
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onClearSearch() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    fun onShowInactiveChanged(showInactive: Boolean) {
        _uiState.update {
            it.copy(
                showInactive = showInactive,
                inlineEdit = null,
            )
        }
    }

    // --- Inline price editing ---

    fun onStartInlineEdit(product: Product) {
        _uiState.update {
            it.copy(
                inlineEdit = InlinePriceEditState(
                    productId = product.id,
                    expectedVersion = product.version,
                    originalPrice = product.price,
                    draftInput = product.price.toPlainString(),
                ),
                conflict = null,
                errorMessage = null,
            )
        }
    }

    fun onInlineDraftChanged(value: String) {
        _uiState.update { state ->
            val current = state.inlineEdit ?: return@update state
            state.copy(inlineEdit = current.copy(draftInput = value, priceError = null))
        }
    }

    fun onCancelInlineEdit() {
        _uiState.update { it.copy(inlineEdit = null, conflict = null) }
    }

    fun onSaveInlineEdit(workerId: String) {
        val state = _uiState.value
        val edit = state.inlineEdit ?: return
        if (edit.isSaving) return

        val product = state.products.firstOrNull { it.id == edit.productId } ?: return
        val parsedPrice = when (val validation = MoneyUtils.parse(edit.draftInput)) {
            is MoneyValidationResult.Invalid -> {
                _uiState.update {
                    it.copy(inlineEdit = edit.copy(priceError = validation.error.toUserMessage()))
                }
                return
            }
            is MoneyValidationResult.Valid -> validation.amount
        }

        // Skip unnecessary update when price did not change and no external version bump occurred
        if (parsedPrice.compareTo(edit.originalPrice) == 0 && product.version == edit.expectedVersion) {
            _uiState.update { it.copy(inlineEdit = null) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(inlineEdit = edit.copy(isSaving = true, priceError = null)) }
            val result = productRepository.updateProduct(
                id = product.id,
                expectedVersion = edit.expectedVersion,
                name = product.name,
                price = parsedPrice,
                unit = product.unit,
                isActive = product.isActive,
                workerId = workerId,
            )
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is ProductUpdateResult.Updated -> {
                            _uiState.update { it.copy(inlineEdit = null, conflict = null) }
                        }
                        is ProductUpdateResult.Conflict -> {
                            _uiState.update {
                                it.copy(
                                    inlineEdit = edit.copy(
                                        isSaving = false,
                                        externalUpdatedProduct = outcome.currentProduct,
                                    ),
                                    conflict = PriceConflictState(
                                        source = ConflictSource.INLINE,
                                        currentProduct = outcome.currentProduct,
                                        draftPriceInput = edit.draftInput,
                                    ),
                                )
                            }
                        }
                        ProductUpdateResult.NotFound -> {
                            _uiState.update {
                                it.copy(
                                    inlineEdit = null,
                                    errorMessage = "El producto ya no está disponible.",
                                )
                            }
                        }
                    }
                },
                onFailure = { error ->
                    val message = when (error) {
                        is ProductValidationException.InvalidPrice -> error.moneyError.toUserMessage()
                        else -> error.message?.takeIf { it.isNotBlank() } ?: "No se pudo guardar el precio."
                    }
                    _uiState.update {
                        it.copy(inlineEdit = edit.copy(isSaving = false, priceError = message))
                    }
                },
            )
        }
    }

    // --- Create & full edit sheet ---

    fun onOpenCreateProduct() {
        _uiState.update {
            it.copy(
                editorSheet = ProductEditorSheetState(),
                inlineEdit = null,
                errorMessage = null,
            )
        }
    }

    fun onOpenEditProduct(product: Product) {
        _uiState.update {
            it.copy(
                editorSheet = ProductEditorSheetState(
                    editingProductId = product.id,
                    expectedVersion = product.version,
                    nameInput = product.name,
                    unit = product.unit,
                    priceInput = product.price.toPlainString(),
                ),
                inlineEdit = null,
                errorMessage = null,
            )
        }
    }

    fun onDismissEditorSheet() {
        _uiState.update { it.copy(editorSheet = null) }
    }

    fun onEditorNameChanged(value: String) {
        _uiState.update { state ->
            val sheet = state.editorSheet ?: return@update state
            state.copy(editorSheet = sheet.copy(nameInput = value, nameError = null))
        }
    }

    fun onEditorUnitChanged(unit: ProductUnit) {
        _uiState.update { state ->
            val sheet = state.editorSheet ?: return@update state
            state.copy(editorSheet = sheet.copy(unit = unit))
        }
    }

    fun onEditorPriceChanged(value: String) {
        _uiState.update { state ->
            val sheet = state.editorSheet ?: return@update state
            state.copy(editorSheet = sheet.copy(priceInput = value, priceError = null))
        }
    }

    fun onSaveEditorSheet(workerId: String) {
        val sheet = _uiState.value.editorSheet ?: return
        if (sheet.isSaving) return

        val trimmedName = sheet.nameInput.trim()
        val nameError = when {
            trimmedName.isEmpty() -> "Ingresa el nombre del producto."
            trimmedName.length > 120 -> "El nombre no puede superar los 120 caracteres."
            else -> null
        }

        val priceResult = MoneyUtils.parse(sheet.priceInput)
        val priceError = (priceResult as? MoneyValidationResult.Invalid)?.error?.toUserMessage()

        if (nameError != null || priceError != null) {
            _uiState.update {
                it.copy(editorSheet = sheet.copy(nameError = nameError, priceError = priceError))
            }
            return
        }

        val validPrice: BigDecimal = (priceResult as MoneyValidationResult.Valid).amount

        viewModelScope.launch {
            _uiState.update { it.copy(editorSheet = sheet.copy(isSaving = true, nameError = null, priceError = null)) }
            if (sheet.editingProductId == null) {
                val createResult = productRepository.createProduct(
                    name = sheet.nameInput,
                    price = validPrice,
                    unit = sheet.unit,
                    workerId = workerId,
                )
                createResult.fold(
                    onSuccess = {
                        _uiState.update { it.copy(editorSheet = null) }
                    },
                    onFailure = { error ->
                        applySheetValidationError(sheet, error)
                    },
                )
            } else {
                val existing = _uiState.value.products.firstOrNull { it.id == sheet.editingProductId }
                val expectedVersion = sheet.expectedVersion ?: existing?.version ?: 1L
                val isActive = existing?.isActive ?: true

                val updateResult = productRepository.updateProduct(
                    id = sheet.editingProductId,
                    expectedVersion = expectedVersion,
                    name = sheet.nameInput,
                    price = validPrice,
                    unit = sheet.unit,
                    isActive = isActive,
                    workerId = workerId,
                )
                updateResult.fold(
                    onSuccess = { outcome ->
                        when (outcome) {
                            is ProductUpdateResult.Updated -> {
                                _uiState.update { it.copy(editorSheet = null, conflict = null) }
                            }
                            is ProductUpdateResult.Conflict -> {
                                _uiState.update {
                                    it.copy(
                                        editorSheet = sheet.copy(isSaving = false),
                                        conflict = PriceConflictState(
                                            source = ConflictSource.EDITOR_SHEET,
                                            currentProduct = outcome.currentProduct,
                                            draftPriceInput = sheet.priceInput,
                                        ),
                                    )
                                }
                            }
                            ProductUpdateResult.NotFound -> {
                                _uiState.update {
                                    it.copy(
                                        editorSheet = null,
                                        errorMessage = "El producto ya no está disponible.",
                                    )
                                }
                            }
                        }
                    },
                    onFailure = { error ->
                        applySheetValidationError(sheet, error)
                    },
                )
            }
        }
    }

    private fun applySheetValidationError(sheet: ProductEditorSheetState, error: Throwable) {
        when (error) {
            is ProductValidationException.EmptyName -> _uiState.update {
                it.copy(editorSheet = sheet.copy(isSaving = false, nameError = error.message))
            }
            is ProductValidationException.TooLong -> _uiState.update {
                it.copy(editorSheet = sheet.copy(isSaving = false, nameError = error.message))
            }
            is ProductValidationException.DuplicateName -> _uiState.update {
                it.copy(editorSheet = sheet.copy(isSaving = false, nameError = error.message))
            }
            is ProductValidationException.InvalidPrice -> _uiState.update {
                it.copy(editorSheet = sheet.copy(isSaving = false, priceError = error.moneyError.toUserMessage()))
            }
            else -> _uiState.update {
                it.copy(
                    editorSheet = sheet.copy(isSaving = false),
                    errorMessage = error.message?.takeIf { msg -> msg.isNotBlank() } ?: "No se pudo guardar el producto.",
                )
            }
        }
    }

    // --- Logical deactivation & reactivation ---

    fun onRequestDeactivate(product: Product) {
        _uiState.update { it.copy(pendingDeactivateProduct = product, errorMessage = null) }
    }

    fun onCancelDeactivate() {
        _uiState.update { it.copy(pendingDeactivateProduct = null) }
    }

    fun onConfirmDeactivate(workerId: String) {
        if (_uiState.value.isMutating) return
        val product = _uiState.value.pendingDeactivateProduct ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = productRepository.updateProduct(
                id = product.id,
                expectedVersion = product.version,
                name = product.name,
                price = product.price,
                unit = product.unit,
                isActive = false,
                workerId = workerId,
            )
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is ProductUpdateResult.Updated -> _uiState.update {
                            it.copy(
                                pendingDeactivateProduct = null,
                                inlineEdit = if (it.inlineEdit?.productId == product.id) null else it.inlineEdit,
                                isMutating = false,
                            )
                        }
                        is ProductUpdateResult.Conflict -> _uiState.update {
                            it.copy(
                                pendingDeactivateProduct = null,
                                isMutating = false,
                                errorMessage = "El producto fue modificado recientemente. Revisa los datos antes de desactivarlo.",
                            )
                        }
                        ProductUpdateResult.NotFound -> _uiState.update {
                            it.copy(pendingDeactivateProduct = null, isMutating = false)
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            pendingDeactivateProduct = null,
                            isMutating = false,
                            errorMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo desactivar el producto.",
                        )
                    }
                },
            )
        }
    }

    fun onReactivateProduct(product: Product, workerId: String) {
        if (_uiState.value.isMutating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, errorMessage = null) }
            val result = productRepository.updateProduct(
                id = product.id,
                expectedVersion = product.version,
                name = product.name,
                price = product.price,
                unit = product.unit,
                isActive = true,
                workerId = workerId,
            )
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is ProductUpdateResult.Updated -> _uiState.update { it.copy(isMutating = false) }
                        is ProductUpdateResult.Conflict -> _uiState.update {
                            it.copy(
                                isMutating = false,
                                errorMessage = "El producto cambió recientemente. Intenta reactivarlo nuevamente.",
                            )
                        }
                        ProductUpdateResult.NotFound -> _uiState.update { it.copy(isMutating = false) }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            errorMessage = error.message?.takeIf { msg -> msg.isNotBlank() }
                                ?: "No se pudo reactivar el producto.",
                        )
                    }
                },
            )
        }
    }

    // --- Conflict resolution ---

    fun onDiscardConflictDraft() {
        _uiState.update { state ->
            when (state.conflict?.source) {
                ConflictSource.INLINE -> state.copy(inlineEdit = null, conflict = null)
                ConflictSource.EDITOR_SHEET -> state.copy(editorSheet = null, conflict = null)
                null -> state.copy(conflict = null)
            }
        }
    }

    fun onContinueEditingAfterConflict() {
        _uiState.update { state ->
            val conflict = state.conflict ?: return@update state
            when (conflict.source) {
                ConflictSource.INLINE -> {
                    val edit = state.inlineEdit
                    state.copy(
                        inlineEdit = edit?.copy(
                            expectedVersion = conflict.currentProduct.version,
                            originalPrice = conflict.currentProduct.price,
                            externalUpdatedProduct = null,
                        ),
                        conflict = null,
                    )
                }
                ConflictSource.EDITOR_SHEET -> {
                    val sheet = state.editorSheet
                    state.copy(
                        editorSheet = sheet?.copy(
                            expectedVersion = conflict.currentProduct.version,
                        ),
                        conflict = null,
                    )
                }
            }
        }
    }

    fun onDismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    class Factory(
        private val productRepository: ProductRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(PricesViewModel::class.java))
            return PricesViewModel(productRepository) as T
        }
    }
}
