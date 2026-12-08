package com.yupay.app.data.repository

import com.yupay.app.core.network.AnonymousAuthGateway
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.models.CreateOrderRpcParams
import com.yupay.app.data.models.CreateOrderRpcResponseDto
import com.yupay.app.data.models.CreateProductRpcParams
import com.yupay.app.data.models.OrderDto
import com.yupay.app.data.models.OrderItemDto
import com.yupay.app.data.models.ProductDto
import com.yupay.app.data.models.UpdateProductRpcParams
import com.yupay.app.data.models.UpdateProductRpcResponseDto
import com.yupay.app.data.remote.OrderRemoteDataSource
import com.yupay.app.data.remote.ProductRemoteDataSource
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.repository.NewOrderLine
import java.math.BigDecimal
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseRepositoriesTest {

    private fun authenticatedCoordinator(): SupabaseSessionCoordinator =
        SupabaseSessionCoordinator(
            isConfigured = true,
            authGateway = object : AnonymousAuthGateway {
                override suspend fun awaitInitialSessionLoaded() = Unit
                override fun currentSessionUserId(): String = "anon-uid-1"
                override suspend fun signInAnonymously() = Unit
            },
        )

    @Test
    fun `SupabaseProductRepository updates cache on CONFLICT and Realtime upsert`() = runTest {
        val serverV2 = ProductDto(
            id = "p-1",
            name = "Papa Amarilla",
            price = JsonPrimitive("6.00"),
            unit = "kg",
            isActive = true,
            version = 2L,
            createdAt = "2026-12-07T10:00:00Z",
            updatedAt = "2026-12-07T10:10:00Z",
            updatedByWorkerId = "w-2",
        )
        val ds = object : ProductRemoteDataSource {
            override suspend fun fetchProducts(): List<ProductDto> = listOf(serverV2.copy(version = 1L, price = JsonPrimitive("4.50")))
            override suspend fun createProduct(params: CreateProductRpcParams): ProductDto = serverV2
            override suspend fun updateProductWithVersion(params: UpdateProductRpcParams): UpdateProductRpcResponseDto =
                UpdateProductRpcResponseDto(status = "CONFLICT", currentProduct = serverV2)
        }
        val repo = SupabaseProductRepository(authenticatedCoordinator(), ds)

        repo.refresh().getOrThrow()
        assertEquals(BigDecimal("4.50"), repo.observeProducts().first().single().price)

        val updateResult = repo.updateProduct(
            id = "p-1",
            expectedVersion = 1L,
            name = "Papa Amarilla",
            price = BigDecimal("5.00"),
            unit = ProductUnit.KG,
            isActive = true,
            workerId = "w-1",
        ).getOrThrow()

        assertTrue(updateResult is ProductUpdateResult.Conflict)
        // Local cache must immediately reflect serverV2 from CONFLICT payload
        assertEquals(BigDecimal("6.00"), repo.observeProducts().first().single().price)
        assertEquals(2L, repo.observeProducts().first().single().version)

        // Realtime UPDATE merges seamlessly
        repo.onRealtimeProductUpserted(serverV2.copy(version = 3L, price = JsonPrimitive("6.50")))
        assertEquals(BigDecimal("6.50"), repo.observeProducts().first().single().price)
        assertEquals(3L, repo.observeProducts().first().single().version)
    }

    @Test
    fun `SupabaseOrderRepository does not auto-retry on ambiguous timeout and reloads items on Realtime insert`() = runTest {
        val createCalls = AtomicInteger(0)
        val fullOrderDto = OrderDto(
            id = "ord-99",
            workerId = "w-1",
            workerNameSnapshot = "Ana Torres",
            totalAmount = JsonPrimitive("20.00"),
            status = "registered",
            createdAt = "2026-12-07T15:00:00Z",
            orderItems = listOf(
                OrderItemDto(
                    id = "item-1",
                    orderId = "ord-99",
                    productId = "p-1",
                    productNameSnapshot = "Tomate",
                    unitSnapshot = "kg",
                    lineAmount = JsonPrimitive("20.00"),
                    createdAt = "2026-12-07T15:00:00Z",
                ),
            ),
        )
        val ds = object : OrderRemoteDataSource {
            override suspend fun fetchOrdersWithItems(): List<OrderDto> = emptyList()
            override suspend fun fetchOrderById(orderId: String): OrderDto? =
                if (orderId == "ord-99") fullOrderDto else null

            override suspend fun createOrder(params: CreateOrderRpcParams): CreateOrderRpcResponseDto {
                createCalls.incrementAndGet()
                throw SocketTimeoutException("Read timed out")
            }
        }
        val repo = SupabaseOrderRepository(authenticatedCoordinator(), ds)

        val result = repo.createOrder(
            workerId = "w-1",
            lines = listOf(NewOrderLine(productId = "p-1", lineAmount = BigDecimal("20.00"))),
        )

        assertTrue(result.isFailure)
        assertEquals(1, createCalls.get())
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("historial", ignoreCase = true))

        // When Realtime notifies the order INSERT, repository loads complete order with items
        repo.onRealtimeOrderInserted("ord-99")
        val orders = repo.observeOrders().first()
        assertEquals(1, orders.size)
        assertEquals(1, orders.single().items.size)
        assertEquals("Tomate", orders.single().items.single().productNameSnapshot)
    }
}
