package com.yupay.app.domain.model

/**
 * Typed domain validation errors for worker creation.
 */
sealed class WorkerValidationException(message: String) : IllegalArgumentException(message) {
    class EmptyName : WorkerValidationException("Ingresa el nombre del trabajador.")
    class TooShort : WorkerValidationException("El nombre debe tener al menos 2 caracteres.")
    class TooLong : WorkerValidationException("El nombre no puede superar los 60 caracteres.")
    class DuplicateName(val normalizedName: String) :
        WorkerValidationException("Ya existe un trabajador con el nombre \"$normalizedName\".")
}
