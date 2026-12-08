package com.yupay.app.feature.prices.presentation

import com.yupay.app.data.repository.InMemoryProductRepository
import com.yupay.app.domain.model.ProductUnit
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PricesViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads catalog, creates product, prevents duplicates, and filters by search`() = runTest(testDispatcher) {
        val repo = InMemoryProductRepository()
        val vm = PricesViewModel(repo)

        assertFalse(vm.uiState.value.isLoading)
        assertTrue(vm.uiState.value.visibleProducts.isEmpty())

        vm.onOpenCreateProduct()
        vm.onEditorNameChanged("Papa blanca")
        vm.onEditorUnitChanged(ProductUnit.KG)
        vm.onEditorPriceChanged("3.50")
        vm.onSaveEditorSheet(workerId = "w-1")

        assertNull(vm.uiState.value.editorSheet)
        assertEquals(1, vm.uiState.value.activeProducts.size)

        // Duplicate error keeps sheet open
        vm.onOpenCreateProduct()
        vm.onEditorNameChanged("  papa blanca ")
        vm.onEditorPriceChanged("4.00")
        vm.onSaveEditorSheet(workerId = "w-1")
        assertNotNull(vm.uiState.value.editorSheet?.nameError)
        vm.onDismissEditorSheet()

        // Search
        vm.onSearchQueryChanged("BLANCA")
        assertEquals(1, vm.uiState.value.visibleProducts.size)
        vm.onSearchQueryChanged("pepino")
        assertTrue(vm.uiState.value.visibleProducts.isEmpty())
        vm.onClearSearch()
        assertEquals(1, vm.uiState.value.visibleProducts.size)
    }

    @Test
    fun `inline price edit validates, cancels without mutating, and saves valid price`() = runTest(testDispatcher) {
        val repo = InMemoryProductRepository()
        val product = repo.createProduct("Tomate", BigDecimal("4.00"), ProductUnit.KG, "w-1").getOrThrow()
        val vm = PricesViewModel(repo)

        vm.onStartInlineEdit(product)
        vm.onInlineDraftChanged("4.990")
        vm.onSaveInlineEdit(workerId = "w-1")
        assertNotNull(vm.uiState.value.inlineEdit?.priceError)
        assertEquals(BigDecimal("4.00"), vm.uiState.value.activeProducts.first().price)

        vm.onCancelInlineEdit()
        assertNull(vm.uiState.value.inlineEdit)
        assertEquals(BigDecimal("4.00"), vm.uiState.value.activeProducts.first().price)

        vm.onStartInlineEdit(product)
        vm.onInlineDraftChanged("4.75")
        vm.onSaveInlineEdit(workerId = "w-1")
        assertNull(vm.uiState.value.inlineEdit)
        assertEquals(BigDecimal("4.75"), vm.uiState.value.activeProducts.first().price)
        assertEquals(2L, vm.uiState.value.activeProducts.first().version)
    }

    @Test
    fun `deactivates logically, cancels deactivation, views inactive, and reactivates`() = runTest(testDispatcher) {
        val repo = InMemoryProductRepository()
        val product = repo.createProduct("Brócoli", BigDecimal("5.00"), ProductUnit.UNIT, "w-1").getOrThrow()
        val vm = PricesViewModel(repo)

        vm.onRequestDeactivate(product)
        assertEquals(product, vm.uiState.value.pendingDeactivateProduct)
        vm.onCancelDeactivate()
        assertNull(vm.uiState.value.pendingDeactivateProduct)
        assertEquals(1, vm.uiState.value.activeProducts.size)

        vm.onRequestDeactivate(product)
        vm.onConfirmDeactivate(workerId = "w-1")
        assertTrue(vm.uiState.value.activeProducts.isEmpty())
        assertEquals(1, vm.uiState.value.inactiveProducts.size)

        vm.onShowInactiveChanged(true)
        assertEquals(1, vm.uiState.value.visibleProducts.size)

        val inactive = vm.uiState.value.inactiveProducts.first()
        vm.onReactivateProduct(inactive, workerId = "w-2")
        assertEquals(1, vm.uiState.value.activeProducts.size)
        assertTrue(vm.uiState.value.inactiveProducts.isEmpty())
    }

    @Test
    fun `detects optimistic conflict, preserves local draft, and allows discard or continue on new version`() = runTest(testDispatcher) {
        val repo = InMemoryProductRepository()
        val product = repo.createProduct("Palta", BigDecimal("8.00"), ProductUnit.KG, "w-1").getOrThrow()
        val vm = PricesViewModel(repo)

        // Start inline edit on version 1
        vm.onStartInlineEdit(product)
        vm.onInlineDraftChanged("9.50")

        // Simulate external update to version 2 while user is editing
        repo.simulateExternalUpdate(id = product.id, newPrice = BigDecimal("8.80"), workerId = "w-other")

        // Draft must remain untouched and externalUpdatedProduct surfaced
        assertEquals("9.50", vm.uiState.value.inlineEdit?.draftInput)
        assertEquals(BigDecimal("8.80"), vm.uiState.value.inlineEdit?.externalUpdatedProduct?.price)

        // Attempt to save against stale version 1 -> Conflict
        vm.onSaveInlineEdit(workerId = "w-1")
        val conflict = vm.uiState.value.conflict
        assertNotNull(conflict)
        assertEquals(BigDecimal("8.80"), conflict?.currentProduct?.price)
        assertEquals("9.50", vm.uiState.value.inlineEdit?.draftInput)

        // Continue editing on new version 2 -> preserves draft "9.50" and saves cleanly
        vm.onContinueEditingAfterConflict()
        assertNull(vm.uiState.value.conflict)
        assertEquals(2L, vm.uiState.value.inlineEdit?.expectedVersion)
        assertEquals("9.50", vm.uiState.value.inlineEdit?.draftInput)

        vm.onSaveInlineEdit(workerId = "w-1")
        assertNull(vm.uiState.value.inlineEdit)
        assertEquals(BigDecimal("9.50"), vm.uiState.value.activeProducts.first().price)
        assertEquals(3L, vm.uiState.value.activeProducts.first().version)

        // Also verify explicit discard draft on conflict
        val latest = vm.uiState.value.activeProducts.first()
        vm.onStartInlineEdit(latest)
        vm.onInlineDraftChanged("10.00")
        repo.simulateExternalUpdate(id = latest.id, newPrice = BigDecimal("9.80"), workerId = "w-other")
        vm.onSaveInlineEdit(workerId = "w-1")
        assertNotNull(vm.uiState.value.conflict)
        vm.onDiscardConflictDraft()
        assertNull(vm.uiState.value.conflict)
        assertNull(vm.uiState.value.inlineEdit)
        assertEquals(BigDecimal("9.80"), vm.uiState.value.activeProducts.first().price)
    }
}
