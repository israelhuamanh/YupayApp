package com.yupay.app.di

import android.content.Context
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.repository.InMemoryProductRepository
import com.yupay.app.data.repository.InMemoryWorkerRepository
import com.yupay.app.domain.repository.ProductRepository
import com.yupay.app.domain.repository.WorkerRepository
import com.yupay.app.feature.prices.presentation.PricesViewModel
import com.yupay.app.feature.workers.presentation.WorkersViewModel

/**
 * Manual dependency container for YupayApp (no Hilt/Koin/Dagger).
 *
 * Phase 3 adds provisional [InMemoryProductRepository] and [PricesViewModel.Factory].
 * In Phase 5, repositories will be swapped for Supabase implementations without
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

    val productRepository: ProductRepository by lazy {
        InMemoryProductRepository()
    }

    fun workersViewModelFactory(): WorkersViewModel.Factory =
        WorkersViewModel.Factory(workerRepository)

    fun pricesViewModelFactory(): PricesViewModel.Factory =
        PricesViewModel.Factory(productRepository)
}
