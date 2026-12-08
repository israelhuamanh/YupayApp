package com.yupay.app.domain.model

import java.time.Instant

/**
 * Operational worker profile selected by the user to tag price updates and orders.
 * Represents a declared operational identity, not personal authentication.
 */
data class Worker(
    val id: String,
    val displayName: String,
    val createdAt: Instant,
)
