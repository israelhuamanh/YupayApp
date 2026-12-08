package com.yupay.app.data.local

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class WorkerPreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: TestScope, fileName: String = "test_worker.preferences_pb"): WorkerPreferencesDataStore {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        return WorkerPreferencesDataStore(dataStore)
    }

    @Test
    fun `returns null when no worker selection is saved`() = runTest(UnconfinedTestDispatcher()) {
        val store = createStore(this)
        assertNull(store.observeSelectedWorker().first())
    }

    @Test
    fun `saves, updates, and clears worker selection atomically`() = runTest(UnconfinedTestDispatcher()) {
        val store = createStore(this)

        store.saveSelectedWorker(workerId = "w-1", workerName = "Rosa")
        assertEquals(
            SelectedWorkerPreference(workerId = "w-1", workerName = "Rosa"),
            store.observeSelectedWorker().first(),
        )

        store.saveSelectedWorker(workerId = "w-2", workerName = "Carlos")
        assertEquals(
            SelectedWorkerPreference(workerId = "w-2", workerName = "Carlos"),
            store.observeSelectedWorker().first(),
        )

        store.clearSelectedWorker()
        assertNull(store.observeSelectedWorker().first())
    }
}
