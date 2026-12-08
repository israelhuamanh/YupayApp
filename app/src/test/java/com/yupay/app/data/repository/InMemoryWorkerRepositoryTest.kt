package com.yupay.app.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.domain.model.WorkerValidationException
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class InMemoryWorkerRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(scope: TestScope, fileName: String = "repo_worker.preferences_pb"): InMemoryWorkerRepository {
        val ds = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { File(tempFolder.root, fileName) },
        )
        return InMemoryWorkerRepository(preferencesDataStore = WorkerPreferencesDataStore(ds))
    }

    @Test
    fun `creates worker with normalized spaces and persists selection`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(this)
        val result = repo.createWorker("   María   Elena  ")
        assertTrue(result.isSuccess)
        val created = result.getOrThrow()
        assertEquals("María Elena", created.displayName)

        repo.selectWorker(created.id)
        assertEquals(created, repo.observeSelectedWorker().first())
    }

    @Test
    fun `rejects empty, too short, too long, and case-insensitive duplicate names`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(this)

        assertTrue(repo.createWorker("   ").exceptionOrNull() is WorkerValidationException.EmptyName)
        assertTrue(repo.createWorker("A").exceptionOrNull() is WorkerValidationException.TooShort)
        assertTrue(repo.createWorker("A".repeat(61)).exceptionOrNull() is WorkerValidationException.TooLong)

        val duplicate = repo.createWorker("  rOsA  ")
        assertTrue(duplicate.exceptionOrNull() is WorkerValidationException.DuplicateName)
    }

    @Test
    fun `switches active worker without deleting existing workers`() = runTest(UnconfinedTestDispatcher()) {
        val repo = createRepository(this)
        val initialWorkers = repo.observeWorkers().first()
        assertEquals(3, initialWorkers.size)

        repo.selectWorker(initialWorkers[0].id)
        assertEquals(initialWorkers[0], repo.observeSelectedWorker().first())

        repo.selectWorker(initialWorkers[1].id)
        assertEquals(initialWorkers[1], repo.observeSelectedWorker().first())
        assertEquals(3, repo.observeWorkers().first().size)
    }

    @Test
    fun `repository contract exposes no delete operation for workers`() {
        val methodNames = InMemoryWorkerRepository::class.java.declaredMethods.map { it.name.lowercase() }
        assertFalse(methodNames.any { it.contains("delete") || it.contains("remove") })
    }
}
