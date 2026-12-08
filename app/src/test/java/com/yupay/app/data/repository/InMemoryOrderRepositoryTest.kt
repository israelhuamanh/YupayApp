package com.yupay.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.Worker
import com.yupay.app.domain.repository.NewOrderLine
import com.yupay.app.domain.repository.WorkerRepository
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class InMemoryOrderRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createWorkerRepo(scope: TestScope, fileName: String = "order_repo_w.preferences_pb"): InMemoryWorkerRepository {
        val ds = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        return InMemoryWorkerRepository(WorkerPreferencesDataStore(ds))
    }

    @Test
    fun `history starts empty, creates single and multi-line orders with unique ids, exact totals, and newest-first order`() =
        runTest(UnconfinedTestDispatcher()) {
            val workerRepo = createWorkerRepo(this)
            val productRepo = InMemoryProductRepository()
            var tick = Instant.parse("2026-12-07T10:00:00Z")
            val orderRepo = InMemoryOrderRepository(workerRepo, productRepo, clock = { tick })

            assertTrue(orderRepo.observeOrders().first().isEmpty())

            val worker = workerRepo.observeWorkers().first().first()
            val papa = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, worker.id).getOrThrow()
            val cebolla = productRepo.createProduct("Cebolla", BigDecimal("3.00"), ProductUnit.KG, worker.id).getOrThrow()
            val tomate = productRepo.createProduct("Tomate", BigDecimal("4.00"), ProductUnit.KG, worker.id).getOrThrow()

            val order1 = orderRepo.createOrder(
                workerId = worker.id,
                lines = listOf(NewOrderLine(papa.id, BigDecimal("0.00"))),
            ).getOrThrow()
            assertEquals(BigDecimal("0.00"), order1.totalAmount)
            assertEquals(1, order1.items.size)

            tick = Instant.parse("2026-12-07T10:05:00Z")
            val order2 = orderRepo.createOrder(
                workerId = worker.id,
                lines = listOf(
                    NewOrderLine(papa.id, BigDecimal("8.00")),
                    NewOrderLine(cebolla.id, BigDecimal("5.50")),
                    NewOrderLine(tomate.id, BigDecimal("12.00")),
                ),
            ).getOrThrow()

            assertNotEquals(order1.id, order2.id)
            assertEquals(BigDecimal("25.50"), order2.totalAmount)
            assertEquals(3, order2.items.size)

            val history = orderRepo.observeOrders().first()
            assertEquals(listOf(order2.id, order1.id), history.map { it.id })
        }

    @Test
    fun `rejects empty order, missing or inactive products, missing worker, duplicates, invalid amounts, and total overflow atomically`() =
        runTest(UnconfinedTestDispatcher()) {
            val workerRepo = createWorkerRepo(this)
            val productRepo = InMemoryProductRepository()
            val orderRepo = InMemoryOrderRepository(workerRepo, productRepo)

            val worker = workerRepo.observeWorkers().first().first()
            val active = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, worker.id).getOrThrow()
            val active2 = productRepo.createProduct("Yuca", BigDecimal("3.00"), ProductUnit.KG, worker.id).getOrThrow()
            val inactive = productRepo.createProduct("Apio", BigDecimal("2.00"), ProductUnit.UNIT, worker.id).getOrThrow()
            productRepo.updateProduct(inactive.id, 1L, inactive.name, inactive.price, inactive.unit, false, worker.id).getOrThrow()

            assertTrue(orderRepo.createOrder(worker.id, emptyList()).exceptionOrNull() is OrderValidationException.EmptyOrder)
            assertTrue(orderRepo.createOrder("unknown-worker", listOf(NewOrderLine(active.id, BigDecimal("5.00")))).exceptionOrNull() is OrderValidationException.WorkerNotFound)
            assertTrue(orderRepo.createOrder(worker.id, listOf(NewOrderLine("missing-p", BigDecimal("5.00")))).exceptionOrNull() is OrderValidationException.ProductNotFound)
            assertTrue(orderRepo.createOrder(worker.id, listOf(NewOrderLine(inactive.id, BigDecimal("5.00")))).exceptionOrNull() is OrderValidationException.ProductInactive)
            assertTrue(
                orderRepo.createOrder(
                    worker.id,
                    listOf(NewOrderLine(active.id, BigDecimal("5.00")), NewOrderLine(active.id, BigDecimal("6.00"))),
                ).exceptionOrNull() is OrderValidationException.DuplicateProduct,
            )
            assertTrue(
                orderRepo.createOrder(worker.id, listOf(NewOrderLine(active.id, BigDecimal("-1.00")))).exceptionOrNull()
                    is OrderValidationException.InvalidLineAmount,
            )
            assertTrue(
                orderRepo.createOrder(worker.id, listOf(NewOrderLine(active.id, BigDecimal("10.990")))).exceptionOrNull()
                    is OrderValidationException.InvalidLineAmount,
            )
            assertTrue(
                orderRepo.createOrder(
                    worker.id,
                    listOf(
                        NewOrderLine(active.id, BigDecimal("6000000000.00")),
                        NewOrderLine(active2.id, BigDecimal("6000000000.00")),
                    ),
                ).exceptionOrNull() is OrderValidationException.TotalExceedsMaximum,
            )

            // Atomic: zero partial orders persisted
            assertTrue(orderRepo.observeOrders().first().isEmpty())
        }

    @Test
    fun `preserves immutable product and worker snapshots after subsequent catalog and worker changes`() =
        runTest(UnconfinedTestDispatcher()) {
            val now = Instant.parse("2026-12-07T09:00:00Z")
            val workersFlow = MutableStateFlow(listOf(Worker(id = "w-1", displayName = "Rosa", createdAt = now)))
            val mutableWorkerRepo = object : WorkerRepository {
                override fun observeWorkers(): Flow<List<Worker>> = workersFlow.asStateFlow()
                override fun observeSelectedWorker(): Flow<Worker?> = MutableStateFlow(workersFlow.value.first())
                override suspend fun selectWorker(workerId: String) = Unit
                override suspend fun createWorker(displayName: String): Result<Worker> = Result.failure(UnsupportedOperationException())
                override suspend fun refresh(): Result<Unit> = Result.success(Unit)
            }

            val productRepo = InMemoryProductRepository()
            val papa = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, "w-1").getOrThrow()
            val orderRepo = InMemoryOrderRepository(mutableWorkerRepo, productRepo)

            val createdOrder = orderRepo.createOrder(
                workerId = "w-1",
                lines = listOf(NewOrderLine(papa.id, BigDecimal("8.00"))),
            ).getOrThrow()

            // Mutate product name, price, unit, and deactivate it
            productRepo.updateProduct(
                id = papa.id,
                expectedVersion = 1L,
                name = "Papa amarilla",
                price = BigDecimal("5.50"),
                unit = ProductUnit.UNIT,
                isActive = false,
                workerId = "w-1",
            ).getOrThrow()

            // Simulate future worker rename
            workersFlow.value = listOf(Worker(id = "w-1", displayName = "Rosa María", createdAt = now))

            val historical = orderRepo.getOrderById(createdOrder.id).getOrThrow()!!
            assertEquals("Rosa", historical.workerNameSnapshot)
            assertEquals(BigDecimal("8.00"), historical.totalAmount)
            assertEquals(1, historical.items.size)
            assertEquals("Papa", historical.items.first().productNameSnapshot)
            assertEquals(ProductUnit.KG, historical.items.first().unitSnapshot)
            assertEquals(BigDecimal("8.00"), historical.items.first().lineAmount)
        }

    @Test
    fun `exposes no edit or delete methods and remains consistent under concurrent creates`() =
        runTest(UnconfinedTestDispatcher()) {
            val methodNames = InMemoryOrderRepository::class.java.declaredMethods.map { it.name.lowercase() }
            assertFalse(methodNames.any { it.contains("delete") || it.contains("remove") || it.contains("update") })

            val workerRepo = createWorkerRepo(this)
            val productRepo = InMemoryProductRepository()
            val orderRepo = InMemoryOrderRepository(workerRepo, productRepo)
            val worker = workerRepo.observeWorkers().first().first()
            val papa = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, worker.id).getOrThrow()

            val results = (1..5).map { idx ->
                async {
                    orderRepo.createOrder(worker.id, listOf(NewOrderLine(papa.id, BigDecimal("$idx.00")))).getOrThrow()
                }
            }.awaitAll()

            assertEquals(5, results.map { it.id }.toSet().size)
            assertEquals(5, orderRepo.observeOrders().first().size)
        }
}
