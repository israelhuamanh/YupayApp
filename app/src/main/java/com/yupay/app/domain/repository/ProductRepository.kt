package com.yupay.app.domain.repository

import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow

/**
 * Contract for shared product catalog and optimistic-concurrency updates.
 */
interface ProductRepository {
    fun observeProducts(): Flow<List<Product>>
    suspend fun createProduct(
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        workerId: String,
    ): Result<Product>

    suspend fun updateProduct(
        id: String,
        expectedVersion: Long,
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        isActive: Boolean,
        workerId: String,
    ): Result<ProductUpdateResult>

    suspend fun refresh(): Result<Unit>
}
