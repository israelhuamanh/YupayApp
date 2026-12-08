package com.yupay.app.data.repository

import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.ProductValidationException
import com.yupay.app.domain.repository.ProductRepository
import java.math.BigDecimal
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Provisional in-memory implementation of [ProductRepository] for Phases 3–4.
 *
 * Thread-safe via [Mutex], enforces all catalog business rules, strict [MoneyUtils] validation,
 * normalized case-insensitive uniqueness across active & inactive products, logical deactivation,
 * and optimistic concurrency via [Product.version].
 *
 * No physical deletion is supported. Data is temporary in memory until Supabase replaces it in Phase 5.
 */
class InMemoryProductRepository(
    initialProducts: List<Product> = emptyList(),
    private val clock: () -> Instant = { Instant.now() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : ProductRepository {

    private val mutex = Mutex()
    private val productsFlow = MutableStateFlow(initialProducts)

    override fun observeProducts(): Flow<List<Product>> = productsFlow.asStateFlow()

    override suspend fun createProduct(
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        workerId: String,
    ): Result<Product> = mutex.withLock {
        val normalizedName = normalizeName(name)
        validateName(normalizedName, excludingProductId = null)?.let { return Result.failure(it) }

        val validPrice = when (val money = MoneyUtils.validate(price)) {
            is MoneyValidationResult.Invalid -> return Result.failure(ProductValidationException.InvalidPrice(money.error))
            is MoneyValidationResult.Valid -> money.amount
        }

        val now = clock()
        val created = Product(
            id = idGenerator(),
            name = normalizedName,
            unit = unit,
            price = validPrice,
            isActive = true,
            version = 1L,
            createdAt = now,
            updatedAt = now,
            updatedByWorkerId = workerId,
        )
        productsFlow.value = productsFlow.value + created
        Result.success(created)
    }

    override suspend fun updateProduct(
        id: String,
        expectedVersion: Long,
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        isActive: Boolean,
        workerId: String,
    ): Result<ProductUpdateResult> = mutex.withLock {
        val currentList = productsFlow.value
        val index = currentList.indexOfFirst { it.id == id }
        if (index < 0) {
            return Result.success(ProductUpdateResult.NotFound)
        }

        val current = currentList[index]
        if (current.version != expectedVersion) {
            return Result.success(ProductUpdateResult.Conflict(currentProduct = current))
        }

        val normalizedName = normalizeName(name)
        validateName(normalizedName, excludingProductId = id)?.let { return Result.failure(it) }

        val validPrice = when (val money = MoneyUtils.validate(price)) {
            is MoneyValidationResult.Invalid -> return Result.failure(ProductValidationException.InvalidPrice(money.error))
            is MoneyValidationResult.Valid -> money.amount
        }

        val updated = current.copy(
            name = normalizedName,
            price = validPrice,
            unit = unit,
            isActive = isActive,
            version = current.version + 1L,
            updatedAt = clock(),
            updatedByWorkerId = workerId,
        )

        val mutable = currentList.toMutableList()
        mutable[index] = updated
        productsFlow.value = mutable.toList()
        Result.success(ProductUpdateResult.Updated(updated))
    }

    override suspend fun refresh(): Result<Unit> = Result.success(Unit)

    /**
     * Test helper to simulate a concurrent external modification (e.g., another device
     * updating a product and bumping its version) without adding debug UI to production.
     */
    suspend fun simulateExternalUpdate(
        id: String,
        newPrice: BigDecimal? = null,
        newName: String? = null,
        newUnit: ProductUnit? = null,
        newIsActive: Boolean? = null,
        workerId: String = "external-worker",
    ): Product? = mutex.withLock {
        val currentList = productsFlow.value
        val index = currentList.indexOfFirst { it.id == id }
        if (index < 0) return null

        val current = currentList[index]
        val updated = current.copy(
            name = newName?.let(::normalizeName) ?: current.name,
            price = newPrice ?: current.price,
            unit = newUnit ?: current.unit,
            isActive = newIsActive ?: current.isActive,
            version = current.version + 1L,
            updatedAt = clock(),
            updatedByWorkerId = workerId,
        )
        val mutable = currentList.toMutableList()
        mutable[index] = updated
        productsFlow.value = mutable.toList()
        updated
    }

    private fun validateName(
        normalizedName: String,
        excludingProductId: String?,
    ): ProductValidationException? {
        if (normalizedName.isEmpty()) return ProductValidationException.EmptyName()
        if (normalizedName.length > MAX_NAME_LENGTH) return ProductValidationException.TooLong()

        val key = normalizedName.lowercase(Locale.ROOT)
        val duplicate = productsFlow.value.any { existing ->
            existing.id != excludingProductId &&
                normalizeName(existing.name).lowercase(Locale.ROOT) == key
        }
        if (duplicate) return ProductValidationException.DuplicateName(normalizedName)
        return null
    }

    companion object {
        const val MAX_NAME_LENGTH = 120

        fun normalizeName(raw: String): String =
            raw.trim().replace(Regex("\\s+"), " ")
    }
}
