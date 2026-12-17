package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ClientSyncSettings
import com.example.data.SyncMetadataState
import com.example.sync.DriveAuthOutcome
import com.example.sync.GoogleDriveMediaManager
import com.example.sync.LocalServerStatus
import com.example.sync.LocalSyncServer
import com.example.ui.components.formatSyncTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudyTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSyncTab(
    syncSettings: ClientSyncSettings,
    localServerStatus: LocalServerStatus,
    syncMetadata: SyncMetadataState,
    pendingUploadCount: Int,
    pendingProfilePhotoCount: Int = 0,
    isSyncing: Boolean,
    syncStatusMessage: String?,
    adminGoogleEmail: String = "",
    onAdminGoogleSignIn: () -> Unit = {},
    onAdminGoogleSignOut: () -> Unit = {},
    onPublishToAdminDrive: (accessToken: String, accountEmail: String) -> Unit = { _, _ -> },
    onUploadPendingPhotosToDrive: (accessToken: String) -> Unit = {},
    onSaveSyncSettings: (ClientSyncSettings) -> Unit,
    onSyncCloud: () -> Unit,
    onToggleLocalServer: (Boolean) -> Unit,
    onRefreshLanIps: () -> Unit,
    onPushToLocalServer: (String) -> Unit,
    onPullFromLocalServer: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = StudyTheme.colors
    var enableOnlineSync by remember(syncSettings) { mutableStateOf(syncSettings.enableOnlineSync) }
    var enableOfflineLocalSync by remember(syncSettings) { mutableStateOf(syncSettings.enableOfflineLocalSync) }
    var defaultLocalServerUrl by remember(syncSettings) { mutableStateOf(syncSettings.defaultLocalServerUrl) }
    var driveBundleUrl by remember(syncSettings.driveBundleUrl, syncMetadata.driveBundleUrl) {
        mutableStateOf(syncSettings.driveBundleUrl.ifBlank { syncMetadata.driveBundleUrl })
    }
    var remoteServerUrl by remember(syncMetadata.localServerUrl) {
        mutableStateOf(syncMetadata.localServerUrl)
    }
    var isAuthorizingDrive by remember { mutableStateOf(false) }
    var pendingDriveAction by remember { mutableStateOf("BUNDLE") }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val activity = GoogleDriveMediaManager.findActivity(context)
        if (result.resultCode != Activity.RESULT_OK || activity == null) {
            isAuthorizingDrive = false
            onNotify("Izin akses Google Drive Admin dibatalkan.")
            return@rememberLauncherForActivityResult
        }
        val tokenRes = GoogleDriveMediaManager.extractTokenFromConsentResult(activity, result.data)
        isAuthorizingDrive = false
        tokenRes.onSuccess { token ->
            if (pendingDriveAction == "PHOTOS") {
                onUploadPendingPhotosToDrive(token)
            } else {
                onPublishToAdminDrive(
                    token,
                    adminGoogleEmail.ifBlank { GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL }
                )
            }
        }.onFailure { err ->
            onNotify(err.message ?: "Gagal memperoleh token Google Drive.")
        }
    }

    val discoveredServers by remember(context) {
        LocalSyncServer.discoverLocalServers(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // 0A. Admin-Only Google Account & Drive Repository Card
        item {
            val isDefaultAdminAccount = adminGoogleEmail.equals(
                GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL,
                ignoreCase = true
            )
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.testTag("admin_drive_account_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderShared,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Drive Admin (${GoogleDriveMediaManager.ROOT_FOLDER_NAME})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Default akun: ${GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = "Hanya Admin yang menghubungkan akun Google. Gambar materi ke '${GoogleDriveMediaManager.ROOT_FOLDER_NAME}/materi', gambar soal ke '${GoogleDriveMediaManager.ROOT_FOLDER_NAME}/soal', dan foto profil tiap siswa otomatis ke '${GoogleDriveMediaManager.ROOT_FOLDER_NAME}/foto profil' dengan nama <nis>_<nama siswa>.jpg.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = when {
                            isDefaultAdminAccount -> semantic.successContainer
                            adminGoogleEmail.isNotBlank() -> semantic.marigoldContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = when {
                                    isDefaultAdminAccount -> semantic.onSuccessContainer
                                    adminGoogleEmail.isNotBlank() -> semantic.onMarigoldContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (adminGoogleEmail.isNotBlank()) {
                                        "Akun Google Admin: $adminGoogleEmail"
                                    } else {
                                        "Belum terhubung ke akun Google"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isDefaultAdminAccount -> semantic.onSuccessContainer
                                        adminGoogleEmail.isNotBlank() -> semantic.onMarigoldContainer
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Text(
                                    text = when {
                                        isDefaultAdminAccount -> "Sesuai akun default Admin (${GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL})."
                                        adminGoogleEmail.isNotBlank() -> "Disarankan memakai ${GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL} agar semua file terpusat di Drive utama."
                                        else -> "Hubungkan dengan ${GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL} untuk mengunggah gambar & paket sinkron."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        isDefaultAdminAccount -> semantic.onSuccessContainer.copy(alpha = 0.9f)
                                        adminGoogleEmail.isNotBlank() -> semantic.onMarigoldContainer.copy(alpha = 0.9f)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAdminGoogleSignIn,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_google_signin_button")
                        ) {
                            Text(
                                text = if (adminGoogleEmail.isBlank()) "Hubungkan Akun Google" else "Ganti Akun Google",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (adminGoogleEmail.isNotBlank()) {
                            OutlinedButton(
                                onClick = onAdminGoogleSignOut,
                                modifier = Modifier.testTag("admin_google_signout_button")
                            ) {
                                Text("Putuskan")
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val activity = GoogleDriveMediaManager.findActivity(context)
                            if (activity == null) {
                                onNotify("Activity tidak tersedia untuk meminta izin Google Drive.")
                                return@Button
                            }
                            pendingDriveAction = "BUNDLE"
                            isAuthorizingDrive = true
                            scope.launch {
                                when (val auth = GoogleDriveMediaManager.requestDriveAuthorization(activity)) {
                                    is DriveAuthOutcome.Authorized -> {
                                        isAuthorizingDrive = false
                                        onPublishToAdminDrive(
                                            auth.accessToken,
                                            adminGoogleEmail.ifBlank { GoogleDriveMediaManager.ADMIN_DEFAULT_EMAIL }
                                        )
                                    }
                                    is DriveAuthOutcome.NeedsResolution -> {
                                        driveAuthLauncher.launch(
                                            IntentSenderRequest.Builder(auth.intentSender).build()
                                        )
                                    }
                                    is DriveAuthOutcome.Failed -> {
                                        isAuthorizingDrive = false
                                        onNotify(auth.message)
                                    }
                                }
                            }
                        },
                        enabled = !isSyncing && !isAuthorizingDrive,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_drive_bundle_button")
                    ) {
                        if (isSyncing || isAuthorizingDrive) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Publikasikan Paket Sinkron ke Drive Admin")
                    }

                    if (pendingProfilePhotoCount > 0) {
                        OutlinedButton(
                            onClick = {
                                val activity = GoogleDriveMediaManager.findActivity(context)
                                if (activity == null) {
                                    onNotify("Activity tidak tersedia untuk meminta izin Google Drive.")
                                    return@OutlinedButton
                                }
                                pendingDriveAction = "PHOTOS"
                                isAuthorizingDrive = true
                                scope.launch {
                                    when (val auth = GoogleDriveMediaManager.requestDriveAuthorization(activity)) {
                                        is DriveAuthOutcome.Authorized -> {
                                            isAuthorizingDrive = false
                                            onUploadPendingPhotosToDrive(auth.accessToken)
                                        }
                                        is DriveAuthOutcome.NeedsResolution -> {
                                            driveAuthLauncher.launch(
                                                IntentSenderRequest.Builder(auth.intentSender).build()
                                            )
                                        }
                                        is DriveAuthOutcome.Failed -> {
                                            isAuthorizingDrive = false
                                            onNotify(auth.message)
                                        }
                                    }
                                }
                            },
                            enabled = !isSyncing && !isAuthorizingDrive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_sync_tab_upload_photos_button")
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unggah $pendingProfilePhotoCount Foto Profil ke Drive (foto profil)")
                        }
                    }

                    if (driveBundleUrl.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(
                                        text = "Link Paket Sinkron (${GoogleDriveMediaManager.SYNC_BUNDLE_FILE_NAME}):",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = driveBundleUrl,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Drive Sync Bundle URL", driveBundleUrl))
                                        onNotify("Link paket sinkron Drive disalin.")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Salin Link Paket Drive",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 0B. Client Auto-Sync Policy (Admin -> Client)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Pengaturan Sinkron Client (Siswa)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Siswa cukup menekan tombol Sinkron tanpa login Google. Data & gambar (sesuai tingkat kelas) disimpan di ROM HP: dimulai dari Online (Drive Admin), lalu Server Lokal Offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = if (!enableOnlineSync && !enableOfflineLocalSync) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val orderText = when {
                            enableOnlineSync && enableOfflineLocalSync -> "Urutan otomatis client: 1) Online (Drive Admin / Cloud) → 2) Offline Server Lokal"
                            enableOnlineSync -> "Urutan otomatis client: Hanya Online (Drive Admin / Cloud)"
                            enableOfflineLocalSync -> "Urutan otomatis client: Hanya Offline Server Lokal"
                            else -> "Peringatan: Kedua jalur nonaktif, siswa tidak dapat sinkron."
                        }
                        Text(
                            text = orderText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!enableOnlineSync && !enableOfflineLocalSync) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("1. Sinkron Online (Drive Admin / Cloud)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Diprioritaskan pertama saat siswa terhubung ke internet (mengambil paket dari Google Drive Admin).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enableOnlineSync,
                            onCheckedChange = { enableOnlineSync = it },
                            modifier = Modifier.testTag("admin_client_online_sync_switch")
                        )
                    }

                    if (enableOnlineSync) {
                        OutlinedTextField(
                            value = driveBundleUrl,
                            onValueChange = { driveBundleUrl = it },
                            label = { Text("URL Paket Sinkron Google Drive Admin") },
                            placeholder = { Text("Terisi otomatis setelah Publikasikan ke Drive Admin") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_client_drive_bundle_url_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("2. Sinkron Offline (Server Lokal)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Cadangan otomatis lewat Wi-Fi/Hotspot jika jalur Online tidak tersedia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enableOfflineLocalSync,
                            onCheckedChange = { enableOfflineLocalSync = it },
                            modifier = Modifier.testTag("admin_client_offline_sync_switch")
                        )
                    }

                    if (enableOfflineLocalSync) {
                        if (localServerStatus.isRunning && localServerStatus.urls.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                localServerStatus.urls.forEach { url ->
                                    AssistChip(
                                        onClick = { defaultLocalServerUrl = url },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("Gunakan IP HP Ini: $url") }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = defaultLocalServerUrl,
                            onValueChange = { defaultLocalServerUrl = it },
                            label = { Text("Alamat Server Lokal Default (Opsional)") },
                            placeholder = { Text("Kosongkan untuk deteksi otomatis (192.168.43.1:8765)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_default_client_server_url_input")
                        )
                    }

                    Button(
                        onClick = {
                            onSaveSyncSettings(
                                ClientSyncSettings(
                                    enableOnlineSync = enableOnlineSync,
                                    enableOfflineLocalSync = enableOfflineLocalSync,
                                    defaultLocalServerUrl = defaultLocalServerUrl,
                                    driveBundleUrl = driveBundleUrl
                                ).normalized()
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_sync_settings_button")
                    ) {
                        Text("Simpan Pengaturan Sinkron Client")
                    }
                }
            }
        }

        // 1. Sync Status Overview & Online Cloud Sync
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Sinkronisasi Cloud Online", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Unggah perubahan Admin lokal ke Cloud Firebase agar siswa dengan koneksi internet dapat menerima materi, soal, pengaturan, dan NIS terbaru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = if (pendingUploadCount > 0) semantic.marigoldContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (pendingUploadCount > 0) {
                                    "$pendingUploadCount perubahan lokal menunggu sinkron Cloud"
                                } else {
                                    "Semua perubahan lokal sudah siap & tercatat"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (pendingUploadCount > 0) semantic.onMarigoldContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Sumber: ${syncMetadata.lastSyncSource.label} • Revisi ${syncMetadata.lastSyncRevision} (${formatSyncTimestamp(syncMetadata.lastSyncAtMillis)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pendingUploadCount > 0) semantic.onMarigoldContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!syncStatusMessage.isNullOrBlank()) {
                        Text(
                            text = syncStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onSyncCloud,
                        enabled = !isSyncing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_sync_cloud_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Sinkronkan Perubahan ke Cloud")
                    }
                }
            }
        }

        // 2. Host Local Sync Server on This Admin Device (Offline Hotspot/Wi-Fi)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Router,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text("Server Lokal Offline (Wi-Fi / Hotspot)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Jadikan HP Admin sebagai Server Lokal agar siswa di Wi-Fi/Hotspot yang sama bisa sinkron tanpa internet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = localServerStatus.isRunning,
                            onCheckedChange = onToggleLocalServer,
                            modifier = Modifier.testTag("admin_local_server_switch")
                        )
                    }

                    if (localServerStatus.isRunning) {
                        Surface(
                            color = semantic.successContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Server Lokal Aktif • Port ${localServerStatus.port}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.onSuccessContainer
                                    )
                                    IconButton(
                                        onClick = onRefreshLanIps,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Segarkan IP LAN",
                                            tint = semantic.onSuccessContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (localServerStatus.urls.isEmpty()) {
                                    Text(
                                        text = "Aktifkan Wi-Fi atau Hotspot Seluler pada HP ini lalu tekan segarkan untuk melihat alamat IP lokal.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.onSuccessContainer
                                    )
                                } else {
                                    localServerStatus.urls.forEach { url ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = url,
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = semantic.onSuccessContainer
                                            )
                                            IconButton(
                                                onClick = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Server Lokal URL", url))
                                                    onNotify("Alamat server disalin: $url")
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Salin URL Server Lokal",
                                                    tint = semantic.onSuccessContainer,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "Permintaan sinkronisasi siswa dilayani: ${localServerStatus.servedRequests}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.onSuccessContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    localServerStatus.lastError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // 3. Push/Pull to External Local Server (School LAN Server or Another Admin Device)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lan,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text("Hubungkan ke Server Lokal Eksternal", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Kirim seluruh perubahan Admin ke Server Lokal sekolah/perangkat lain, atau tarik data terbaru dari server lokal tersebut.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (discoveredServers.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            discoveredServers.forEach { srv ->
                                AssistChip(
                                    onClick = { remoteServerUrl = srv.url },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("${srv.host}:${srv.port}") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = remoteServerUrl,
                        onValueChange = { remoteServerUrl = it },
                        label = { Text("Alamat IP / URL Server Lokal Tujuan") },
                        placeholder = { Text("192.168.1.10:8765") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_remote_server_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPushToLocalServer(remoteServerUrl) },
                            enabled = !isSyncing && remoteServerUrl.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_push_local_server_button")
                        ) {
                            Text("Kirim Data Admin")
                        }
                        OutlinedButton(
                            onClick = { onPullFromLocalServer(remoteServerUrl) },
                            enabled = !isSyncing && remoteServerUrl.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_pull_local_server_button")
                        ) {
                            Text("Ambil dari Server")
                        }
                    }
                }
            }
        }
    }
}
