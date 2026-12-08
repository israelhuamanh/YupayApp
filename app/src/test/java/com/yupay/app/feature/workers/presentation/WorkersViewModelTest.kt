package com.yupay.app.feature.workers.presentation

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.repository.InMemoryWorkerRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class WorkersViewModelTest {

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

    private fun createViewModel(scope: TestScope, fileName: String = "vm_worker.preferences_pb"): WorkersViewModel {
        val ds = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        val repo = InMemoryWorkerRepository(WorkerPreferencesDataStore(ds))
        return WorkersViewModel(repo)
    }

    @Test
    fun `loads initial workers with no active selection and confirms pending selection`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        val initial = vm.uiState.value
        assertFalse(initial.isLoading)
        assertEquals(3, initial.workers.size)
        assertNull(initial.selectedWorker)

        val target = initial.workers.first()
        vm.onPendingWorkerClick(target.id)
        assertTrue(vm.uiState.value.canConfirmInitialSelection)

        vm.onConfirmInitialSelection()
        assertEquals(target, vm.uiState.value.selectedWorker)
    }

    @Test
    fun `creates new worker, selects it, and surfaces duplicate error`() = runTest(testDispatcher) {
        val vm = createViewModel(this)

        vm.onNewWorkerNameChanged("  Pedro ")
        vm.onCreateAndSelectWorker()
        assertEquals("Pedro", vm.uiState.value.selectedWorker?.displayName)
        assertEquals("", vm.uiState.value.newWorkerNameInput)
        assertNull(vm.uiState.value.inputError)

        vm.onNewWorkerNameChanged("pedro")
        vm.onCreateAndSelectWorker()
        assertTrue(vm.uiState.value.inputError is WorkerInputError.Duplicate)
    }

    @Test
    fun `switches worker from sheet and closes sheet`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        val workers = vm.uiState.value.workers

        vm.onPendingWorkerClick(workers[0].id)
        vm.onConfirmInitialSelection()
        assertEquals(workers[0], vm.uiState.value.selectedWorker)

        vm.onOpenSwitchSheet()
        assertTrue(vm.uiState.value.isSwitchSheetOpen)

        vm.onSwitchWorkerSelected(workers[2].id)
        assertEquals(workers[2], vm.uiState.value.selectedWorker)
        assertFalse(vm.uiState.value.isSwitchSheetOpen)
    }
}
