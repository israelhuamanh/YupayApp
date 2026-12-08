package com.yupay.app.data.remote

import com.yupay.app.core.network.AnonymousAuthGateway
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth

/**
 * Supabase Auth data source executing anonymous authentication (`signInAnonymously`)
 * without email or password.
 */
class SupabaseAuthDataSource(
    private val client: SupabaseClient,
) : AnonymousAuthGateway {

    override suspend fun awaitInitialSessionLoaded() {
        client.auth.awaitInitialization()
    }

    override fun currentSessionUserId(): String? =
        client.auth.currentSessionOrNull()?.user?.id

    override suspend fun signInAnonymously() {
        client.auth.signInAnonymously()
    }
}
