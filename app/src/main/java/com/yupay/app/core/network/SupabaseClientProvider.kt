package com.yupay.app.core.network

import com.yupay.app.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp

/**
 * Provides a single configured [SupabaseClient] instance for the application.
 *
 * Credentials are read from [BuildConfig.SUPABASE_URL] and [BuildConfig.SUPABASE_ANON_KEY]
 * (populated from ignored `local.properties`). The `service_role` key is never used in Android.
 */
class SupabaseClientProvider(
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
) {
    val isConfigured: Boolean
        get() = supabaseUrl.isNotBlank() &&
            supabaseAnonKey.isNotBlank() &&
            !supabaseUrl.contains("TU-PROYECTO") &&
            !supabaseAnonKey.contains("TU_CLAVE_ANON")

    val client: SupabaseClient? by lazy {
        if (!isConfigured) {
            null
        } else {
            createSupabaseClient(
                supabaseUrl = supabaseUrl.trim(),
                supabaseKey = supabaseAnonKey.trim(),
            ) {
                httpEngine = OkHttp.create()
                install(Auth)
                install(Postgrest)
                install(Realtime)
            }
        }
    }

    fun requireClient(): SupabaseClient =
        client ?: throw SupabaseNotConfiguredException(
            "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties para conectar con el servidor.",
        )
}

class SupabaseNotConfiguredException(message: String) : IllegalStateException(message)
