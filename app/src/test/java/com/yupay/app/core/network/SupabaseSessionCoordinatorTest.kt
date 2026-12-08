package com.yupay.app.core.network

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseSessionCoordinatorTest {

    @Test
    fun `unconfigured provider returns NotConfigured and fails gracefully`() = runTest {
        val coordinator = SupabaseSessionCoordinator(
            isConfigured = false,
            authGateway = null,
        )

        assertEquals(SessionState.NotConfigured, coordinator.sessionState.value)

        val result = coordinator.ensureAuthenticated()
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SupabaseNotConfiguredException)
        assertEquals(SessionState.NotConfigured, coordinator.sessionState.value)
    }

    @Test
    fun `reuses existing session without calling signInAnonymously`() = runTest {
        val signInCount = AtomicInteger(0)
        val gateway = object : AnonymousAuthGateway {
            override suspend fun awaitInitialSessionLoaded() = Unit
            override fun currentSessionUserId(): String = "existing-anon-uid"
            override suspend fun signInAnonymously() {
                signInCount.incrementAndGet()
            }
        }
        val coordinator = SupabaseSessionCoordinator(isConfigured = true, authGateway = gateway)

        val result = coordinator.ensureAuthenticated()

        assertTrue(result.isSuccess)
        assertEquals("existing-anon-uid", result.getOrNull())
        assertEquals(0, signInCount.get())
        assertEquals(SessionState.Authenticated("existing-anon-uid"), coordinator.sessionState.value)
    }

    @Test
    fun `concurrent ensureAuthenticated calls invoke signInAnonymously only once`() = runTest {
        val signInCount = AtomicInteger(0)
        var userId: String? = null
        val gateway = object : AnonymousAuthGateway {
            override suspend fun awaitInitialSessionLoaded() = Unit
            override fun currentSessionUserId(): String? = userId
            override suspend fun signInAnonymously() {
                delay(20)
                signInCount.incrementAndGet()
                userId = "anon-uid-123"
            }
        }
        val coordinator = SupabaseSessionCoordinator(isConfigured = true, authGateway = gateway)

        val results = (1..5).map {
            async { coordinator.ensureAuthenticated() }
        }.awaitAll()

        assertEquals(1, signInCount.get())
        results.forEach { result ->
            assertTrue(result.isSuccess)
            assertEquals("anon-uid-123", result.getOrNull())
        }
        assertEquals(SessionState.Authenticated("anon-uid-123"), coordinator.sessionState.value)
    }

    @Test
    fun `signInAnonymously failure transitions state to Failed with clean message`() = runTest {
        val gateway = object : AnonymousAuthGateway {
            override suspend fun awaitInitialSessionLoaded() = Unit
            override fun currentSessionUserId(): String? = null
            override suspend fun signInAnonymously() {
                throw java.net.UnknownHostException("supabase.co")
            }
        }
        val coordinator = SupabaseSessionCoordinator(isConfigured = true, authGateway = gateway)

        val result = coordinator.ensureAuthenticated()

        assertTrue(result.isFailure)
        val state = coordinator.sessionState.value
        assertTrue(state is SessionState.Failed)
        assertTrue((state as SessionState.Failed).message.contains("Sin conexión", ignoreCase = true))
    }
}
