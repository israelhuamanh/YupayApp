package com.yupay.app.di

import android.content.Context
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.repository.InMemoryWorkerRepository
import com.yupay.app.domain.repository.WorkerRepository
import com.yupay.app.feature.workers.presentation.WorkersViewModel

/**
 * Manual dependency container for YupayApp (no Hilt/Koin/Dagger).
 *
 * Phase 2 wires local [WorkerPreferencesDataStore] and provisional [InMemoryWorkerRepository].
 * In Phase 5, [workerRepository] will be swapped for the Supabase implementation without
 * changing screens or ViewModels.
 */
class AppContainer(
    val appContext: Context,
) {
    val workerPreferencesDataStore: WorkerPreferencesDataStore by lazy {
        WorkerPreferencesDataStore(appContext)
    }

    val workerRepository: WorkerRepository by lazy {
        InMemoryWorkerRepository(preferencesDataStore = workerPreferencesDataStore)
    }

    fun workersViewModelFactory(): WorkersViewModel.Factory =
        WorkersViewModel.Factory(workerRepository)
}
