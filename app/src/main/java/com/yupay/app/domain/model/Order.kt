package com.yupay.app.domain.model

import java.math.BigDecimal
import java.time.Instant

enum class OrderStatus(val code: String) {
    REGISTERED("registered"),
}

/**
 * Immutable historical order header with worker snapshot and server-calculated [totalAmount].
 */
data class Order(
    val id: String,
    val workerId: String,
    val workerNameSnapshot: String,
    val totalAmount: BigDecimal,
    val status: OrderStatus = OrderStatus.REGISTERED,
    val createdAt: Instant,
    val items: List<OrderItem> = emptyList(),
)
