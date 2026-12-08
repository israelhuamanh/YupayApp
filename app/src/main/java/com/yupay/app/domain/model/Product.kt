package com.yupay.app.domain.model

import java.math.BigDecimal
import java.time.Instant

/**
 * Catalog product with reference price in PEN (S/) and optimistic concurrency version.
 */
data class Product(
    val id: String,
    val name: String,
    val unit: ProductUnit,
    val price: BigDecimal,
    val isActive: Boolean = true,
    val version: Long = 1L,
    val createdAt: Instant,
    val updatedAt: Instant,
    val updatedByWorkerId: String,
)
