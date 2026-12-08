package com.yupay.app.domain.model

import java.math.BigDecimal
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainModelsTest {

    @Test
    fun `product defaults to active and version 1`() {
        val now = Instant.parse("2026-12-07T12:00:00Z")
        val product = Product(
            id = "p-1",
            name = "Papa amarilla",
            unit = ProductUnit.KG,
            price = BigDecimal("4.50"),
            createdAt = now,
            updatedAt = now,
            updatedByWorkerId = "w-1",
        )

        assertTrue(product.isActive)
        assertEquals(1L, product.version)
        assertEquals("kg", product.unit.code)
    }

    @Test
    fun `product unit maps database codes accurately`() {
        assertEquals(ProductUnit.KG, ProductUnit.fromCode("kg"))
        assertEquals(ProductUnit.UNIT, ProductUnit.fromCode("und"))
    }

    @Test
    fun `order and order items preserve historical snapshots independently`() {
        val now = Instant.parse("2026-12-07T12:30:00Z")
        val item = OrderItem(
            id = "oi-1",
            orderId = "o-1",
            productId = "p-1",
            productNameSnapshot = "Tomate italiano",
            unitSnapshot = ProductUnit.KG,
            lineAmount = BigDecimal("18.50"),
            createdAt = now,
        )
        val order = Order(
            id = "o-1",
            workerId = "w-1",
            workerNameSnapshot = "Rosa",
            totalAmount = BigDecimal("18.50"),
            createdAt = now,
            items = listOf(item),
        )

        assertEquals(OrderStatus.REGISTERED, order.status)
        assertEquals("Rosa", order.workerNameSnapshot)
        assertEquals("Tomate italiano", order.items.first().productNameSnapshot)
        assertEquals(BigDecimal("18.50"), order.items.first().lineAmount)
    }

    @Test
    fun `worker equality compares all fields`() {
        val now = Instant.parse("2026-12-07T10:00:00Z")
        val a = Worker(id = "w-1", displayName = "Carlos", createdAt = now)
        val b = Worker(id = "w-1", displayName = "Carlos", createdAt = now)
        assertEquals(a, b)
    }
}
