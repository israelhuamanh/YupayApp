package com.yupay.app.core.network

import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.model.ProductValidationException
import com.yupay.app.domain.model.WorkerValidationException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseErrorMapperTest {

    @Test
    fun `maps duplicate worker profile error to WorkerValidationException`() {
        val mapped = SupabaseErrorMapper.toWorkerException(
            RuntimeException("ERROR: Worker profile already exists: Ana Torres (23505)"),
        )
        assertTrue(mapped is WorkerValidationException)
    }

    @Test
    fun `maps invalid monetary amount to ProductValidationException`() {
        val mapped = SupabaseErrorMapper.toProductException(
            RuntimeException("Invalid monetary amount: 10.990"),
        )
        assertTrue(mapped is ProductValidationException)
    }

    @Test
    fun `maps inactive product error to OrderValidationException`() {
        val mapped = SupabaseErrorMapper.toOrderException(
            RuntimeException("Product is inactive: 1234"),
        )
        assertTrue(mapped is OrderValidationException)
    }

    @Test
    fun `maps ambiguous timeout on create_order to safe history-check guidance`() {
        val mapped = SupabaseErrorMapper.toOrderException(SocketTimeoutException("Read timed out"))
        assertTrue(mapped.message.orEmpty().contains("historial", ignoreCase = true))
    }

    @Test
    fun `maps UnknownHostException to clean offline Spanish message`() {
        val message = SupabaseErrorMapper.toUserMessage(UnknownHostException("example.supabase.co"))
        assertTrue(message.contains("Sin conexión", ignoreCase = true))
    }
}
