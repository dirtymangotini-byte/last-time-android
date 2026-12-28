package com.mangotini.lasttime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(name = "update_prefs")

/** Tiny preferences store for the once-a-day update check and dismissed update. */
class UpdatePrefs(context: Context) {
    private val store = context.applicationContext.updateDataStore

    val lastCheckDay: Flow<Long?> = store.data.map { it[LAST_CHECK_DAY] }
    val dismissedUpdate: Flow<String?> = store.data.map { it[DISMISSED_UPDATE] }

    suspend fun setLastCheckDay(day: Long) {
        store.edit { it[LAST_CHECK_DAY] = day }
    }

    suspend fun setDismissedUpdate(key: String) {
        store.edit { it[DISMISSED_UPDATE] = key }
    }

    suspend fun clearDismissedUpdate() {
        store.edit { it.remove(DISMISSED_UPDATE) }
    }

    private companion object {
        val LAST_CHECK_DAY = longPreferencesKey("last_check_day")
        val DISMISSED_UPDATE = stringPreferencesKey("dismissed_update")
    }
}
