package com.yupay.app.data.repository

import com.yupay.app.core.network.SupabaseErrorMapper
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.models.SupabaseMappers.toDomain
import com.yupay.app.data.models.WorkerProfileDto
import com.yupay.app.data.remote.WorkerRemoteDataSource
import com.yupay.app.domain.model.Worker
import com.yupay.app.domain.model.WorkerValidationException
import com.yupay.app.domain.repository.WorkerRepository
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update

/**
 * Supabase-backed [WorkerRepository].
 *
 * Reads shared profiles from `public.profiles`, writes exclusively via the
 * `create_worker_profile` SECURITY DEFINER RPC, and stores only the locally
 * selected operational worker in [WorkerPreferencesDataStore].
 */
class SupabaseWorkerRepository(
    private val preferencesDataStore: WorkerPreferencesDataStore,
    private val sessionCoordinator: SupabaseSessionCoordinator,
    private val remoteDataSource: WorkerRemoteDataSource?,
) : WorkerRepository {

    private val _workers = MutableStateFlow<List<Worker>>(emptyList())
    private val _hasLoadedRemote = MutableStateFlow(false)

    override fun observeWorkers(): Flow<List<Worker>> = _workers.asStateFlow()

    override fun observeSelectedWorker(): Flow<Worker?> = combine(
        preferencesDataStore.observeSelectedWorker(),
        _workers,
        _hasLoadedRemote,
    ) { savedPref, workers, hasLoadedRemote ->
        if (savedPref == null) {
            null
        } else {
            workers.firstOrNull { it.id == savedPref.workerId }
                ?: if (!hasLoadedRemote) {
                    // Preserve remembered local worker immediately on cold/offline launch
                    // until remote catalog sync validates availability.
                    Worker(
                        id = savedPref.workerId,
                        displayName = savedPref.workerName,
                        createdAt = Instant.EPOCH,
                    )
                } else {
                    null
                }
        }
    }

    override suspend fun selectWorker(workerId: String) {
        val worker = _workers.value.firstOrNull { it.id == workerId }
        if (worker != null) {
            preferencesDataStore.saveSelectedWorker(worker.id, worker.displayName)
        }
    }

    override suspend fun createWorker(displayName: String): Result<Worker> {
        val normalized = normalizeName(displayName)
        if (normalized.isEmpty()) {
            return Result.failure(WorkerValidationException.EmptyName())
        }
        if (normalized.length < 2) {
            return Result.failure(WorkerValidationException.TooShort())
        }
        if (normalized.length > 60) {
            return Result.failure(WorkerValidationException.TooLong())
        }

        return runCatching {
            sessionCoordinator.ensureAuthenticated().getOrThrow()
            val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
            val created = ds.createWorkerProfile(normalized).toDomain()
            upsertWorker(created)
            created
        }.recoverCatching { error ->
            throw SupabaseErrorMapper.toWorkerException(error, normalized)
        }
    }

    override suspend fun refresh(): Result<Unit> = runCatching {
        sessionCoordinator.ensureAuthenticated().getOrThrow()
        val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
        val remoteWorkers = ds.fetchProfiles()
            .map { it.toDomain() }
            .sortedBy { it.displayName.lowercase() }

        _workers.value = remoteWorkers
        _hasLoadedRemote.value = true

        val savedPref = preferencesDataStore.observeSelectedWorker().firstOrNull()
        if (savedPref != null && remoteWorkers.none { it.id == savedPref.workerId }) {
            preferencesDataStore.clearSelectedWorker()
        }
    }.recoverCatching { error ->
        throw IllegalStateException(
            SupabaseErrorMapper.toUserMessage(error, "No se pudo actualizar la lista de trabajadores."),
            error,
        )
    }

    fun onRealtimeProfileInserted(dto: WorkerProfileDto) {
        runCatching { dto.toDomain() }.onSuccess { worker ->
            upsertWorker(worker)
        }
    }

    private fun upsertWorker(worker: Worker) {
        _workers.update { current ->
            (current.filterNot { it.id == worker.id } + worker)
                .sortedBy { it.displayName.lowercase() }
        }
    }

    private fun normalizeName(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ")
}
