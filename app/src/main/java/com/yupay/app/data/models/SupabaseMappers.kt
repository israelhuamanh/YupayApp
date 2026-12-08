package com.yupay.app.data.models

import com.yupay.app.domain.model.Order
import com.yupay.app.domain.model.OrderItem
import com.yupay.app.domain.model.OrderStatus
import com.yupay.app.domain.model.Product
import com.yupay.app.domain.model.ProductUnit
import com.yupay.app.domain.model.ProductUpdateResult
import com.yupay.app.domain.model.Worker
import com.yupay.app.domain.repository.NewOrderLine
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Explicit mappers between Supabase DTOs and pure domain models.
 *
 * Monetary values are converted directly from [JsonPrimitive.content] to [BigDecimal]
 * without ever passing through [Double] or [Float].
 */
object SupabaseMappers {

    fun WorkerProfileDto.toDomain(): Worker = Worker(
        id = id,
        displayName = displayName,
        createdAt = parseTimestamp(createdAt),
    )

    fun ProductDto.toDomain(): Product = Product(
        id = id,
        name = name,
        unit = ProductUnit.fromCode(unit),
        price = parseDecimal(price),
        isActive = isActive,
        version = version,
        createdAt = parseTimestamp(createdAt),
        updatedAt = parseTimestamp(updatedAt),
        updatedByWorkerId = updatedByWorkerId,
    )

    fun UpdateProductRpcResponseDto.toDomainResult(): ProductUpdateResult = when (status.uppercase()) {
        "UPDATED" -> ProductUpdateResult.Updated(
            requireNotNull(product) { "Missing product in UPDATED RPC payload" }.toDomain(),
        )

        "CONFLICT" -> ProductUpdateResult.Conflict(
            requireNotNull(currentProduct) { "Missing current_product in CONFLICT RPC payload" }.toDomain(),
        )

        "NOT_FOUND" -> ProductUpdateResult.NotFound

        else -> throw IllegalStateException("Unexpected update_product_with_version status: $status")
    }

    fun OrderItemDto.toDomain(): OrderItem = OrderItem(
        id = id,
        orderId = orderId,
        productId = productId,
        productNameSnapshot = productNameSnapshot,
        unitSnapshot = ProductUnit.fromCode(unitSnapshot),
        lineAmount = parseDecimal(lineAmount),
        createdAt = parseTimestamp(createdAt),
    )

    fun OrderDto.toDomain(overrideItems: List<OrderItemDto>? = null): Order {
        val rawItems = overrideItems ?: orderItems
        return Order(
            id = id,
            workerId = workerId,
            workerNameSnapshot = workerNameSnapshot,
            totalAmount = parseDecimal(totalAmount),
            status = parseOrderStatus(status),
            createdAt = parseTimestamp(createdAt),
            items = rawItems.map { it.toDomain() },
        )
    }

    fun CreateOrderRpcResponseDto.toDomain(): Order = order.toDomain(overrideItems = items)

    fun List<NewOrderLine>.toCreateOrderJsonArray(): JsonArray = JsonArray(
        map { line ->
            buildJsonObject {
                put("product_id", line.productId)
                put("line_amount", line.lineAmount.setScale(2, RoundingMode.UNNECESSARY).toPlainString())
            }
        },
    )

    fun parseDecimal(primitive: JsonPrimitive): BigDecimal {
        val raw = primitive.content.trim()
        require(raw.isNotEmpty()) { "Empty numeric value from server" }
        val parsed = BigDecimal(raw)
        require(parsed.scale() <= 2) { "Server returned monetary value with scale > 2: $raw" }
        return parsed.setScale(2, RoundingMode.UNNECESSARY)
    }

    fun parseTimestamp(raw: String): Instant {
        val trimmed = raw.trim()
        // PostgreSQL timestamptz may emit space separator ("2026-12-07 15:00:00+00")
        // or short "+00" offset; normalize to strict ISO-8601 OffsetDateTime.
        val isoT = if (trimmed.length > 10 && trimmed[10] == ' ') {
            trimmed.substring(0, 10) + "T" + trimmed.substring(11)
        } else {
            trimmed
        }
        val normalized = when {
            isoT.endsWith("+00") -> "${isoT}:00"
            isoT.endsWith("-00") -> "${isoT}:00"
            else -> isoT
        }
        return OffsetDateTime.parse(normalized).toInstant()
    }

    private fun parseOrderStatus(raw: String): OrderStatus = when (raw.lowercase()) {
        "registered" -> OrderStatus.REGISTERED
        else -> throw IllegalArgumentException("Unsupported order status: $raw")
    }
}
