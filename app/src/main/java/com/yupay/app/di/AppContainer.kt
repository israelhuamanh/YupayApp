package com.yupay.app.di

import android.content.Context
import com.yupay.app.core.network.AndroidNetworkMonitor
import com.yupay.app.core.network.NetworkMonitor
import com.yupay.app.core.network.SupabaseClientProvider
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.local.WorkerPreferencesDataStore
import com.yupay.app.data.remote.SupabaseAuthDataSource
import com.yupay.app.data.remote.SupabaseOrderDataSource
import com.yupay.app.data.remote.SupabaseProductDataSource
import com.yupay.app.data.remote.SupabaseWorkerDataSource
import com.yupay.app.data.repository.RealtimeSyncManager
import com.yupay.app.data.repository.SupabaseOrderRepository
import com.yupay.app.data.repository.SupabaseProductRepository
import com.yupay.app.data.repository.SupabaseWorkerRepository
import com.yupay.app.domain.model.SyncStatus
import com.yupay.app.domain.repository.OrderRepository
import com.yupay.app.domain.repository.ProductRepository
import com.yupay.app.domain.repository.WorkerRepository
import com.yupay.app.feature.orders.presentation.OrdersViewModel
import com.yupay.app.feature.prices.presentation.PricesViewModel
import com.yupay.app.feature.workers.presentation.WorkersViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow

/**
 * Manual dependency container for YupayApp (no Hilt/Koin/Dagger).
 *
 * Phase 5 wires Supabase repositories, anonymous Auth session coordination,
 * [NetworkMonitor], and [RealtimeSyncManager] without changing ViewModel
 * or screen dependencies on domain repository interfaces.
 */
class AppContainer(
    val appContext: Context,
) {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val supabaseClientProvider: SupabaseClientProvider by lazy {
        SupabaseClientProvider()
    }

    val networkMonitor: NetworkMonitor by lazy {
        AndroidNetworkMonitor(appContext)
    }

    val sessionCoordinator: SupabaseSessionCoordinator by lazy {
        val client = supabaseClientProvider.client
        SupabaseSessionCoordinator(
            isConfigured = supabaseClientProvider.isConfigured,
            authGateway = client?.let { SupabaseAuthDataSource(it) },
        )
    }

    val workerPreferencesDataStore: WorkerPreferencesDataStore by lazy {
        WorkerPreferencesDataStore(appContext)
    }

    private val supabaseWorkerRepository: SupabaseWorkerRepository by lazy {
        SupabaseWorkerRepository(
            preferencesDataStore = workerPreferencesDataStore,
            sessionCoordinator = sessionCoordinator,
            remoteDataSource = supabaseClientProvider.client?.let { SupabaseWorkerDataSource(it) },
        )
    }

    private val supabaseProductRepository: SupabaseProductRepository by lazy {
        SupabaseProductRepository(
            sessionCoordinator = sessionCoordinator,
            remoteDataSource = supabaseClientProvider.client?.let { SupabaseProductDataSource(it) },
        )
    }

    private val supabaseOrderRepository: SupabaseOrderRepository by lazy {
        SupabaseOrderRepository(
            sessionCoordinator = sessionCoordinator,
            remoteDataSource = supabaseClientProvider.client?.let { SupabaseOrderDataSource(it) },
        )
    }

    val workerRepository: WorkerRepository get() = supabaseWorkerRepository
    val productRepository: ProductRepository get() = supabaseProductRepository
    val orderRepository: OrderRepository get() = supabaseOrderRepository

    val realtimeSyncManager: RealtimeSyncManager by lazy {
        RealtimeSyncManager(
            client = supabaseClientProvider.client,
            sessionCoordinator = sessionCoordinator,
            networkMonitor = networkMonitor,
            workerRepository = supabaseWorkerRepository,
            productRepository = supabaseProductRepository,
            orderRepository = supabaseOrderRepository,
            scope = applicationScope,
        )
    }

    val syncStatus: StateFlow<SyncStatus>
        get() = realtimeSyncManager.syncStatus

    fun startSync() {
        realtimeSyncManager.start()
    }

    fun requestManualSync() {
        realtimeSyncManager.requestManualSync()
    }

    fun workersViewModelFactory(): WorkersViewModel.Factory =
        WorkersViewModel.Factory(workerRepository)

    fun pricesViewModelFactory(): PricesViewModel.Factory =
        PricesViewModel.Factory(productRepository)

    fun ordersViewModelFactory(): OrdersViewModel.Factory =
        OrdersViewModel.Factory(
            orderRepository = orderRepository,
            productRepository = productRepository,
            workerRepository = workerRepository,
        )
}
