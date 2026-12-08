package com.yupay.app.data.models

import com.yupay.app.data.models.SupabaseMappers.toCreateOrderJsonArray
import com.yupay.app.data.models.SupabaseMappers.toDomain
import com.yupay.app.data.models.SupabaseMappers.toDomainResult
import com.yupay.app.domain.model.OrderStatus
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.repository.NewOrderLine
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseMappersTest {

    @Test
    fun `ProductDto maps exact BigDecimal without Double precision loss`() {
        val dto = ProductDto(
            id = "prod-1",
            name = "Papa Amarilla",
            price = JsonPrimitive("9999999999.99"),
            unit = "kg",
            isActive = true,
            version = 4L,
            createdAt = "2026-12-07T10:15:30+00:00",
            updatedAt = "2026-12-07 11:20:45+00",
            updatedByWorkerId = "worker-1",
        )

        val product = dto.toDomain()

        assertEquals(BigDecimal("9999999999.99"), product.price)
        assertEquals(ProductUnit.KG, product.unit)
        assertEquals(4L, product.version)
        assertEquals(Instant.parse("2026-12-07T10:15:30Z"), product.createdAt)
        assertEquals(Instant.parse("2026-12-07T11:20:45Z"), product.updatedAt)
    }

    @Test
    fun `parseDecimal rejects scale greater than 2 even with trailing zeros`() {
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseMappers.parseDecimal(JsonPrimitive("10.990"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SupabaseMappers.parseDecimal(JsonPrimitive("10.999"))
        }
    }

    @Test
    fun `UpdateProductRpcResponseDto maps UPDATED, CONFLICT, and NOT_FOUND`() {
        val dto = ProductDto(
            id = "p-1",
            name = "Tomate",
            price = JsonPrimitive("5.50"),
            unit = "kg",
            isActive = true,
            version = 2L,
            createdAt = "2026-12-07T10:00:00Z",
            updatedAt = "2026-12-07T10:05:00Z",
            updatedByWorkerId = "w-1",
        )

        val updated = UpdateProductRpcResponseDto(status = "UPDATED", product = dto).toDomainResult()
        assertTrue(updated is ProductUpdateResult.Updated)
        assertEquals(BigDecimal("5.50"), (updated as ProductUpdateResult.Updated).product.price)

        val conflict = UpdateProductRpcResponseDto(status = "CONFLICT", currentProduct = dto).toDomainResult()
        assertTrue(conflict is ProductUpdateResult.Conflict)
        assertEquals(2L, (conflict as ProductUpdateResult.Conflict).currentProduct.version)

        val notFound = UpdateProductRpcResponseDto(status = "NOT_FOUND").toDomainResult()
        assertEquals(ProductUpdateResult.NotFound, notFound)
    }

    @Test
    fun `CreateOrderRpcResponseDto maps order and snapshots accurately`() {
        val response = CreateOrderRpcResponseDto(
            order = OrderDto(
                id = "order-1",
                workerId = "worker-1",
                workerNameSnapshot = "Ana Torres",
                totalAmount = JsonPrimitive("19.75"),
                status = "registered",
                createdAt = "2026-12-07T14:00:00Z",
            ),
            items = listOf(
                OrderItemDto(
                    id = "item-1",
                    orderId = "order-1",
                    productId = "prod-1",
                    productNameSnapshot = "Zanahoria",
                    unitSnapshot = "kg",
                    lineAmount = JsonPrimitive("12.50"),
                    createdAt = "2026-12-07T14:00:00Z",
                ),
                OrderItemDto(
                    id = "item-2",
                    orderId = "order-1",
                    productId = "prod-2",
                    productNameSnapshot = "Lechuga",
                    unitSnapshot = "und",
                    lineAmount = JsonPrimitive("7.25"),
                    createdAt = "2026-12-07T14:00:00Z",
                ),
            ),
        )

        val order = response.toDomain()

        assertEquals(OrderStatus.REGISTERED, order.status)
        assertEquals(BigDecimal("19.75"), order.totalAmount)
        assertEquals(2, order.items.size)
        assertEquals("Zanahoria", order.items[0].productNameSnapshot)
        assertEquals(ProductUnit.UNIT, order.items[1].unitSnapshot)
    }

    @Test
    fun `toCreateOrderJsonArray serializes exact 2-decimal string amounts`() {
        val jsonArray = listOf(
            NewOrderLine(productId = "p-1", lineAmount = BigDecimal("12.5")),
            NewOrderLine(productId = "p-2", lineAmount = BigDecimal("0")),
        ).toCreateOrderJsonArray()

        assertEquals(2, jsonArray.size)
        assertEquals("p-1", jsonArray[0].jsonObject["product_id"]?.jsonPrimitive?.content)
        assertEquals("12.50", jsonArray[0].jsonObject["line_amount"]?.jsonPrimitive?.content)
        assertEquals("0.00", jsonArray[1].jsonObject["line_amount"]?.jsonPrimitive?.content)
    }
}
