package com.yupay.app.data.repository

import com.yupay.app.core.network.SupabaseErrorMapper
import com.yupay.app.core.network.SupabaseSessionCoordinator
import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.data.models.CreateOrderRpcParams
import com.yupay.app.data.models.SupabaseMappers.toCreateOrderJsonArray
import com.yupay.app.data.models.SupabaseMappers.toDomain
import com.yupay.app.data.remote.OrderRemoteDataSource
import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.repository.NewOrderLine
import com.yupay.app.domain.repository.OrderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Supabase-backed [OrderRepository].
 *
 * Reads immutable historical orders with embedded `order_items`, creates orders atomically
 * via `create_order` RPC without unsafe auto-retry on ambiguous network failures, and
 * reloads full items when a new order arrives via Realtime.
 */
class SupabaseOrderRepository(
    private val sessionCoordinator: SupabaseSessionCoordinator,
    private val remoteDataSource: OrderRemoteDataSource?,
) : OrderRepository {

    private val _orders = MutableStateFlow<List<Order>>(emptyList())

    override fun observeOrders(): Flow<List<Order>> = _orders.asStateFlow()

    override suspend fun getOrderById(orderId: String): Result<Order?> {
        val cached = _orders.value.firstOrNull { it.id == orderId }
        if (cached != null && cached.items.isNotEmpty()) {
            return Result.success(cached)
        }

        return runCatching {
            sessionCoordinator.ensureAuthenticated().getOrThrow()
            val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
            val loaded = ds.fetchOrderById(orderId)?.toDomain()
            if (loaded != null) {
                upsertOrder(loaded)
            }
            loaded
        }.recoverCatching { error ->
            throw IllegalStateException(
                SupabaseErrorMapper.toUserMessage(error, "No se pudo cargar el detalle del pedido."),
                error,
            )
        }
    }

    override suspend fun createOrder(
        workerId: String,
        lines: List<NewOrderLine>,
    ): Result<Order> {
        validateOrderLines(workerId, lines)?.let { return Result.failure(it) }

        return runCatching {
            sessionCoordinator.ensureAuthenticated().getOrThrow()
            val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
            val created = ds.createOrder(
                CreateOrderRpcParams(
                    workerId = workerId,
                    items = lines.toCreateOrderJsonArray(),
                ),
            ).toDomain()
            upsertOrder(created)
            created
        }.recoverCatching { error ->
            throw SupabaseErrorMapper.toOrderException(error)
        }
    }

    override suspend fun refresh(): Result<Unit> = runCatching {
        sessionCoordinator.ensureAuthenticated().getOrThrow()
        val ds = requireNotNull(remoteDataSource) { "Supabase no está configurado." }
        val remoteOrders = ds.fetchOrdersWithItems()
            .map { it.toDomain() }
            .sortedByDescending { it.createdAt }
        _orders.value = remoteOrders
    }.recoverCatching { error ->
        throw IllegalStateException(
            SupabaseErrorMapper.toUserMessage(error, "No se pudo actualizar el historial de pedidos."),
            error,
        )
    }

    /**
     * Triggered when Realtime notifies a new INSERT on `public.orders`.
     * Reloads the full order including its `order_items` so UI never renders partial orders.
     */
    suspend fun onRealtimeOrderInserted(orderId: String) {
        if (orderId.isBlank()) return
        runCatching {
            val ds = remoteDataSource ?: return
            val loaded = ds.fetchOrderById(orderId)?.toDomain()
            if (loaded != null) {
                upsertOrder(loaded)
            }
        }
    }

    private fun upsertOrder(order: Order) {
        _orders.update { current ->
            (current.filterNot { it.id == order.id } + order)
                .sortedByDescending { it.createdAt }
        }
    }

    private fun validateOrderLines(
        workerId: String,
        lines: List<NewOrderLine>,
    ): OrderValidationException? {
        if (workerId.isBlank()) {
            return OrderValidationException.WorkerNotFound()
        }
        if (lines.isEmpty()) {
            return OrderValidationException.EmptyOrder()
        }
        val seenProducts = HashSet<String>(lines.size)
        for (line in lines) {
            if (!seenProducts.add(line.productId)) {
                return OrderValidationException.DuplicateProduct(line.productId)
            }
            when (val validated = MoneyUtils.validate(line.lineAmount)) {
                is MoneyValidationResult.Invalid ->
                    return OrderValidationException.InvalidLineAmount(line.productId, validated.error)
                is MoneyValidationResult.Valid -> Unit
            }
        }
        return when (MoneyUtils.sum(lines.map { it.lineAmount })) {
            is MoneyValidationResult.Valid -> null
            is MoneyValidationResult.Invalid -> OrderValidationException.TotalExceedsMaximum()
        }
    }
}
