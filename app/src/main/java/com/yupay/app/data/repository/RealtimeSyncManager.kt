package com.yupay.app.data.repository

import com.yupay.app.core.network.NetworkMonitor
import com.yupay.app.core.network.SupabaseErrorMapper
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.data.models.ProductDto
import com.yupay.app.data.models.WorkerProfileDto
import com.yupay.app.domain.model.SyncStatus
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.jsonPrimitive

/**
 * Coordinates anonymous Auth initialization, Realtime subscriptions on
 * `profiles`, `products`, and `orders`, and automatic reconnect + refresh
 * when connectivity returns.
 */
class RealtimeSyncManager(
    private val client: SupabaseClient?,
    private val sessionCoordinator: SupabaseSessionCoordinator,
    private val networkMonitor: NetworkMonitor,
    private val workerRepository: SupabaseWorkerRepository,
    private val productRepository: SupabaseProductRepository,
    private val orderRepository: SupabaseOrderRepository,
    private val scope: CoroutineScope,
) {
    private val syncMutex = Mutex()
    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var started = false
    private var activeChannel: RealtimeChannel? = null
    private var channelJobs: List<Job> = emptyList()

    fun start() {
        if (started) return
        started = true

        if (client == null) {
            _syncStatus.value = SyncStatus.Error(
                "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties para sincronizar.",
            )
            return
        }

        // Observe connectivity transitions
        networkMonitor.isOnline
            .onEach { online ->
                if (!online) {
                    _syncStatus.value = SyncStatus.Offline
                }
            }
            .launchIn(scope)

        networkMonitor.isOnline
            .drop(1)
            .onEach { online ->
                if (online) {
                    syncAndSubscribe()
                }
            }
            .launchIn(scope)

        scope.launch {
            if (!networkMonitor.isOnline.value) {
                _syncStatus.value = SyncStatus.Offline
            } else {
                syncAndSubscribe()
            }
        }
    }

    fun requestManualSync() {
        if (client == null) return
        scope.launch {
            if (!networkMonitor.isOnline.value) {
                _syncStatus.value = SyncStatus.Offline
            } else {
                syncAndSubscribe()
            }
        }
    }

    private suspend fun syncAndSubscribe() {
        val supabase = client ?: return
        syncMutex.withLock {
            _syncStatus.value = SyncStatus.Syncing

            val authResult = sessionCoordinator.ensureAuthenticated()
            if (authResult.isFailure) {
                val err = authResult.exceptionOrNull()
                _syncStatus.value = if (!networkMonitor.isOnline.value) {
                    SyncStatus.Offline
                } else {
                    SyncStatus.Error(
                        SupabaseErrorMapper.toUserMessage(
                            err ?: IllegalStateException(),
                            "No se pudo conectar con Supabase.",
                        ),
                    )
                }
                return
            }

            // Refresh all 3 shared collections first
            val workerRefresh = workerRepository.refresh()
            val productRefresh = productRepository.refresh()
            val orderRefresh = orderRepository.refresh()

            val firstFailure = workerRefresh.exceptionOrNull()
                ?: productRefresh.exceptionOrNull()
                ?: orderRefresh.exceptionOrNull()

            if (firstFailure != null) {
                _syncStatus.value = if (!networkMonitor.isOnline.value) {
                    SyncStatus.Offline
                } else {
                    SyncStatus.Error(
                        SupabaseErrorMapper.toUserMessage(firstFailure, "Error al sincronizar datos."),
                    )
                }
                return
            }

            // Establish Realtime subscriptions only after Auth session is confirmed
            runCatching {
                resubscribeRealtime(supabase)
            }.onSuccess {
                _syncStatus.value = if (networkMonitor.isOnline.value) {
                    SyncStatus.Idle
                } else {
                    SyncStatus.Offline
                }
            }.onFailure { error ->
                _syncStatus.value = if (!networkMonitor.isOnline.value) {
                    SyncStatus.Offline
                } else {
                    SyncStatus.Error(
                        SupabaseErrorMapper.toUserMessage(
                            error,
                            "Sincronización en tiempo real interrumpida.",
                        ),
                    )
                }
            }
        }
    }

    private suspend fun resubscribeRealtime(supabase: SupabaseClient) {
        channelJobs.forEach { it.cancel() }
        channelJobs = emptyList()

        activeChannel?.let { previous ->
            runCatching { previous.unsubscribe() }
            runCatching { supabase.realtime.removeChannel(previous) }
        }

        val channel = supabase.channel("yupay-shared-sync")

        val profileInserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "profiles"
        }
        val productInserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "products"
        }
        val productUpdates = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "products"
        }
        val orderInserts = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "orders"
        }

        val jobs = listOf(
            profileInserts.onEach { action ->
                runCatching { action.decodeRecord<WorkerProfileDto>() }
                    .onSuccess { workerRepository.onRealtimeProfileInserted(it) }
            }.launchIn(scope),

            productInserts.onEach { action ->
                runCatching { action.decodeRecord<ProductDto>() }
                    .onSuccess { productRepository.onRealtimeProductUpserted(it) }
            }.launchIn(scope),

            productUpdates.onEach { action ->
                runCatching { action.decodeRecord<ProductDto>() }
                    .onSuccess { productRepository.onRealtimeProductUpserted(it) }
            }.launchIn(scope),

            orderInserts.onEach { action ->
                val orderId = action.record["id"]?.jsonPrimitive?.content.orEmpty()
                if (orderId.isNotBlank()) {
                    orderRepository.onRealtimeOrderInserted(orderId)
                }
            }.launchIn(scope),
        )

        channel.subscribe()
        activeChannel = channel
        channelJobs = jobs
    }
}
