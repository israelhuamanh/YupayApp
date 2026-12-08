package com.yupay.app.feature.prices.presentation

import com.yupay.app.core.network.AnonymousAuthGateway
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.models.CreateProductRpcParams
import com.yupay.app.data.models.ProductDto
import com.yupay.app.data.models.UpdateProductRpcParams
import com.yupay.app.data.models.UpdateProductRpcResponseDto
import com.yupay.app.data.remote.ProductRemoteDataSource
import com.yupay.app.data.repository.SupabaseProductRepository
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RealtimeSyncViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `PricesViewModel preserves local inline draft when Realtime product UPDATE arrives`() = runTest {
        val initialDto = ProductDto(
            id = "p-1",
            name = "Tomate Italiano",
            price = JsonPrimitive("5.00"),
            unit = "kg",
            isActive = true,
            version = 1L,
            createdAt = "2026-12-07T10:00:00Z",
            updatedAt = "2026-12-07T10:00:00Z",
            updatedByWorkerId = "w-1",
        )
        val ds = object : ProductRemoteDataSource {
            override suspend fun fetchProducts(): List<ProductDto> = listOf(initialDto)
            override suspend fun createProduct(params: CreateProductRpcParams): ProductDto = initialDto
            override suspend fun updateProductWithVersion(params: UpdateProductRpcParams): UpdateProductRpcResponseDto =
                UpdateProductRpcResponseDto(status = "UPDATED", product = initialDto)
        }
        val coordinator = SupabaseSessionCoordinator(
            isConfigured = true,
            authGateway = object : AnonymousAuthGateway {
                override suspend fun awaitInitialSessionLoaded() = Unit
                override fun currentSessionUserId(): String = "anon-1"
                override suspend fun signInAnonymously() = Unit
            },
        )
        val repo = SupabaseProductRepository(coordinator, ds)
        repo.refresh().getOrThrow()

        val viewModel = PricesViewModel(repo)
        advanceUntilIdle()

        val product = viewModel.uiState.value.products.single()
        viewModel.onStartInlineEdit(product)
        viewModel.onInlineDraftChanged("6.25")
        advanceUntilIdle()

        // Remote device updates the same product via Realtime
        repo.onRealtimeProductUpserted(
            initialDto.copy(
                price = JsonPrimitive("5.80"),
                version = 2L,
                updatedAt = "2026-12-07T10:05:00Z",
                updatedByWorkerId = "w-2",
            ),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        val inlineEdit = state.inlineEdit
        assertNotNull(inlineEdit)
        assertEquals("p-1", inlineEdit!!.productId)
        // Local user draft must NEVER be overwritten silently
        assertEquals("6.25", inlineEdit.draftInput)
        // Underlying catalog reflects latest server price and version
        assertEquals(BigDecimal("5.80"), state.products.single().price)
        assertEquals(2L, state.products.single().version)
        assertEquals(BigDecimal("5.80"), inlineEdit.externalUpdatedProduct?.price)
    }
}
