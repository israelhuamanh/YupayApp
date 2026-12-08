package com.yupay.app.domain.repository

import com.yupay.app.domain.model.Order
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

data class NewOrderLine(
    val productId: String,
    val lineAmount: BigDecimal,
)

/**
 * Contract for creating immutable orders and reading historical order records.
 */
interface OrderRepository {
    fun observeOrders(): Flow<List<Order>>
    suspend fun getOrderById(orderId: String): Result<Order?>
    suspend fun createOrder(
        workerId: String,
        lines: List<NewOrderLine>,
    ): Result<Order>

    suspend fun refresh(): Result<Unit>
}
