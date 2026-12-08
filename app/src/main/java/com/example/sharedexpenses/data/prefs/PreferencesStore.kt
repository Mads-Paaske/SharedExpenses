package com.example.sharedexpenses.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** F03: "On - all group activity", "Mentions only", "Off". */
enum class NotificationLevel { ALL, MENTIONS, OFF }

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Small key-value storage for the notification setting. (Who is logged in is remembered by Firebase Auth.) */
class PreferencesStore(private val context: Context) {
    private val notificationKey = stringPreferencesKey("notification_level")

    val notificationLevel: Flow<NotificationLevel> = context.dataStore.data.map { prefs ->
        prefs[notificationKey]?.let { NotificationLevel.valueOf(it) } ?: NotificationLevel.ALL
    }

    suspend fun setNotificationLevel(level: NotificationLevel) {
        context.dataStore.edit { it[notificationKey] = level.name }
    }
}
