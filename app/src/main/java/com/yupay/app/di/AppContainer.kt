package com.yupay.app.di

import android.content.Context

/**
 * Manual dependency container for YupayApp (no Hilt/Koin/Dagger).
 *
 * Concrete repository implementations (provisional InMemory* in Phases 2–4,
 * Supabase* in Phase 5) will be wired here without changing presentation layers.
 */
class AppContainer(
    val appContext: Context,
)
