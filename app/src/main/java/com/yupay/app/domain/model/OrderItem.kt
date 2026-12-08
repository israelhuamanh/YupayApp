package com.yupay.app.domain.model

import java.math.BigDecimal
import java.time.Instant

/**
 * Immutable historical line item inside an [Order].
 * Captures product name and unit snapshots plus the manually entered [lineAmount].
 */
data class OrderItem(
    val id: String,
    val orderId: String,
    val productId: String,
    val productNameSnapshot: String,
    val unitSnapshot: ProductUnit,
    val lineAmount: BigDecimal,
    val createdAt: Instant,
)
