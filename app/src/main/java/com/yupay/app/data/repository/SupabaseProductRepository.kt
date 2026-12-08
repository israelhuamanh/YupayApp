package com.yupay.app.data.repository

import com.yupay.app.core.network.SupabaseErrorMapper
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.data.models.CreateProductRpcParams
import com.yupay.app.data.models.ProductDto
import com.yupay.app.data.models.SupabaseMappers.toDomain
import com.yupay.app.data.models.SupabaseMappers.toDomainResult
import com.yupay.app.data.models.UpdateProductRpcParams
import com.yupay.app.data.remote.ProductRemoteDataSource
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.ProductValidationException
import com.yupay.app.domain.repository.ProductRepository
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Supabase-backed [ProductRepository].
 *
 * Reads products from `public.products`, creates via `create_product` RPC, and updates
 * with optimistic concurrency via `update_product_with_version` RPC.
 */
class SupabaseProductRepository(
    private val sessionCoordinator: SupabaseSessionCoordinator,
    private val remoteDataSource: ProductRemoteDataSource?,
) : ProductRepository {

    private val _products = MutableStateFlow<List<Product>>(emptyList())

    override fun observeProducts(): Flow<List<Product>> = _products.asStateFlow()

    override suspend fun createProduct(
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        workerId: String,
    ): Result<Product> {
        val normalizedName = normalizeName(name)
        val canonicalPrice = validateInputs(normalizedName, price, workerId)
            .getOrElse { return Result.failure(it) }

        return runCatching {
            sessionCoordinator.ensureAuthenticated().getOrThrow()
            val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
            val created = ds.createProduct(
                CreateProductRpcParams(
                    name = normalizedName,
                    price = canonicalPrice.toPlainString(),
                    unit = unit.code,
                    workerId = workerId,
                ),
            ).toDomain()
            upsertProduct(created)
            created
        }.recoverCatching { error ->
            throw SupabaseErrorMapper.toProductException(error, normalizedName)
        }
    }

    override suspend fun updateProduct(
        id: String,
        expectedVersion: Long,
        name: String,
        price: BigDecimal,
        unit: ProductUnit,
        isActive: Boolean,
        workerId: String,
    ): Result<ProductUpdateResult> {
        val normalizedName = normalizeName(name)
        val canonicalPrice = validateInputs(normalizedName, price, workerId)
            .getOrElse { return Result.failure(it) }
        if (expectedVersion < 1L) {
            return Result.failure(IllegalArgumentException("Versión de producto inválida."))
        }

        return runCatching {
            sessionCoordinator.ensureAuthenticated().getOrThrow()
            val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
            val result = ds.updateProductWithVersion(
                UpdateProductRpcParams(
                    id = id,
                    expectedVersion = expectedVersion,
                    name = normalizedName,
                    price = canonicalPrice.toPlainString(),
                    unit = unit.code,
                    isActive = isActive,
                    workerId = workerId,
                ),
            ).toDomainResult()

            when (result) {
                is ProductUpdateResult.Updated -> upsertProduct(result.product)
                is ProductUpdateResult.Conflict -> upsertProduct(result.currentProduct)
                ProductUpdateResult.NotFound -> removeProduct(id)
            }
            result
        }.recoverCatching { error ->
            throw SupabaseErrorMapper.toProductException(error, normalizedName)
        }
    }

    override suspend fun refresh(): Result<Unit> = runCatching {
        sessionCoordinator.ensureAuthenticated().getOrThrow()
        val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
        val remoteProducts = ds.fetchProducts()
            .map { it.toDomain() }
            .sortedBy { it.name.lowercase() }
        _products.value = remoteProducts
    }.recoverCatching { error ->
        throw IllegalStateException(
            SupabaseErrorMapper.toUserMessage(error, "No se pudo actualizar el catálogo de productos."),
            error,
        )
    }

    fun onRealtimeProductUpserted(dto: ProductDto) {
        runCatching { dto.toDomain() }.onSuccess { product ->
            upsertProduct(product)
        }
    }

    private fun upsertProduct(product: Product) {
        _products.update { current ->
            (current.filterNot { it.id == product.id } + product)
                .sortedBy { it.name.lowercase() }
        }
    }

    private fun removeProduct(id: String) {
        _products.update { current -> current.filterNot { it.id == id } }
    }

    private fun validateInputs(
        normalizedName: String,
        price: BigDecimal,
        workerId: String,
    ): Result<BigDecimal> {
        if (normalizedName.isEmpty()) {
            return Result.failure(ProductValidationException.EmptyName())
        }
        if (normalizedName.length > 120) {
            return Result.failure(ProductValidationException.TooLong())
        }
        if (workerId.isBlank()) {
            return Result.failure(IllegalArgumentException("Selecciona un trabajador antes de guardar."))
        }
        return when (val moneyResult = MoneyUtils.validate(price)) {
            is MoneyValidationResult.Valid -> Result.success(moneyResult.amount)
            is MoneyValidationResult.Invalid -> Result.failure(
                ProductValidationException.InvalidPrice(moneyResult.error),
            )
        }
    }

    private fun normalizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")
}
