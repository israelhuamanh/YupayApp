package com.yupay.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.workerPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yupay_worker_preferences",
)

data class SelectedWorkerPreference(
    val workerId: String,
    val workerName: String,
)

/**
 * Local persistence for the active declared worker selection.
 *
 * Stores ONLY [selected_worker_id] and [selected_worker_name].
 * Never stores passwords, auth tokens, auth.uid, or Supabase credentials.
 */
class WorkerPreferencesDataStore(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.workerPreferencesDataStore)

    fun observeSelectedWorker(): Flow<SelectedWorkerPreference?> =
        dataStore.data.map { preferences ->
            val id = preferences[KEY_SELECTED_WORKER_ID]
            val name = preferences[KEY_SELECTED_WORKER_NAME]
            if (id.isNullOrBlank() || name.isNullOrBlank()) {
                null
            } else {
                SelectedWorkerPreference(workerId = id, workerName = name)
            }
        }

    suspend fun saveSelectedWorker(workerId: String, workerName: String) {
        dataStore.edit { preferences ->
            preferences[KEY_SELECTED_WORKER_ID] = workerId
            preferences[KEY_SELECTED_WORKER_NAME] = workerName
        }
    }

    suspend fun clearSelectedWorker() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_SELECTED_WORKER_ID)
            preferences.remove(KEY_SELECTED_WORKER_NAME)
        }
    }

    companion object {
        val KEY_SELECTED_WORKER_ID = stringPreferencesKey("selected_worker_id")
        val KEY_SELECTED_WORKER_NAME = stringPreferencesKey("selected_worker_name")
    }
}
