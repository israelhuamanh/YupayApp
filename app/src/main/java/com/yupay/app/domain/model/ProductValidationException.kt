package com.yupay.app.domain.model

import com.yupay.app.core.utils.MoneyError

/**
 * Typed domain validation errors for product creation and updates.
 */
sealed class ProductValidationException(message: String) : IllegalArgumentException(message) {
    class EmptyName : ProductValidationException("Ingresa el nombre del producto.")
    class TooLong : ProductValidationException("El nombre no puede superar los 120 caracteres.")
    class DuplicateName(val normalizedName: String) :
        ProductValidationException("Ya existe un producto con el nombre \"$normalizedName\".")
    class InvalidPrice(val moneyError: MoneyError) :
        ProductValidationException("El precio ingresado no es válido.")
}
