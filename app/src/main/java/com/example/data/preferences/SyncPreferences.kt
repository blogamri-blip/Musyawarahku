package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.syncDataStore: DataStore<Preferences> by preferencesDataStore(name = "sync_prefs")

data class SyncSettingsState(
    val isDriveConnected: Boolean = false,
    val connectedEmail: String? = null,
    val driveFolderId: String? = null,
    val autoSyncEnabled: Boolean = true,
    val lastSyncTimeMs: Long? = null,
    val lastSyncMessage: String? = null,
    val needsReauth: Boolean = false
)

class SyncPreferences(private val context: Context) {
    private object Keys {
        val IS_DRIVE_CONNECTED = booleanPreferencesKey("is_drive_connected")
        val CONNECTED_EMAIL = stringPreferencesKey("connected_email")
        val DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val LAST_SYNC_TIME_MS = longPreferencesKey("last_sync_time_ms")
        val LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_message")
        val NEEDS_REAUTH = booleanPreferencesKey("needs_reauth")
    }

    val syncSettingsFlow: Flow<SyncSettingsState> = context.syncDataStore.data.map { prefs ->
        SyncSettingsState(
            isDriveConnected = prefs[Keys.IS_DRIVE_CONNECTED] ?: false,
            connectedEmail = prefs[Keys.CONNECTED_EMAIL],
            driveFolderId = prefs[Keys.DRIVE_FOLDER_ID],
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            lastSyncTimeMs = prefs[Keys.LAST_SYNC_TIME_MS],
            lastSyncMessage = prefs[Keys.LAST_SYNC_MESSAGE],
            needsReauth = prefs[Keys.NEEDS_REAUTH] ?: false
        )
    }

    suspend fun getSnapshot(): SyncSettingsState = syncSettingsFlow.first()

    suspend fun setDriveConnected(email: String?, folderId: String? = null) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.IS_DRIVE_CONNECTED] = true
            prefs[Keys.NEEDS_REAUTH] = false
            if (!email.isNullOrBlank()) {
                prefs[Keys.CONNECTED_EMAIL] = email
            }
            if (!folderId.isNullOrBlank()) {
                prefs[Keys.DRIVE_FOLDER_ID] = folderId
            }
        }
    }

    suspend fun setDriveFolderId(folderId: String) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.DRIVE_FOLDER_ID] = folderId
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.AUTO_SYNC_ENABLED] = enabled
        }
    }

    suspend fun recordSyncStatus(
        message: String,
        timestampMs: Long? = null,
        needsReauth: Boolean = false
    ) {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_MESSAGE] = message
            prefs[Keys.NEEDS_REAUTH] = needsReauth
            if (timestampMs != null) {
                prefs[Keys.LAST_SYNC_TIME_MS] = timestampMs
            }
        }
    }

    suspend fun disconnectDrive() {
        context.syncDataStore.edit { prefs ->
            prefs[Keys.IS_DRIVE_CONNECTED] = false
            prefs.remove(Keys.CONNECTED_EMAIL)
            prefs.remove(Keys.DRIVE_FOLDER_ID)
            prefs[Keys.NEEDS_REAUTH] = false
            prefs[Keys.LAST_SYNC_MESSAGE] = "Akun Google Drive diputuskan"
        }
    }
}
