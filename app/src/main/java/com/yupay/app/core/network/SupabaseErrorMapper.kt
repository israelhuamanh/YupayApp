package com.yupay.app.core.network

import com.yupay.app.core.utils.MoneyError
import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.model.ProductValidationException
import com.yupay.app.domain.model.WorkerValidationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Translates PostgreSQL/Supabase/network failures into typed domain exceptions and
 * user-facing Spanish messages without leaking SQL internals or stack traces.
 */
object SupabaseErrorMapper {

    fun toWorkerException(error: Throwable, attemptedName: String = ""): Throwable {
        if (error is WorkerValidationException) return error
        val msg = error.message.orEmpty()
        return when {
            msg.contains("Worker profile already exists", ignoreCase = true) ||
                msg.contains("23505") ||
                msg.contains("profiles_display_name_norm_uq", ignoreCase = true) ->
                WorkerValidationException.DuplicateName(attemptedName.ifBlank { "indicado" })

            msg.contains("Display name is required", ignoreCase = true) ->
                WorkerValidationException.EmptyName()

            msg.contains("Display name must be between 2 and 60", ignoreCase = true) ->
                if (attemptedName.length > 60) {
                    WorkerValidationException.TooLong()
                } else {
                    WorkerValidationException.TooShort()
                }

            else -> IllegalStateException(toUserMessage(error, "No se pudo guardar el trabajador."), error)
        }
    }

    fun toProductException(error: Throwable, attemptedName: String = ""): Throwable {
        if (error is ProductValidationException) return error
        val msg = error.message.orEmpty()
        return when {
            msg.contains("Product name is required", ignoreCase = true) ->
                ProductValidationException.EmptyName()

            msg.contains("Product name must be between", ignoreCase = true) ->
                if (attemptedName.length > 120) {
                    ProductValidationException.TooLong()
                } else {
                    ProductValidationException.EmptyName()
                }

            msg.contains("Invalid monetary amount", ignoreCase = true) ->
                ProductValidationException.InvalidPrice(MoneyError.InvalidFormat)

            msg.contains("Invalid product unit", ignoreCase = true) ->
                IllegalArgumentException("Selecciona una unidad válida (kg o und).", error)

            msg.contains("Worker profile not found", ignoreCase = true) ->
                IllegalStateException("El trabajador seleccionado no está disponible.", error)

            else -> IllegalStateException(toUserMessage(error, "No se pudo guardar el producto."), error)
        }
    }

    fun toOrderException(error: Throwable): Throwable {
        if (error is OrderValidationException) return error
        val msg = error.message.orEmpty()
        return when {
            msg.contains("Product is inactive", ignoreCase = true) ->
                OrderValidationException.ProductInactive("seleccionado")

            msg.contains("Duplicate product_id", ignoreCase = true) ->
                OrderValidationException.DuplicateProduct("")

            msg.contains("Order total exceeds maximum allowed", ignoreCase = true) ->
                OrderValidationException.TotalExceedsMaximum()

            msg.contains("Invalid monetary amount", ignoreCase = true) ->
                OrderValidationException.InvalidLineAmount("", MoneyError.InvalidFormat)

            msg.contains("One or more products not found", ignoreCase = true) ->
                OrderValidationException.ProductNotFound("")

            msg.contains("Worker profile not found", ignoreCase = true) ->
                OrderValidationException.WorkerNotFound()

            msg.contains("Order items must be a non-empty", ignoreCase = true) ->
                OrderValidationException.EmptyOrder()

            isAmbiguousNetworkError(error) ->
                IllegalStateException(
                    "Conexión interrumpida al enviar el pedido. Actualiza el historial para comprobar si se registró antes de reintentar.",
                    error,
                )

            else -> IllegalStateException(toUserMessage(error, "No se pudo registrar el pedido."), error)
        }
    }

    fun isAmbiguousNetworkError(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is SocketTimeoutException || current is IOException) {
                return true
            }
            val msg = current.message.orEmpty()
            if (msg.contains("timeout", ignoreCase = true) ||
                msg.contains("timed out", ignoreCase = true) ||
                msg.contains("connection reset", ignoreCase = true) ||
                msg.contains("unexpected end of stream", ignoreCase = true)
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    fun toUserMessage(
        error: Throwable,
        fallback: String = "Ocurrió un problema de conexión con el servidor.",
    ): String {
        if (error is SupabaseNotConfiguredException) {
            return error.message ?: fallback
        }
        if (error is WorkerValidationException ||
            error is ProductValidationException ||
            error is OrderValidationException
        ) {
            return error.message ?: fallback
        }

        val msg = error.message.orEmpty()
        return when {
            error is UnknownHostException ||
                error.cause is UnknownHostException ||
                msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("No address associated", ignoreCase = true) ->
                "Sin conexión a internet. Verifica tu red e inténtalo nuevamente."

            isAmbiguousNetworkError(error) ->
                "La conexión con el servidor se interrumpió. Intenta nuevamente."

            msg.contains("Authentication required", ignoreCase = true) ||
                msg.contains("42501") ||
                msg.contains("JWT", ignoreCase = true) ->
                "No se pudo validar la sesión con el servidor. Reintenta en unos segundos."

            else -> fallback
        }
    }
}
