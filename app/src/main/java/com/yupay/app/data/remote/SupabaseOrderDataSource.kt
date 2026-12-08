package com.yupay.app.data.remote

import com.yupay.app.data.models.CreateOrderRpcParams
import com.yupay.app.data.models.CreateOrderRpcResponseDto
import com.yupay.app.data.models.OrderDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface OrderRemoteDataSource {
    suspend fun fetchOrdersWithItems(): List<OrderDto>
    suspend fun fetchOrderById(orderId: String): OrderDto?
    suspend fun createOrder(params: CreateOrderRpcParams): CreateOrderRpcResponseDto
}

class SupabaseOrderDataSource(
    private val client: SupabaseClient,
) : OrderRemoteDataSource {

    override suspend fun fetchOrdersWithItems(): List<OrderDto> =
        client.postgrest
            .from("orders")
            .select(columns = Columns.raw("*, order_items(*)")) {
                order(column = "created_at", order = Order.DESCENDING)
            }
            .decodeList()

    override suspend fun fetchOrderById(orderId: String): OrderDto? =
        client.postgrest
            .from("orders")
            .select(columns = Columns.raw("*, order_items(*)")) {
                filter {
                    eq("id", orderId)
                }
            }
            .decodeSingleOrNull()

    override suspend fun createOrder(params: CreateOrderRpcParams): CreateOrderRpcResponseDto =
        client.postgrest
            .rpc(
                function = "create_order",
                parameters = buildJsonObject {
                    put("p_worker_id", params.workerId)
                    put("p_items", params.items)
                },
            )
            .decodeAs()
}
