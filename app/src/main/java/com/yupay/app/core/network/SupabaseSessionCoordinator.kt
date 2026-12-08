package com.yupay.app.core.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface SessionState {
    data object Uninitialized : SessionState
    data object NotConfigured : SessionState
    data object Authenticating : SessionState
    data class Authenticated(val userId: String) : SessionState
    data class Failed(val message: String) : SessionState
}

/**
 * Abstraction over Supabase anonymous authentication so session initialization
 * can be verified deterministically in JVM unit tests.
 */
interface AnonymousAuthGateway {
    suspend fun awaitInitialSessionLoaded()
    fun currentSessionUserId(): String?
    suspend fun signInAnonymously()
}

/**
 * Serializes anonymous authentication startup so concurrent repositories/ViewModels
 * never trigger duplicate `signInAnonymously()` calls.
 */
class SupabaseSessionCoordinator(
    private val isConfigured: Boolean,
    private val authGateway: AnonymousAuthGateway?,
) {
    private val mutex = Mutex()

    private val _sessionState = MutableStateFlow<SessionState>(
        if (isConfigured) SessionState.Uninitialized else SessionState.NotConfigured,
    )
    val sessionState: StateFlow<SessionState> = _sessionState.asStateFlow()

    suspend fun ensureAuthenticated(): Result<String> {
        val gateway = authGateway
        if (!isConfigured || gateway == null) {
            _sessionState.value = SessionState.NotConfigured
            return Result.failure(
                SupabaseNotConfiguredException(
                    "Configura SUPABASE_URL y SUPABASE_ANON_KEY en local.properties.",
                ),
            )
        }

        val currentState = _sessionState.value
        if (currentState is SessionState.Authenticated) {
            val activeUserId = gateway.currentSessionUserId()
            if (activeUserId != null) {
                return Result.success(activeUserId)
            }
        }

        return mutex.withLock {
            runCatching {
                _sessionState.value = SessionState.Authenticating
                gateway.awaitInitialSessionLoaded()

                val existingUserId = gateway.currentSessionUserId()
                val userId = if (existingUserId != null) {
                    existingUserId
                } else {
                    gateway.signInAnonymously()
                    gateway.currentSessionUserId()
                        ?: throw IllegalStateException("No se pudo iniciar la sesión anónima.")
                }

                _sessionState.value = SessionState.Authenticated(userId)
                userId
            }.onFailure { error ->
                _sessionState.value = SessionState.Failed(
                    SupabaseErrorMapper.toUserMessage(error, fallback = "No se pudo conectar la sesión."),
                )
            }
        }
    }
}
