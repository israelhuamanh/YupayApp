package com.yupay.app.domain.repository

import com.yupay.app.domain.model.Worker
import kotlinx.coroutines.flow.Flow

/**
 * Contract for shared worker profiles and locally remembered active selection.
 */
interface WorkerRepository {
    fun observeWorkers(): Flow<List<Worker>>
    fun observeSelectedWorker(): Flow<Worker?>
    suspend fun selectWorker(workerId: String)
    suspend fun createWorker(displayName: String): Result<Worker>
    suspend fun refresh(): Result<Unit>
}
