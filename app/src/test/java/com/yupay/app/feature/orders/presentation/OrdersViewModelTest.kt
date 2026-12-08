package com.yupay.app.feature.orders.presentation

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.repository.InMemoryOrderRepository
import com.yupay.app.data.repository.InMemoryProductRepository
import com.yupay.app.data.repository.InMemoryWorkerRepository
import com.yupay.app.domain.model.ProductUnit
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class OrdersViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createEnv(scope: TestScope, fileName: String = "orders_vm.preferences_pb"): Triple<InMemoryWorkerRepository, InMemoryProductRepository, OrdersViewModel> {
        val ds = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        val workerRepo = InMemoryWorkerRepository(WorkerPreferencesDataStore(ds))
        val productRepo = InMemoryProductRepository()
        val orderRepo = InMemoryOrderRepository(workerRepo, productRepo)
        val vm = OrdersViewModel(orderRepo, productRepo, workerRepo)
        return Triple(workerRepo, productRepo, vm)
    }

    @Test
    fun `creates order with manual line amounts, excludes inactive, prevents duplicates, and updates history`() =
        runTest(testDispatcher) {
            val (workerRepo, productRepo, vm) = createEnv(this)
            val worker = workerRepo.observeWorkers().first().first()
            workerRepo.selectWorker(worker.id)

            val papa = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, worker.id).getOrThrow()
            val cebolla = productRepo.createProduct("Cebolla", BigDecimal("3.00"), ProductUnit.KG, worker.id).getOrThrow()
            val inactive = productRepo.createProduct("Apio", BigDecimal("1.50"), ProductUnit.UNIT, worker.id).getOrThrow()
            productRepo.updateProduct(inactive.id, 1L, inactive.name, inactive.price, inactive.unit, false, worker.id).getOrThrow()

            assertFalse(vm.uiState.value.isLoading)
            assertTrue(vm.uiState.value.orders.isEmpty())
            assertEquals(2, vm.uiState.value.activeProducts.size)

            vm.onStartNewOrder()
            vm.onDraftSearchChanged("pap")
            assertEquals(1, vm.uiState.value.filteredAvailableProducts.size)
            vm.onClearDraftSearch()

            // Add products; duplicate add is ignored
            vm.onAddProductToDraft(papa)
            vm.onAddProductToDraft(papa)
            vm.onAddProductToDraft(cebolla)
            assertEquals(2, vm.uiState.value.draft?.lines?.size)

            // Invalid amount blocks submission
            vm.onLineAmountChanged(papa.id, "8.990")
            assertNotNull(vm.uiState.value.draft?.lines?.first { it.productId == papa.id }?.amountError)
            assertFalse(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            // Valid manual amounts (including 0.00) calculate exact total
            vm.onLineAmountChanged(papa.id, "8.00")
            vm.onLineAmountChanged(cebolla.id, "0.00")
            assertEquals(BigDecimal("8.00"), vm.uiState.value.draft?.totalAmount)
            assertTrue(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            vm.onRequestConfirmOrder()
            assertTrue(vm.uiState.value.draft!!.isConfirmationVisible)

            vm.onConfirmCreateOrder()
            assertNull(vm.uiState.value.draft)
            assertEquals(1, vm.uiState.value.orders.size)
            assertEquals(BigDecimal("8.00"), vm.uiState.value.orders.first().totalAmount)

            // Load detail & not-found state
            val createdId = vm.uiState.value.orders.first().id
            vm.onLoadOrderDetail(createdId)
            assertEquals(createdId, vm.uiState.value.selectedOrderDetail?.id)
            assertFalse(vm.uiState.value.detailNotFound)

            vm.onLoadOrderDetail("non-existent-id")
            assertNull(vm.uiState.value.selectedOrderDetail)
            assertTrue(vm.uiState.value.detailNotFound)
        }

    @Test
    fun `protects draft on catalog deactivation, total overflow, missing worker, and worker switch during draft`() =
        runTest(testDispatcher) {
            val (workerRepo, productRepo, vm) = createEnv(this)
            val workers = workerRepo.observeWorkers().first()
            val p1 = productRepo.createProduct("Papa", BigDecimal("2.50"), ProductUnit.KG, workers[0].id).getOrThrow()
            val p2 = productRepo.createProduct("Tomate", BigDecimal("4.00"), ProductUnit.KG, workers[0].id).getOrThrow()

            // No worker selected blocks submit
            vm.onStartNewOrder()
            vm.onAddProductToDraft(p1)
            vm.onLineAmountChanged(p1.id, "10.00")
            assertFalse(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            // Select worker 0 and start fresh draft
            workerRepo.selectWorker(workers[0].id)
            vm.onStartNewOrder()
            vm.onAddProductToDraft(p1)
            vm.onAddProductToDraft(p2)
            vm.onLineAmountChanged(p1.id, "6000000000.00")
            vm.onLineAmountChanged(p2.id, "6000000000.00")
            assertTrue(vm.uiState.value.draft!!.totalExceedsMax)
            assertFalse(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            // Fix amounts; deactivate p2 externally -> draft preserves manual input but blocks submit
            vm.onLineAmountChanged(p1.id, "12.00")
            vm.onLineAmountChanged(p2.id, "5.00")
            productRepo.updateProduct(p2.id, 1L, p2.name, p2.price, p2.unit, false, workers[0].id).getOrThrow()
            val p2Line = vm.uiState.value.draft!!.lines.first { it.productId == p2.id }
            assertEquals("5.00", p2Line.amountInput)
            assertFalse(p2Line.isProductAvailable)
            assertFalse(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            // Removing unavailable product re-enables submit
            vm.onRemoveProductFromDraft(p2.id)
            assertTrue(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            // Switching active worker during draft blocks submit until explicitly acknowledged
            workerRepo.selectWorker(workers[1].id)
            assertTrue(vm.uiState.value.draft!!.workerChangedDuringDraft)
            assertFalse(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))

            vm.onAcknowledgeWorkerChange()
            assertFalse(vm.uiState.value.draft!!.workerChangedDuringDraft)
            assertTrue(vm.uiState.value.draft!!.canSubmit(vm.uiState.value.activeWorker))
        }
}
