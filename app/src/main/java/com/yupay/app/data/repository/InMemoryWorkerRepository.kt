package com.yupay.app.data.repository

import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.domain.model.Worker
import com.yupay.app.domain.model.WorkerValidationException
import com.yupay.app.domain.repository.WorkerRepository
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * Provisional in-memory implementation of [WorkerRepository] for Phases 2–4.
 *
 * Uses [WorkerPreferencesDataStore] to remember the active selection across app restarts,
 * while keeping the shared worker list in memory until Supabase replaces it in Phase 5.
 * Existing workers cannot be deleted.
 */
class InMemoryWorkerRepository(
    private val preferencesDataStore: WorkerPreferencesDataStore,
    initialWorkers: List<Worker> = defaultSeedWorkers(),
    private val clock: () -> Instant = { Instant.now() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : WorkerRepository {

    private val workersFlow = MutableStateFlow(initialWorkers)

    override fun observeWorkers(): Flow<List<Worker>> = workersFlow.asStateFlow()

    override fun observeSelectedWorker(): Flow<Worker?> =
        combine(
            workersFlow,
            preferencesDataStore.observeSelectedWorker(),
        ) { workers, saved ->
            if (saved == null) {
                null
            } else {
                workers.firstOrNull { it.id == saved.workerId }
            }
        }.onEach { resolved ->
            // If DataStore holds a stale worker ID not present in the catalog, clear it safely
            if (resolved == null) {
                // Only clear when a saved preference actually existed is handled by caller/refresh;
                // observeSelectedWorker stays side-effect free unless validated in refresh().
            }
        }

    override suspend fun selectWorker(workerId: String) {
        val worker = workersFlow.value.firstOrNull { it.id == workerId }
            ?: throw IllegalArgumentException("Worker not found: $workerId")
        preferencesDataStore.saveSelectedWorker(
            workerId = worker.id,
            workerName = worker.displayName,
        )
    }

    override suspend fun createWorker(displayName: String): Result<Worker> {
        val normalized = normalizeName(displayName)
        if (normalized.isEmpty()) {
            return Result.failure(WorkerValidationException.EmptyName())
        }
        if (normalized.length < MIN_NAME_LENGTH) {
            return Result.failure(WorkerValidationException.TooShort())
        }
        if (normalized.length > MAX_NAME_LENGTH) {
            return Result.failure(WorkerValidationException.TooLong())
        }

        val normalizedKey = normalized.lowercase(Locale.ROOT)
        val alreadyExists = workersFlow.value.any {
            normalizeName(it.displayName).lowercase(Locale.ROOT) == normalizedKey
        }
        if (alreadyExists) {
            return Result.failure(WorkerValidationException.DuplicateName(normalized))
        }

        val created = Worker(
            id = idGenerator(),
            displayName = normalized,
            createdAt = clock(),
        )
        workersFlow.update { current -> current + created }
        return Result.success(created)
    }

    override suspend fun refresh(): Result<Unit> = Result.success(Unit)

    suspend fun clearSelection() {
        preferencesDataStore.clearSelectedWorker()
    }

    companion object {
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 60

        fun normalizeName(raw: String): String =
            raw.trim().replace(Regex("\\s+"), " ")

        fun defaultSeedWorkers(): List<Worker> {
            val seedTime = Instant.parse("2026-12-01T08:00:00Z")
            return listOf(
                Worker(id = "worker-rosa", displayName = "Rosa", createdAt = seedTime),
                Worker(id = "worker-carlos", displayName = "Carlos", createdAt = seedTime),
                Worker(id = "worker-lucia", displayName = "Lucía", createdAt = seedTime),
            )
        }
    }
}
