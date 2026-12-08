package com.yupay.app

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.yupay.app.core.network.AnonymousAuthGateway
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.models.CreateOrderRpcParams
import com.yupay.app.data.models.CreateOrderRpcResponseDto
import com.yupay.app.data.models.OrderDto
import com.yupay.app.data.models.WorkerProfileDto
import com.yupay.app.data.remote.OrderRemoteDataSource
import com.yupay.app.data.remote.WorkerRemoteDataSource
import com.yupay.app.data.repository.InMemoryProductRepository
import com.yupay.app.data.repository.SupabaseOrderRepository
import com.yupay.app.data.repository.SupabaseWorkerRepository
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.feature.orders.presentation.OrdersViewModel
import java.io.File
import java.math.BigDecimal
import java.net.SocketTimeoutException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regression tests for Phase 6 audit findings H-01 and H-02.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuditRegressionTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun authenticatedCoordinator(): SupabaseSessionCoordinator =
        SupabaseSessionCoordinator(
            isConfigured = true,
            authGateway = object : AnonymousAuthGateway {
                override suspend fun awaitInitialSessionLoaded() = Unit
                override fun currentSessionUserId(): String = "anon-audit-1"
                override suspend fun signInAnonymously() = Unit
            },
        )

    @Test
    fun `H-02 cold launch preserves locally saved worker until remote sync validates availability`() = runTest {
        val tempDir = Files.createTempDirectory("yupay_audit_h02").toFile()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "worker_prefs.preferences_pb") },
        )
        val prefs = WorkerPreferencesDataStore(dataStore)
        prefs.saveSelectedWorker(workerId = "w-saved", workerName = "Ana Torres")

        var remoteList = listOf(
            WorkerProfileDto(
                id = "w-saved",
                displayName = "Ana Torres Actualizada",
                createdAt = "2026-12-07T10:00:00Z",
            ),
        )
        val workerDs = object : WorkerRemoteDataSource {
            override suspend fun fetchProfiles(): List<WorkerProfileDto> = remoteList
            override suspend fun createWorkerProfile(displayName: String): WorkerProfileDto =
                WorkerProfileDto("w-new", displayName, "2026-12-07T10:00:00Z")
        }

        val repo = SupabaseWorkerRepository(prefs, authenticatedCoordinator(), workerDs)

        // Before initial refresh() finishes, saved worker is emitted immediately (no redirect to selection)
        val provisional = repo.observeSelectedWorker().first()
        assertNotNull(provisional)
        assertEquals("w-saved", provisional!!.id)
        assertEquals("Ana Torres", provisional.displayName)

        // After refresh(), remote name replaces provisional name
        repo.refresh().getOrThrow()
        val synced = repo.observeSelectedWorker().first()
        assertNotNull(synced)
        assertEquals("Ana Torres Actualizada", synced!!.displayName)

        // If profile disappears on server, refresh() clears local preference and emits null
        remoteList = emptyList()
        repo.refresh().getOrThrow()
        assertNull(repo.observeSelectedWorker().first())
        assertNull(prefs.observeSelectedWorker().first())
    }

    @Test
    fun `H-01 OrdersViewModel surfaces safe history-check guidance on ambiguous createOrder timeout`() = runTest {
        val tempDir = Files.createTempDirectory("yupay_audit_h01").toFile()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "worker_prefs.preferences_pb") },
        )
        val prefs = WorkerPreferencesDataStore(dataStore)
        prefs.saveSelectedWorker(workerId = "w-1", workerName = "Carlos")

        val workerRepo = SupabaseWorkerRepository(
            preferencesDataStore = prefs,
            sessionCoordinator = authenticatedCoordinator(),
            remoteDataSource = object : WorkerRemoteDataSource {
                override suspend fun fetchProfiles(): List<WorkerProfileDto> = emptyList()
                override suspend fun createWorkerProfile(displayName: String): WorkerProfileDto =
                    WorkerProfileDto("w-1", displayName, "2026-12-07T10:00:00Z")
            },
        )
        val productRepo = InMemoryProductRepository()
        val product = productRepo.createProduct("Papa", BigDecimal("4.50"), ProductUnit.KG, "w-1").getOrThrow()
        val orderRepo = SupabaseOrderRepository(
            sessionCoordinator = authenticatedCoordinator(),
            remoteDataSource = object : OrderRemoteDataSource {
                override suspend fun fetchOrdersWithItems(): List<OrderDto> = emptyList()
                override suspend fun fetchOrderById(orderId: String): OrderDto? = null
                override suspend fun createOrder(params: CreateOrderRpcParams): CreateOrderRpcResponseDto {
                    throw SocketTimeoutException("Read timed out")
                }
            },
        )

        val vm = OrdersViewModel(orderRepo, productRepo, workerRepo)
        advanceUntilIdle()

        vm.onStartNewOrder()
        vm.onAddProductToDraft(product)
        vm.onLineAmountChanged(product.id, "15.00")
        vm.onConfirmCreateOrder()
        advanceUntilIdle()

        val submitError = vm.uiState.value.draft?.submitError.orEmpty()
        assertTrue(
            "Expected ambiguous timeout guidance mentioning historial, got: $submitError",
            submitError.contains("historial", ignoreCase = true),
        )
    }
}
