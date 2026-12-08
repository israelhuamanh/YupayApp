package com.yupay.app.data.repository

import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.ProductValidationException
import java.math.BigDecimal
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryProductRepositoryTest {

    @Test
    fun `catalog starts empty and creates products with unique ids and normalized names`() = runTest {
        val repo = InMemoryProductRepository()
        assertTrue(repo.observeProducts().first().isEmpty())

        val p1 = repo.createProduct("  Papa   amarilla ", BigDecimal("4.50"), ProductUnit.KG, "w-1").getOrThrow()
        val p2 = repo.createProduct("Lechuga", BigDecimal("2.00"), ProductUnit.UNIT, "w-1").getOrThrow()

        assertNotEquals(p1.id, p2.id)
        assertEquals("Papa amarilla", p1.name)
        assertEquals(1L, p1.version)
        assertTrue(p1.isActive)
        assertEquals(2, repo.observeProducts().first().size)
    }

    @Test
    fun `rejects empty, too long, and case-or-space duplicate names`() = runTest {
        val repo = InMemoryProductRepository()
        repo.createProduct("Tomate italiano", BigDecimal("3.80"), ProductUnit.KG, "w-1").getOrThrow()

        assertTrue(repo.createProduct("   ", BigDecimal("1.00"), ProductUnit.KG, "w-1").exceptionOrNull() is ProductValidationException.EmptyName)
        assertTrue(repo.createProduct("A".repeat(121), BigDecimal("1.00"), ProductUnit.KG, "w-1").exceptionOrNull() is ProductValidationException.TooLong)
        assertTrue(repo.createProduct("TOMATE ITALIANO", BigDecimal("4.00"), ProductUnit.KG, "w-1").exceptionOrNull() is ProductValidationException.DuplicateName)
        assertTrue(repo.createProduct("  tomate   italiano  ", BigDecimal("4.00"), ProductUnit.KG, "w-1").exceptionOrNull() is ProductValidationException.DuplicateName)
    }

    @Test
    fun `validates units and full monetary matrix via MoneyUtils`() = runTest {
        assertEquals(ProductUnit.KG, ProductUnit.fromCode("kg"))
        assertEquals(ProductUnit.UNIT, ProductUnit.fromCode("und"))
        var unsupportedUnitThrown = false
        try {
            ProductUnit.fromCode("caja")
        } catch (_: IllegalArgumentException) {
            unsupportedUnitThrown = true
        }
        assertTrue(unsupportedUnitThrown)

        val validMoney = listOf("0", "0.00", "10", "10.5", "10.99", "9999999999.99")
        val invalidMoney = listOf("10.999", "10.990", "10.9900", "10.900", "10.000", "-0.01", "NaN", "Infinity", "-Infinity", "10000000000")

        validMoney.forEach { input ->
            assertTrue("Expected valid: $input", MoneyUtils.parse(input) is MoneyValidationResult.Valid)
        }
        invalidMoney.forEach { input ->
            assertTrue("Expected invalid: $input", MoneyUtils.parse(input) is MoneyValidationResult.Invalid)
        }

        val repo = InMemoryProductRepository()
        assertTrue(
            repo.createProduct("Cebolla", BigDecimal("10.990"), ProductUnit.KG, "w-1").exceptionOrNull()
                is ProductValidationException.InvalidPrice,
        )
        assertTrue(
            repo.createProduct("Cebolla", BigDecimal("-0.01"), ProductUnit.KG, "w-1").exceptionOrNull()
                is ProductValidationException.InvalidPrice,
        )
    }

    @Test
    fun `updates product, increments version, and returns Conflict on stale version`() = runTest {
        val repo = InMemoryProductRepository()
        val created = repo.createProduct("Zanahoria", BigDecimal("2.50"), ProductUnit.KG, "w-1").getOrThrow()

        val updatedOutcome = repo.updateProduct(
            id = created.id,
            expectedVersion = 1L,
            name = "Zanahoria",
            price = BigDecimal("3.00"),
            unit = ProductUnit.KG,
            isActive = true,
            workerId = "w-2",
        ).getOrThrow()

        assertTrue(updatedOutcome is ProductUpdateResult.Updated)
        val updated = (updatedOutcome as ProductUpdateResult.Updated).product
        assertEquals(2L, updated.version)
        assertEquals(BigDecimal("3.00"), updated.price)

        val conflictOutcome = repo.updateProduct(
            id = created.id,
            expectedVersion = 1L,
            name = "Zanahoria",
            price = BigDecimal("3.50"),
            unit = ProductUnit.KG,
            isActive = true,
            workerId = "w-3",
        ).getOrThrow()

        assertTrue(conflictOutcome is ProductUpdateResult.Conflict)
        assertEquals(updated, (conflictOutcome as ProductUpdateResult.Conflict).currentProduct)
    }

    @Test
    fun `deactivates logically, preserves product, and reactivates keeping same id`() = runTest {
        val repo = InMemoryProductRepository()
        val created = repo.createProduct("Espinaca", BigDecimal("1.80"), ProductUnit.UNIT, "w-1").getOrThrow()

        val deactivated = (
            repo.updateProduct(
                id = created.id,
                expectedVersion = created.version,
                name = created.name,
                price = created.price,
                unit = created.unit,
                isActive = false,
                workerId = "w-1",
            ).getOrThrow() as ProductUpdateResult.Updated
            ).product

        assertFalse(deactivated.isActive)
        assertEquals(1, repo.observeProducts().first().size)

        val reactivated = (
            repo.updateProduct(
                id = deactivated.id,
                expectedVersion = deactivated.version,
                name = deactivated.name,
                price = deactivated.price,
                unit = deactivated.unit,
                isActive = true,
                workerId = "w-2",
            ).getOrThrow() as ProductUpdateResult.Updated
            ).product

        assertTrue(reactivated.isActive)
        assertEquals(created.id, reactivated.id)
        assertEquals(3L, reactivated.version)
    }

    @Test
    fun `exposes no physical delete method and handles concurrent updates consistently`() = runTest {
        val methodNames = InMemoryProductRepository::class.java.declaredMethods.map { it.name.lowercase() }
        assertFalse(methodNames.any { it.contains("delete") || it.contains("remove") })

        val repo = InMemoryProductRepository()
        val created = repo.createProduct("Apio", BigDecimal("2.00"), ProductUnit.UNIT, "w-1").getOrThrow()

        val outcomes = listOf(
            async {
                repo.updateProduct(created.id, 1L, created.name, BigDecimal("2.50"), created.unit, true, "w-1").getOrThrow()
            },
            async {
                repo.updateProduct(created.id, 1L, created.name, BigDecimal("3.00"), created.unit, true, "w-2").getOrThrow()
            },
        ).awaitAll()

        assertEquals(1, outcomes.count { it is ProductUpdateResult.Updated })
        assertEquals(1, outcomes.count { it is ProductUpdateResult.Conflict })
    }
}
