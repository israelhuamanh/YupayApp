package com.yupay.app.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class WorkerProfileDto(
    val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("created_by_device_id") val createdByDeviceId: String? = null,
)

@Serializable
data class ProductDto(
    val id: String,
    val name: String,
    val price: JsonPrimitive,
    val unit: String,
    @SerialName("is_active") val isActive: Boolean,
    val version: Long,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("updated_by_worker_id") val updatedByWorkerId: String,
)

@Serializable
data class OrderItemDto(
    val id: String,
    @SerialName("order_id") val orderId: String,
    @SerialName("product_id") val productId: String,
    @SerialName("product_name_snapshot") val productNameSnapshot: String,
    @SerialName("unit_snapshot") val unitSnapshot: String,
    @SerialName("line_amount") val lineAmount: JsonPrimitive,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class OrderDto(
    val id: String,
    @SerialName("worker_id") val workerId: String,
    @SerialName("worker_name_snapshot") val workerNameSnapshot: String,
    @SerialName("total_amount") val totalAmount: JsonPrimitive,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("order_items") val orderItems: List<OrderItemDto> = emptyList(),
)

@Serializable
data class CreateWorkerProfileRpcParams(
    @SerialName("p_display_name") val displayName: String,
)

@Serializable
data class CreateProductRpcParams(
    @SerialName("p_name") val name: String,
    @SerialName("p_price") val price: String,
    @SerialName("p_unit") val unit: String,
    @SerialName("p_worker_id") val workerId: String,
)

@Serializable
data class UpdateProductRpcParams(
    @SerialName("p_id") val id: String,
    @SerialName("p_expected_version") val expectedVersion: Long,
    @SerialName("p_name") val name: String,
    @SerialName("p_price") val price: String,
    @SerialName("p_unit") val unit: String,
    @SerialName("p_is_active") val isActive: Boolean,
    @SerialName("p_worker_id") val workerId: String,
)

@Serializable
data class UpdateProductRpcResponseDto(
    val status: String,
    val product: ProductDto? = null,
    @SerialName("current_product") val currentProduct: ProductDto? = null,
)

@Serializable
data class CreateOrderRpcParams(
    @SerialName("p_worker_id") val workerId: String,
    @SerialName("p_items") val items: JsonArray,
)

@Serializable
data class CreateOrderRpcResponseDto(
    val order: OrderDto,
    val items: List<OrderItemDto> = emptyList(),
)
