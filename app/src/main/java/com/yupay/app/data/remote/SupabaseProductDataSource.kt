package com.yupay.app.data.remote

import com.yupay.app.data.models.CreateProductRpcParams
import com.yupay.app.data.models.ProductDto
import com.yupay.app.data.models.UpdateProductRpcParams
import com.yupay.app.data.models.UpdateProductRpcResponseDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface ProductRemoteDataSource {
    suspend fun fetchProducts(): List<ProductDto>
    suspend fun createProduct(params: CreateProductRpcParams): ProductDto
    suspend fun updateProductWithVersion(params: UpdateProductRpcParams): UpdateProductRpcResponseDto
}

class SupabaseProductDataSource(
    private val client: SupabaseClient,
) : ProductRemoteDataSource {

    override suspend fun fetchProducts(): List<ProductDto> =
        client.postgrest
            .from("products")
            .select {
                order(column = "name", order = Order.ASCENDING)
            }
            .decodeList()

    override suspend fun createProduct(params: CreateProductRpcParams): ProductDto =
        client.postgrest
            .rpc(
                function = "create_product",
                parameters = buildJsonObject {
                    put("p_name", params.name)
                    put("p_price", params.price)
                    put("p_unit", params.unit)
                    put("p_worker_id", params.workerId)
                },
            )
            .decodeAs()

    override suspend fun updateProductWithVersion(
        params: UpdateProductRpcParams,
    ): UpdateProductRpcResponseDto =
        client.postgrest
            .rpc(
                function = "update_product_with_version",
                parameters = buildJsonObject {
                    put("p_id", params.id)
                    put("p_expected_version", params.expectedVersion)
                    put("p_name", params.name)
                    put("p_price", params.price)
                    put("p_unit", params.unit)
                    put("p_is_active", params.isActive)
                    put("p_worker_id", params.workerId)
                },
            )
            .decodeAs()
}
