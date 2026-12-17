package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SyncMetadataState
import com.example.data.SyncSourceType
import com.example.sync.LocalSyncServer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudyTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatSyncTimestamp(millis: Long): String {
    if (millis <= 0L) return "Belum pernah sinkron"
    val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
    return fmt.format(Date(millis))
}

@Composable
fun SyncOverviewBanner(
    syncMetadata: SyncMetadataState,
    isSyncing: Boolean = false,
    onOpenSyncDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = StudyTheme.colors
    val (bg, accent, fg) = when (syncMetadata.lastSyncSource) {
        SyncSourceType.ONLINE_CLOUD -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        SyncSourceType.LOCAL_SERVER -> Triple(
            semantic.successContainer,
            semantic.successAccent,
            semantic.onSuccessContainer
        )
        SyncSourceType.ADMIN_LOCAL -> Triple(
            semantic.marigoldContainer,
            semantic.marigoldAccent,
            semantic.onMarigoldContainer
        )
        SyncSourceType.NONE -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = bg.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isSyncing, onClick = onOpenSyncDialog)
            .testTag("home_sync_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = when (syncMetadata.lastSyncSource) {
                        SyncSourceType.LOCAL_SERVER -> Icons.Rounded.Lan
                        SyncSourceType.ONLINE_CLOUD -> Icons.Rounded.CloudDone
                        else -> Icons.Rounded.Sync
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = if (syncMetadata.lastSyncSource == SyncSourceType.NONE) {
                            "Sinkronisasi Materi, Soal & NIS"
                        } else {
                            "${syncMetadata.lastSyncSource.label} • Rev ${syncMetadata.lastSyncRevision}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isSyncing -> "Menyinkronkan data secara otomatis..."
                            syncMetadata.lastSyncAtMillis > 0L -> "Terakhir: ${formatSyncTimestamp(syncMetadata.lastSyncAtMillis)}"
                            else -> "Ketuk Sinkron untuk memperbarui data otomatis"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = fg.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenSyncDialog,
                enabled = !isSyncing,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("home_sync_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isSyncing) "Proses..." else "Sinkron",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun StudentSyncCard(
    syncMetadata: SyncMetadataState,
    isSyncing: Boolean = false,
    syncStatusMessage: String? = null,
    onOpenSyncDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudSync,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sinkronisasi & Penyimpanan ROM HP",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Perbarui materi, bank soal, dan gambar sesuai tingkat kelas langsung ke memori HP (tanpa login Google).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Sumber terakhir: ${syncMetadata.lastSyncSource.label}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Revisi: ${syncMetadata.lastSyncRevision} • ${formatSyncTimestamp(syncMetadata.lastSyncAtMillis)}",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                onClick = onOpenSyncDialog,
                enabled = !isSyncing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("progres_sync_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSyncing) "Menyinkronkan..." else "Sinkronkan Sekarang",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentSyncDialog(
    syncMetadata: SyncMetadataState,
    isSyncing: Boolean,
    statusMessage: String?,
    onDismiss: () -> Unit,
    onSyncOnline: () -> Unit,
    onSyncLocalServer: (String) -> Unit
) {
    val context = LocalContext.current
    val discoveredServers by remember(context) {
        LocalSyncServer.discoverLocalServers(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    var serverUrl by remember(syncMetadata.localServerUrl) {
        mutableStateOf(syncMetadata.localServerUrl)
    }

    AlertDialog(
        onDismissRequest = { if (!isSyncing) onDismiss() },
        icon = { Icon(Icons.Rounded.Sync, contentDescription = null) },
        title = { Text("Sinkronisasi Materi & Soal") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Pilih jalur sinkronisasi untuk menerima pembaruan materi, soal, pengaturan ujian, dan NIS Siswa Aktif dari Admin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Online Cloud Sync Section
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "1. Sinkron Online (Google Drive Admin)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Mengunduh pembaruan materi, soal, dan gambar sesuai tingkat kelas langsung ke memori HP tanpa login Google.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onSyncOnline,
                            enabled = !isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_sync_cloud_button")
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ambil Pembaruan Online")
                        }
                    }
                }

                HorizontalDivider()

                // Offline Local LAN Server Section
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lan,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "2. Server Lokal Offline (Wi-Fi / Hotspot)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Hubungkan HP ke Wi-Fi atau Hotspot yang sama dengan HP Admin / Server Sekolah (tanpa kuota internet).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (discoveredServers.isNotEmpty()) {
                            Text(
                                text = "Server Lokal Terdeteksi Otomatis:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                discoveredServers.forEach { srv ->
                                    AssistChip(
                                        onClick = { serverUrl = srv.url },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text("${srv.host}:${srv.port}") }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("IP / Alamat Server Lokal") },
                            placeholder = { Text("192.168.43.1:8765") },
                            singleLine = true,
                            enabled = !isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_local_server_url_input")
                        )

                        Button(
                            onClick = { onSyncLocalServer(serverUrl) },
                            enabled = !isSyncing && serverUrl.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_sync_local_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Sinkronkan dari Server Lokal")
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (syncMetadata.lastSyncAtMillis > 0L) {
                    Text(
                        text = "Status terakhir: ${syncMetadata.lastSyncSource.label} • Rev ${syncMetadata.lastSyncRevision} (${formatSyncTimestamp(syncMetadata.lastSyncAtMillis)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isSyncing) {
                Text("Tutup")
            }
        }
    )
}
