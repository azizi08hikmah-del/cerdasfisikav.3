package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class SyncSourceType(val label: String) {
    NONE("Belum Sinkron"),
    ONLINE_CLOUD("Cloud Online"),
    LOCAL_SERVER("Server Lokal (Offline)"),
    ADMIN_LOCAL("Perubahan Lokal Admin");

    companion object {
        fun fromName(raw: String?): SyncSourceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class SyncMetadataState(
    val localServerUrl: String = "",
    val driveBundleUrl: String = "",
    val driveBundleFileId: String = "",
    val lastSyncAtMillis: Long = 0L,
    val lastSyncSource: SyncSourceType = SyncSourceType.NONE,
    val lastSyncRevision: Long = 0L,
    val lastServerLabel: String = "",
    val offlineModeEnabled: Boolean = false,
    val clientDeviceId: String = "",
    val lastClientUploadAtMillis: Long = 0L
)

private val Context.syncDataStore: DataStore<Preferences> by preferencesDataStore(name = "sync_prefs")

class SyncPreferencesRepository(private val context: Context) {
    private val keyServerUrl = stringPreferencesKey("local_server_url")
    private val keyDriveBundleUrl = stringPreferencesKey("drive_bundle_url")
    private val keyDriveBundleFileId = stringPreferencesKey("drive_bundle_file_id")
    private val keyLastSyncAt = longPreferencesKey("last_sync_at")
    private val keyLastSource = stringPreferencesKey("last_sync_source")
    private val keyLastRevision = longPreferencesKey("last_sync_revision")
    private val keyServerLabel = stringPreferencesKey("last_server_label")
    private val keyOfflineMode = booleanPreferencesKey("offline_mode_enabled")
    private val keyAdminPwdHash = stringPreferencesKey("cached_admin_pwd_hash")
    private val keyNisUlanganAttempts = stringPreferencesKey("nis_ulangan_attempts_map")
    private val keyClientDeviceId = stringPreferencesKey("client_device_id")
    private val keyLastClientUploadAt = longPreferencesKey("last_client_upload_at")

    val syncMetadata: Flow<SyncMetadataState> = context.syncDataStore.data.map { prefs ->
        SyncMetadataState(
            localServerUrl = prefs[keyServerUrl].orEmpty(),
            driveBundleUrl = prefs[keyDriveBundleUrl].orEmpty(),
            driveBundleFileId = prefs[keyDriveBundleFileId].orEmpty(),
            lastSyncAtMillis = prefs[keyLastSyncAt] ?: 0L,
            lastSyncSource = SyncSourceType.fromName(prefs[keyLastSource]),
            lastSyncRevision = prefs[keyLastRevision] ?: 0L,
            lastServerLabel = prefs[keyServerLabel].orEmpty(),
            offlineModeEnabled = prefs[keyOfflineMode] ?: false,
            clientDeviceId = prefs[keyClientDeviceId].orEmpty(),
            lastClientUploadAtMillis = prefs[keyLastClientUploadAt] ?: 0L
        )
    }

    val cachedAdminPasswordHash: Flow<String?> = context.syncDataStore.data.map { prefs ->
        prefs[keyAdminPwdHash]?.takeIf { it.isNotBlank() }
    }

    val nisUlanganAttempts: Flow<Map<String, Int>> = context.syncDataStore.data.map { prefs ->
        decodeAttemptMap(prefs[keyNisUlanganAttempts])
    }

    suspend fun getOrCreateClientDeviceId(): String {
        var resolved = ""
        context.syncDataStore.edit { prefs ->
            val existing = prefs[keyClientDeviceId].orEmpty().trim()
            if (existing.matches(Regex("^dev_[A-Za-z0-9]{8,32}$"))) {
                resolved = existing
            } else {
                val generated = "dev_" + java.util.UUID.randomUUID().toString()
                    .replace("-", "")
                    .take(16)
                prefs[keyClientDeviceId] = generated
                resolved = generated
            }
        }
        return resolved
    }

    suspend fun recordClientUpload(uploadedAtMillis: Long = System.currentTimeMillis()) {
        context.syncDataStore.edit { prefs ->
            prefs[keyLastClientUploadAt] = uploadedAtMillis
        }
    }

    suspend fun incrementUlanganAttempt(nis: String, packageKey: String) {
        val cleanNis = nis.trim().uppercase()
        val cleanPkg = packageKey.trim()
        if (cleanNis.isEmpty() || cleanPkg.isEmpty()) return
        val mapKey = AccessPolicy.nisAttemptMapKey(cleanNis, cleanPkg)
        context.syncDataStore.edit { prefs ->
            val current = decodeAttemptMap(prefs[keyNisUlanganAttempts]).toMutableMap()
            current[mapKey] = (current[mapKey] ?: 0) + 1
            prefs[keyNisUlanganAttempts] = encodeAttemptMap(current)
        }
    }

    private fun decodeAttemptMap(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, Int>()
        raw.lineSequence().forEach { line ->
            val eq = line.indexOf('=')
            if (eq > 0) {
                val decodedKey = runCatching {
                    java.net.URLDecoder.decode(line.substring(0, eq).trim(), "UTF-8")
                }.getOrDefault(line.substring(0, eq).trim())
                val count = line.substring(eq + 1).trim().toIntOrNull()
                if (decodedKey.isNotEmpty() && count != null && count >= 0) {
                    result[decodedKey] = count
                }
            }
        }
        return result
    }

    private fun encodeAttemptMap(map: Map<String, Int>): String =
        map.entries.joinToString("\n") { (k, v) ->
            "${java.net.URLEncoder.encode(k, "UTF-8")}=$v"
        }

    suspend fun saveCachedAdminPasswordHash(hash: String) {
        context.syncDataStore.edit { prefs ->
            prefs[keyAdminPwdHash] = hash.trim()
        }
    }

    suspend fun saveLocalServerUrl(url: String) {
        context.syncDataStore.edit { prefs ->
            prefs[keyServerUrl] = url.trim()
        }
    }

    suspend fun saveDriveBundleInfo(url: String, fileId: String = "") {
        context.syncDataStore.edit { prefs ->
            prefs[keyDriveBundleUrl] = url.trim()
            if (fileId.isNotBlank()) {
                prefs[keyDriveBundleFileId] = fileId.trim()
            }
        }
    }

    suspend fun recordSync(
        source: SyncSourceType,
        revision: Long,
        serverLabel: String = "",
        syncedAtMillis: Long = System.currentTimeMillis()
    ) {
        context.syncDataStore.edit { prefs ->
            prefs[keyLastSource] = source.name
            prefs[keyLastRevision] = revision
            prefs[keyLastSyncAt] = syncedAtMillis
            if (serverLabel.isNotBlank()) {
                prefs[keyServerLabel] = serverLabel.take(80)
            }
        }
    }

    suspend fun setOfflineModeEnabled(enabled: Boolean) {
        context.syncDataStore.edit { prefs ->
            prefs[keyOfflineMode] = enabled
        }
    }
}
