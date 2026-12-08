package com.yupay.app.domain.model

/**
 * Structured outcome for optimistic-concurrency product updates.
 */
sealed interface ProductUpdateResult {
    data class Updated(val product: Product) : ProductUpdateResult
    data class Conflict(val currentProduct: Product) : ProductUpdateResult
    data object NotFound : ProductUpdateResult
}

/**
 * Shared synchronization and connectivity state surfaced across screens.
 */
sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data object Offline : SyncStatus
    data class Error(val message: String) : SyncStatus
}
