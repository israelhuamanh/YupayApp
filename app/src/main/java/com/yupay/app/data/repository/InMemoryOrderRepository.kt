package com.yupay.app.data.repository

import com.yupay.app.core.utils.MoneyUtils
import com.yupay.app.core.utils.MoneyValidationResult
import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.OrderItem
import com.yupay.app.domain.model.OrderStatus
import com.yupay.app.domain.model.OrderValidationException
import com.yupay.app.domain.repository.NewOrderLine
import com.yupay.app.domain.repository.OrderRepository
import com.yupay.app.domain.repository.ProductRepository
import com.yupay.app.domain.repository.WorkerRepository
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Provisional in-memory implementation of [OrderRepository] for Phase 4.
 *
 * Thread-safe via [Mutex], validates worker & active products against the existing
 * [WorkerRepository] and [ProductRepository] contracts (single source of truth),
 * computes totals strictly with [MoneyUtils] (BigDecimal), captures immutable
 * historical snapshots, and exposes no edit or delete operations.
 */
class InMemoryOrderRepository(
    private val workerRepository: WorkerRepository,
    private val productRepository: ProductRepository,
    private val clock: () -> Instant = { Instant.now() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : OrderRepository {

    private val mutex = Mutex()
    private val ordersFlow = MutableStateFlow<List<Order>>(emptyList())

    override fun observeOrders(): Flow<List<Order>> = ordersFlow.asStateFlow()

    override suspend fun getOrderById(orderId: String): Result<Order?> =
        Result.success(ordersFlow.value.firstOrNull { it.id == orderId })

    override suspend fun createOrder(
        workerId: String,
        lines: List<NewOrderLine>,
    ): Result<Order> = mutex.withLock {
        if (lines.isEmpty()) {
            return Result.failure(OrderValidationException.EmptyOrder())
        }

        val workers = workerRepository.observeWorkers().first()
        val worker = workers.firstOrNull { it.id == workerId }
            ?: return Result.failure(OrderValidationException.WorkerNotFound())

        val seenProductIds = HashSet<String>(lines.size)
        for (line in lines) {
            if (!seenProductIds.add(line.productId)) {
                return Result.failure(OrderValidationException.DuplicateProduct(line.productId))
            }
        }

        val productsById = productRepository.observeProducts().first().associateBy { it.id }
        val now = clock()
        val orderId = idGenerator()
        val builtItems = ArrayList<OrderItem>(lines.size)

        for (line in lines) {
            val product = productsById[line.productId]
                ?: return Result.failure(OrderValidationException.ProductNotFound(line.productId))

            if (!product.isActive) {
                return Result.failure(OrderValidationException.ProductInactive(product.name))
            }

            val validAmount = when (val validation = MoneyUtils.validate(line.lineAmount)) {
                is MoneyValidationResult.Invalid -> {
                    return Result.failure(
                        OrderValidationException.InvalidLineAmount(line.productId, validation.error),
                    )
                }
                is MoneyValidationResult.Valid -> validation.amount
            }

            builtItems.add(
                OrderItem(
                    id = idGenerator(),
                    orderId = orderId,
                    productId = product.id,
                    productNameSnapshot = product.name,
                    unitSnapshot = product.unit,
                    lineAmount = validAmount,
                    createdAt = now,
                ),
            )
        }

        val totalAmount = when (val sumResult = MoneyUtils.sum(builtItems.map { it.lineAmount })) {
            is MoneyValidationResult.Invalid -> {
                return Result.failure(OrderValidationException.TotalExceedsMaximum())
            }
            is MoneyValidationResult.Valid -> sumResult.amount
        }

        val order = Order(
            id = orderId,
            workerId = worker.id,
            workerNameSnapshot = worker.displayName,
            totalAmount = totalAmount,
            status = OrderStatus.REGISTERED,
            createdAt = now,
            items = builtItems.toList(),
        )

        ordersFlow.value = (ordersFlow.value + order).sortedByDescending { it.createdAt }
        Result.success(order)
    }

    override suspend fun refresh(): Result<Unit> = Result.success(Unit)
}
