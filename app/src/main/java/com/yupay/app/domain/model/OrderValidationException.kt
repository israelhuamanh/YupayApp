package com.yupay.app.domain.model

import com.yupay.app.core.utils.MoneyError

/**
 * Typed domain validation errors for atomic order creation.
 */
sealed class OrderValidationException(message: String) : IllegalArgumentException(message) {
    class EmptyOrder : OrderValidationException("Agrega al menos un producto al pedido.")
    class WorkerNotFound : OrderValidationException("No se encontró el trabajador seleccionado.")
    class ProductNotFound(val productId: String) :
        OrderValidationException("Uno de los productos seleccionados ya no existe.")
    class ProductInactive(val productName: String) :
        OrderValidationException("El producto \"$productName\" está inactivo y no puede agregarse al pedido.")
    class DuplicateProduct(val productId: String) :
        OrderValidationException("No se puede incluir el mismo producto más de una vez en el pedido.")
    class InvalidLineAmount(val productId: String, val moneyError: MoneyError) :
        OrderValidationException("Uno de los importes ingresados no es válido.")
    class TotalExceedsMaximum :
        OrderValidationException("El total del pedido supera el máximo permitido (S/ 9,999,999,999.99).")
}
