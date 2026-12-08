package com.yupay.app.data.remote

import com.yupay.app.data.models.WorkerProfileDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface WorkerRemoteDataSource {
    suspend fun fetchProfiles(): List<WorkerProfileDto>
    suspend fun createWorkerProfile(displayName: String): WorkerProfileDto
}

class SupabaseWorkerDataSource(
    private val client: SupabaseClient,
) : WorkerRemoteDataSource {

    override suspend fun fetchProfiles(): List<WorkerProfileDto> =
        client.postgrest
            .from("profiles")
            .select {
                order(column = "display_name", order = Order.ASCENDING)
            }
            .decodeList()

    override suspend fun createWorkerProfile(displayName: String): WorkerProfileDto =
        client.postgrest
            .rpc(
                function = "create_worker_profile",
                parameters = buildJsonObject {
                    put("p_display_name", displayName)
                },
            )
            .decodeAs()
}
