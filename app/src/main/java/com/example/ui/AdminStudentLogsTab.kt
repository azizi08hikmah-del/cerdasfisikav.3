package com.example.ui

import android.app.Activity
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.ClientStudentReportDoc
import com.example.data.ExamCheatLogDoc
import com.example.data.StudentAccessMode
import com.example.data.StudentActivityLogDoc
import com.example.data.StudentPresenceDoc
import com.example.sync.DriveAuthOutcome
import com.example.sync.GoogleDriveMediaManager
import com.example.ui.components.FullscreenZoomImageDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudyTheme
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ClientReportGroupKey(val code: String, val label: String) {
    KELAS_X("X", "Kelas X"),
    KELAS_XI("XI", "Kelas XI"),
    KELAS_XII("XII", "Kelas XII"),
    TAMU("TAMU", "Mode Tamu / Umum")
}

fun groupAndSortClientReports(
    reports: List<ClientStudentReportDoc>,
    groupFilter: ClientReportGroupKey? = null,
    searchQuery: String = ""
): Map<ClientReportGroupKey, List<ClientStudentReportDoc>> {
    val q = searchQuery.trim().lowercase()
    val filtered = reports.filter { doc ->
        val key = when {
            doc.role != StudentAccessMode.SISWA_AKTIF.firestoreValue -> ClientReportGroupKey.TAMU
            doc.classLevel.equals("XI", ignoreCase = true) -> ClientReportGroupKey.KELAS_XI
            doc.classLevel.equals("XII", ignoreCase = true) -> ClientReportGroupKey.KELAS_XII
            else -> ClientReportGroupKey.KELAS_X
        }
        val matchesGroup = groupFilter == null || key == groupFilter
        val matchesQuery = q.isEmpty() ||
            doc.fullName.lowercase().contains(q) ||
            doc.nis.lowercase().contains(q) ||
            doc.classRoom.lowercase().contains(q) ||
            doc.email.lowercase().contains(q) ||
            doc.photoFileName.lowercase().contains(q) ||
            doc.lastActivityTitle.lowercase().contains(q)
        matchesGroup && matchesQuery
    }

    val grouped = linkedMapOf<ClientReportGroupKey, List<ClientStudentReportDoc>>()
    ClientReportGroupKey.entries.forEach { group ->
        val itemsForGroup = filtered.filter { doc ->
            val docGroup = when {
                doc.role != StudentAccessMode.SISWA_AKTIF.firestoreValue -> ClientReportGroupKey.TAMU
                doc.classLevel.equals("XI", ignoreCase = true) -> ClientReportGroupKey.KELAS_XI
                doc.classLevel.equals("XII", ignoreCase = true) -> ClientReportGroupKey.KELAS_XII
                else -> ClientReportGroupKey.KELAS_X
            }
            docGroup == group
        }.sortedWith(
            compareBy<ClientStudentReportDoc>(
                { it.classRoom.lowercase() },
                { it.fullName.lowercase() },
                { -it.updatedAtMillis }
            )
        )
        if (itemsForGroup.isNotEmpty()) {
            grouped[group] = itemsForGroup
        }
    }
    return grouped
}

@Composable
fun AdminStudentLogsTab(
    presencesState: UiState<List<StudentPresenceDoc>>,
    activityLogsState: UiState<List<StudentActivityLogDoc>>,
    cheatLogsState: UiState<List<ExamCheatLogDoc>>,
    clientReportsState: UiState<List<ClientStudentReportDoc>> = UiState.Success(emptyList()),
    pendingPhotoUploadCount: Int = 0,
    isUploadingDrivePhotos: Boolean = false,
    onUploadPendingPhotosToDrive: (accessToken: String) -> Unit = {},
    onDeleteClientReport: (String) -> Unit = {},
    onDeleteActivityLog: (String) -> Unit,
    onClearActivityLogs: () -> Unit,
    onDeleteCheatLog: (String) -> Unit,
    onClearCheatLogs: () -> Unit,
    onNotify: (String) -> Unit = {}
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0: Data Siswa Tertata, 1: Aktivitas Live, 2: Kecurangan
    var zoomPhotoUri by remember { mutableStateOf<String?>(null) }
    var showClearActivityDialog by remember { mutableStateOf(false) }
    var showClearCheatDialog by remember { mutableStateOf(false) }

    val presences = (presencesState as? UiState.Success)?.data.orEmpty()
    val cheatLogs = (cheatLogsState as? UiState.Success)?.data.orEmpty()
    val clientReports = (clientReportsState as? UiState.Success)?.data.orEmpty()

    if (!zoomPhotoUri.isNullOrBlank()) {
        val candidates = remember(zoomPhotoUri) {
            GoogleDriveMediaManager.buildImageCandidateUrls(zoomPhotoUri!!)
        }
        if (candidates.isNotEmpty()) {
            FullscreenZoomImageDialog(
                imageCandidates = candidates,
                title = "Pratinjau Foto Profil Siswa",
                onDismiss = { zoomPhotoUri = null }
            )
        }
    }

    if (showClearActivityDialog) {
        AlertDialog(
            onDismissRequest = { showClearActivityDialog = false },
            icon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Bersihkan Log Aktivitas?") },
            text = { Text("Semua riwayat aktivitas dan perubahan profil siswa akan dihapus dari daftar log admin.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearActivityDialog = false
                        onClearActivityLogs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus Semua") }
            },
            dismissButton = {
                TextButton(onClick = { showClearActivityDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showClearCheatDialog) {
        AlertDialog(
            onDismissRequest = { showClearCheatDialog = false },
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Bersihkan Log Kecurangan?") },
            text = { Text("Semua catatan pelanggaran ulangan yang tampil di tab ini akan dihapus permanen.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCheatDialog = false
                        onClearCheatLogs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus Semua") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCheatDialog = false }) { Text("Batal") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Segmented switch strictly separating Organized Client Data, Live Activity Logs, and Exam Cheat Logs
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth().testTag("admin_logs_section_switcher")
                ) {
                    SegmentedButton(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("admin_logs_reports_segment")
                    ) {
                        Text(
                            text = if (clientReports.isNotEmpty()) "Siswa (${clientReports.size})" else "Data Siswa",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SegmentedButton(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("admin_logs_activity_segment")
                    ) {
                        val activeNow = presences.count { it.status == "ULANGAN_AKTIF" || it.status == "ONLINE" || it.status == "LATIHAN" }
                        Text(
                            text = if (activeNow > 0) "Live ($activeNow)" else "Aktivitas",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    SegmentedButton(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                            activeContentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("admin_logs_cheat_segment")
                    ) {
                        Text(
                            text = if (cheatLogs.isNotEmpty()) "Curang (${cheatLogs.size})" else "Curang",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            0 -> OrganizedClientReportsView(
                clientReportsState = clientReportsState,
                pendingPhotoUploadCount = pendingPhotoUploadCount,
                isUploadingDrivePhotos = isUploadingDrivePhotos,
                onUploadPendingPhotosToDrive = onUploadPendingPhotosToDrive,
                onPreviewPhoto = { zoomPhotoUri = it },
                onDeleteClientReport = onDeleteClientReport,
                onNotify = onNotify
            )
            1 -> StudentActivityAndPresenceView(
                presencesState = presencesState,
                activityLogsState = activityLogsState,
                onPreviewPhoto = { zoomPhotoUri = it },
                onDeleteActivityLog = onDeleteActivityLog,
                onRequestClearAll = { showClearActivityDialog = true }
            )
            else -> SeparatedExamCheatLogsView(
                cheatLogsState = cheatLogsState,
                onDeleteCheatLog = onDeleteCheatLog,
                onRequestClearAll = { showClearCheatDialog = true }
            )
        }
    }
}

@Composable
private fun OrganizedClientReportsView(
    clientReportsState: UiState<List<ClientStudentReportDoc>>,
    pendingPhotoUploadCount: Int,
    isUploadingDrivePhotos: Boolean,
    onUploadPendingPhotosToDrive: (accessToken: String) -> Unit,
    onPreviewPhoto: (String) -> Unit,
    onDeleteClientReport: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = StudyTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<ClientReportGroupKey?>(null) }
    var isAuthorizingDrive by remember { mutableStateOf(false) }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val activity = GoogleDriveMediaManager.findActivity(context)
        if (result.resultCode != Activity.RESULT_OK || activity == null) {
            isAuthorizingDrive = false
            onNotify("Izin Google Drive Admin dibatalkan.")
            return@rememberLauncherForActivityResult
        }
        val tokenRes = GoogleDriveMediaManager.extractTokenFromConsentResult(activity, result.data)
        isAuthorizingDrive = false
        tokenRes.onSuccess { token ->
            onUploadPendingPhotosToDrive(token)
        }.onFailure { err ->
            onNotify(err.message ?: "Gagal memperoleh izin Google Drive Admin.")
        }
    }

    val reports = (clientReportsState as? UiState.Success)?.data.orEmpty()
    val activeStudentsCount = remember(reports) {
        reports.count { it.role == StudentAccessMode.SISWA_AKTIF.firestoreValue }
    }
    val uploadedPhotoCount = remember(reports) {
        reports.count { it.photoDriveStatus == "UPLOADED" && it.photoDriveUrl.isNotBlank() }
    }
    val groupedReports = remember(reports, selectedGroup, searchQuery) {
        groupAndSortClientReports(
            reports = reports,
            groupFilter = selectedGroup,
            searchQuery = searchQuery
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_client_reports_list")
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogKpiCard(
                    label = "Total Terdata",
                    value = reports.size.toString(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
                LogKpiCard(
                    label = "Siswa Aktif",
                    value = activeStudentsCount.toString(),
                    containerColor = semantic.successContainer,
                    contentColor = semantic.onSuccessContainer,
                    modifier = Modifier.weight(1f)
                )
                LogKpiCard(
                    label = "Foto di Drive",
                    value = uploadedPhotoCount.toString(),
                    containerColor = if (pendingPhotoUploadCount > 0) semantic.marigoldContainer else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (pendingPhotoUploadCount > 0) semantic.onMarigoldContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (pendingPhotoUploadCount > 0) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = semantic.marigoldContainer.copy(alpha = 0.85f)),
                    border = BorderStroke(1.dp, semantic.marigoldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("admin_pending_drive_photos_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = semantic.onMarigoldContainer
                            )
                            Text(
                                text = "$pendingPhotoUploadCount Foto Profil Menunggu Upload ke Drive Admin",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onMarigoldContainer
                            )
                        }
                        Text(
                            text = "Foto profil dari HP siswa akan disimpan otomatis ke folder Google Drive '${GoogleDriveMediaManager.ROOT_FOLDER_NAME}/foto profil' dengan format nama <nis>_<nama siswa>.jpg.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onMarigoldContainer.copy(alpha = 0.9f)
                        )
                        Button(
                            onClick = {
                                val activity = GoogleDriveMediaManager.findActivity(context)
                                if (activity == null) {
                                    onNotify("Activity tidak tersedia untuk meminta izin Drive.")
                                    return@Button
                                }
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
                            enabled = !isAuthorizingDrive && !isUploadingDrivePhotos,
                            modifier = Modifier.fillMaxWidth().testTag("admin_upload_pending_photos_button")
                        ) {
                            if (isAuthorizingDrive || isUploadingDrivePhotos) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text("Unggah Foto Profil ke Drive Admin")
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Cari nama siswa, NIS, kelas, email, atau nama berkas foto") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_reports_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedGroup == null,
                        onClick = { selectedGroup = null },
                        label = { Text("Semua (${reports.size})", maxLines = 1) }
                    )
                }
                items(ClientReportGroupKey.entries) { grp ->
                    FilterChip(
                        selected = selectedGroup == grp,
                        onClick = { selectedGroup = if (selectedGroup == grp) null else grp },
                        label = { Text(grp.label, maxLines = 1) }
                    )
                }
            }
        }

        when (clientReportsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            is UiState.Error -> item {
                ErrorBannerCard(message = clientReportsState.message)
            }
            is UiState.Success -> {
                if (groupedReports.isEmpty()) {
                    item {
                        EmptyLogCard(
                            title = "Belum ada data siswa yang tersinkron dari client",
                            subtitle = "Setiap siswa yang belajar, mengerjakan kuis/ulangan, menulis catatan, atau mengubah foto profil dari HP mana pun otomatis tertata per kelas di sini saat online."
                        )
                    }
                } else {
                    groupedReports.forEach { (group, groupItems) ->
                        item(key = "header_${group.code}") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "${groupItems.size} siswa",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        items(groupItems, key = { "report_${it.reportId.ifBlank { it.id }}" }) { report ->
                            ClientStudentReportCard(
                                report = report,
                                onPreviewPhoto = { photoUrl ->
                                    if (photoUrl.isNotBlank()) {
                                        onPreviewPhoto(photoUrl)
                                    } else if (report.pendingPhotoBase64.isNotBlank()) {
                                        val cachedUri = writeBase64PreviewFile(
                                            context = context,
                                            reportId = report.reportId.ifBlank { report.id },
                                            base64Data = report.pendingPhotoBase64
                                        )
                                        if (cachedUri != null) {
                                            onPreviewPhoto(cachedUri)
                                        }
                                    }
                                },
                                onDelete = {
                                    val targetId = report.reportId.ifBlank { report.id }
                                    if (targetId.isNotBlank()) onDeleteClientReport(targetId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientStudentReportCard(
    report: ClientStudentReportDoc,
    onPreviewPhoto: (String) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = StudyTheme.colors
    var expandedScores by remember { mutableStateOf(false) }
    val displayPhoto = report.resolvedDisplayPhoto()
    val resolvedFileName = report.photoFileName.ifBlank {
        if (displayPhoto.isNotBlank() || report.pendingPhotoBase64.isNotBlank()) {
            GoogleDriveMediaManager.buildStudentProfilePhotoFileName(report.nis, report.fullName, "jpg")
        } else ""
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().testTag("client_report_card_${report.reportId}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                StudentAvatarThumbnail(
                    photoUri = displayPhoto,
                    base64Fallback = report.pendingPhotoBase64,
                    displayName = report.fullName,
                    sizeDp = 52,
                    onClick = { onPreviewPhoto(displayPhoto) }
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = report.fullName.ifBlank { "Siswa" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = listOfNotNull(
                        report.nis.takeIf { it.isNotBlank() }?.let { "NIS $it" } ?: "Mode Tamu",
                        report.classRoom.takeIf { it.isNotBlank() } ?: report.classLevel.takeIf { it.isNotBlank() }?.let { "Kelas $it" },
                        report.email.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus laporan ${report.fullName}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Drive Photo Status Badge
            if (resolvedFileName.isNotBlank()) {
                val (badgeColor, contentColor, statusLabel, badgeIcon) = when {
                    report.photoDriveStatus == "UPLOADED" && report.photoDriveUrl.isNotBlank() -> listOf(
                        semantic.successContainer,
                        semantic.onSuccessContainer,
                        "Drive foto profil: $resolvedFileName",
                        Icons.Rounded.CloudDone
                    )
                    report.hasPendingDrivePhotoUpload() -> listOf(
                        semantic.marigoldContainer,
                        semantic.onMarigoldContainer,
                        "Siap ke Drive foto profil: $resolvedFileName",
                        Icons.Rounded.CloudUpload
                    )
                    else -> listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant,
                        "Foto lokal: $resolvedFileName",
                        Icons.Rounded.PhotoCamera
                    )
                }
                Surface(
                    color = badgeColor as Color,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon as ImageVector,
                            contentDescription = null,
                            tint = contentColor as Color,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = statusLabel as String,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Metrics strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ReportMetricPill(label = "XP", value = report.totalXp.toString())
                    ReportMetricPill(label = "Modul", value = report.completedModulesCount.toString())
                    ReportMetricPill(label = "Catatan", value = report.notesCount.toString())
                    ReportMetricPill(label = "Kuis", value = "${report.bestQuizScore}pt")
                    ReportMetricPill(label = "Rata Nilai", value = "${report.avgExamScore}%")
                }
            }

            if (report.assessmentSummaries.isNotEmpty()) {
                val visibleSummaries = if (expandedScores) {
                    report.assessmentSummaries
                } else {
                    report.assessmentSummaries.take(2)
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Evaluasi Terbaru (${report.assessmentCount}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    visibleSummaries.forEach { summaryLine ->
                        Text(
                            text = "• $summaryLine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (report.assessmentSummaries.size > 2) {
                        TextButton(
                            onClick = { expandedScores = !expandedScores },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (expandedScores) "Tampilkan ringkas" else "Lihat semua (${report.assessmentSummaries.size})",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.lastActivityTitle.ifBlank { "Sinkronisasi perangkat" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = formatMillisId(report.updatedAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReportMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StudentActivityAndPresenceView(
    presencesState: UiState<List<StudentPresenceDoc>>,
    activityLogsState: UiState<List<StudentActivityLogDoc>>,
    onPreviewPhoto: (String) -> Unit,
    onDeleteActivityLog: (String) -> Unit,
    onRequestClearAll: () -> Unit
) {
    val semantic = StudyTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(ActivityLogFilter.ALL) }

    val presences = (presencesState as? UiState.Success)?.data.orEmpty()
    val logs = (activityLogsState as? UiState.Success)?.data.orEmpty()

    val inExamCount = remember(presences) { presences.count { it.status == "ULANGAN_AKTIF" } }
    val loggedInCount = remember(presences) { presences.count { it.status != "OFFLINE" } }
    val profileChangeCount = remember(logs) {
        logs.count { it.eventType in setOf("GANTI_FOTO", "GANTI_EMAIL", "GANTI_PROFIL") }
    }

    val filteredPresences = remember(presences, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        presences.filter { p ->
            val matchesFilter = when (selectedFilter) {
                ActivityLogFilter.ALL -> true
                ActivityLogFilter.ULANGAN_AKTIF -> p.status == "ULANGAN_AKTIF"
                ActivityLogFilter.LOGIN -> p.status != "OFFLINE"
                ActivityLogFilter.PROFIL_FOTO -> p.lastEventType in setOf("GANTI_FOTO", "GANTI_EMAIL", "GANTI_PROFIL")
                ActivityLogFilter.SELESAI_BELAJAR -> p.status in setOf("LATIHAN", "QUIZ") ||
                    p.lastEventType in setOf("KUIS_KARTU", "SELESAI_MATERI", "SELESAI_LATIHAN", "SELESAI_ULANGAN")
            }
            val matchesQuery = q.isEmpty() ||
                p.fullName.lowercase().contains(q) ||
                p.displayName.lowercase().contains(q) ||
                p.nis.lowercase().contains(q) ||
                p.classRoom.lowercase().contains(q) ||
                p.email.lowercase().contains(q) ||
                p.activeActivityTitle.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val filteredLogs = remember(logs, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        logs.filter { log ->
            val matchesFilter = when (selectedFilter) {
                ActivityLogFilter.ALL -> true
                ActivityLogFilter.ULANGAN_AKTIF -> log.eventType in setOf("MULAI_ULANGAN", "SELESAI_ULANGAN", "KELUAR_ULANGAN_PASSWORD")
                ActivityLogFilter.LOGIN -> log.eventType in setOf("LOGIN_GOOGLE", "AKTIVASI_NIS", "MODE_TAMU", "LOGOUT")
                ActivityLogFilter.PROFIL_FOTO -> log.eventType in setOf("GANTI_FOTO", "GANTI_EMAIL", "GANTI_PROFIL")
                ActivityLogFilter.SELESAI_BELAJAR -> log.eventType in setOf("KUIS_KARTU", "SELESAI_MATERI", "MULAI_LATIHAN", "SELESAI_LATIHAN")
            }
            val matchesQuery = q.isEmpty() ||
                log.studentName.lowercase().contains(q) ||
                log.nis.lowercase().contains(q) ||
                log.classRoom.lowercase().contains(q) ||
                log.email.lowercase().contains(q) ||
                log.title.lowercase().contains(q) ||
                log.description.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_activity_logs_list")
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogKpiCard(
                    label = "Sedang Ulangan",
                    value = inExamCount.toString(),
                    containerColor = if (inExamCount > 0) semantic.marigoldContainer else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (inExamCount > 0) semantic.onMarigoldContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                LogKpiCard(
                    label = "Sudah Login",
                    value = loggedInCount.toString(),
                    containerColor = semantic.successContainer,
                    contentColor = semantic.onSuccessContainer,
                    modifier = Modifier.weight(1f)
                )
                LogKpiCard(
                    label = "Ganti Foto/Profil",
                    value = profileChangeCount.toString(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Cari nama siswa, NIS, kelas, email, atau aktivitas") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_activity_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ActivityLogFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, maxLines = 1) }
                    )
                }
            }
        }

        // Section A: Live Student Presence
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status Siswa Terkini (${filteredPresences.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Real-time",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        when (presencesState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            is UiState.Error -> item {
                ErrorBannerCard(message = presencesState.message)
            }
            is UiState.Success -> {
                if (filteredPresences.isEmpty()) {
                    item {
                        EmptyLogCard(
                            title = "Belum ada status siswa aktif",
                            subtitle = "Siswa yang login Google, mengaktifkan NIS, mengerjakan ulangan, atau mengganti foto profil akan tampil langsung di sini."
                        )
                    }
                } else {
                    items(filteredPresences, key = { "presence_${it.id.ifBlank { it.userId }}" }) { presence ->
                        StudentPresenceCard(
                            presence = presence,
                            onPreviewPhoto = onPreviewPhoto
                        )
                    }
                }
            }
        }

        // Section B: Chronological Activity & Profile Change Feed
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Riwayat Aktivitas & Foto Profil (${filteredLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = onRequestClearAll,
                        modifier = Modifier.testTag("admin_clear_activity_logs_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        when (activityLogsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            is UiState.Error -> item {
                ErrorBannerCard(message = activityLogsState.message)
            }
            is UiState.Success -> {
                if (filteredLogs.isEmpty()) {
                    item {
                        EmptyLogCard(
                            title = "Belum ada riwayat aktivitas",
                            subtitle = "Aktivitas login, aktivasi NIS, ubah foto profil/email, dan ulangan siswa akan tercatat otomatis di sini."
                        )
                    }
                } else {
                    items(filteredLogs, key = { "act_${it.id.ifBlank { "${it.userId}_${it.eventType}_${it.createdAt?.seconds ?: 0L}" }}" }) { log ->
                        StudentActivityLogCard(
                            log = log,
                            onPreviewPhoto = onPreviewPhoto,
                            onDelete = { if (log.id.isNotBlank()) onDeleteActivityLog(log.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeparatedExamCheatLogsView(
    cheatLogsState: UiState<List<ExamCheatLogDoc>>,
    onDeleteCheatLog: (String) -> Unit,
    onRequestClearAll: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(CheatLogFilter.ALL) }

    val cheatLogs = (cheatLogsState as? UiState.Success)?.data.orEmpty()
    val autoSubmittedCount = remember(cheatLogs) { cheatLogs.count { it.autoSubmitted } }

    val filteredCheats = remember(cheatLogs, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        cheatLogs.filter { item ->
            val matchesFilter = when (selectedFilter) {
                CheatLogFilter.ALL -> true
                CheatLogFilter.AUTO_SUBMIT -> item.autoSubmitted
                CheatLogFilter.PINDAH_APP -> item.violationType == "PINDAH_APP_TAB"
                CheatLogFilter.SPLIT_SCREEN -> item.violationType == "SPLIT_SCREEN"
                CheatLogFilter.LEPAS_SEMATAN -> item.violationType == "LEPAS_SEMATAN"
                CheatLogFilter.PASSWORD_SALAH -> item.violationType == "PASSWORD_KELUAR_SALAH"
            }
            val matchesQuery = q.isEmpty() ||
                item.studentName.lowercase().contains(q) ||
                item.nis.lowercase().contains(q) ||
                item.classRoom.lowercase().contains(q) ||
                item.examTitle.lowercase().contains(q) ||
                item.description.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().testTag("admin_cheat_logs_list")
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Log Khusus Kecurangan Ulangan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "Terpisah dari log aktivitas biasa. Mencatat siswa yang pindah tab/aplikasi, membuka split-screen, melepas sematan layar, salah password keluar, hingga selesai otomatis 3x pelanggaran.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogKpiCard(
                    label = "Total Pelanggaran",
                    value = cheatLogs.size.toString(),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
                LogKpiCard(
                    label = "Auto-Selesai (3x)",
                    value = autoSubmittedCount.toString(),
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Cari nama siswa, NIS, atau judul ulangan") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_cheat_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CheatLogFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label, maxLines = 1) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daftar Pelanggaran Ulangan (${filteredCheats.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (cheatLogs.isNotEmpty()) {
                    TextButton(
                        onClick = onRequestClearAll,
                        modifier = Modifier.testTag("admin_clear_cheat_logs_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        when (cheatLogsState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            is UiState.Error -> item {
                ErrorBannerCard(message = cheatLogsState.message)
            }
            is UiState.Success -> {
                if (filteredCheats.isEmpty()) {
                    item {
                        EmptyLogCard(
                            title = "Tidak ada pelanggaran kecurangan",
                            subtitle = "Pelaksanaan ulangan terpantau aman. Pelanggaran keluar aplikasi, split-screen, atau lepas sematan akan muncul terpisah di sini."
                        )
                    }
                } else {
                    items(filteredCheats, key = { "cheat_${it.id.ifBlank { "${it.userId}_${it.violationCount}_${it.createdAt?.seconds ?: 0L}" }}" }) { cheat ->
                        ExamCheatLogCard(
                            cheat = cheat,
                            onDelete = { if (cheat.id.isNotBlank()) onDeleteCheatLog(cheat.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentPresenceCard(
    presence: StudentPresenceDoc,
    onPreviewPhoto: (String) -> Unit
) {
    val semantic = StudyTheme.colors
    val displayTitle = presence.fullName.ifBlank { presence.displayName }.ifBlank { "Siswa" }
    val classText = buildString {
        if (presence.classLevel.isNotBlank()) append("Kelas ${presence.classLevel}")
        if (presence.classRoom.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(presence.classRoom)
        }
    }
    val (statusLabel, badgeBg, badgeFg) = when (presence.status) {
        "ULANGAN_AKTIF" -> Triple(
            "Sedang Ulangan",
            semantic.marigoldContainer,
            semantic.onMarigoldContainer
        )
        "LATIHAN" -> Triple(
            "Sedang Latihan",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        "OFFLINE" -> Triple(
            "Keluar Akun",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        else -> Triple(
            "Sudah Login",
            semantic.successContainer,
            semantic.onSuccessContainer
        )
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (presence.status == "ULANGAN_AKTIF") {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        } else {
            null
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            StudentAvatarThumbnail(
                photoUri = presence.photoUri,
                displayName = displayTitle,
                onClick = { if (presence.photoUri.isNotBlank()) onPreviewPhoto(presence.photoUri) }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )
                    Surface(color = badgeBg, shape = MaterialTheme.shapes.small) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                val subMeta = listOfNotNull(
                    presence.nis.takeIf { it.isNotBlank() }?.let { "NIS $it" },
                    classText.takeIf { it.isNotBlank() },
                    presence.email.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (subMeta.isNotBlank()) {
                    Text(
                        text = subMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (presence.activeActivityTitle.isNotBlank()) {
                    Text(
                        text = "Aktif: ${presence.activeActivityTitle}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (presence.lastEventDetail.isNotBlank()) {
                    Text(
                        text = presence.lastEventDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimestampId(presence.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (presence.cheatCount > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Pelanggaran: ${presence.cheatCount}x",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentActivityLogCard(
    log: StudentActivityLogDoc,
    onPreviewPhoto: (String) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = StudyTheme.colors
    val (icon, tint, bg) = activityEventVisuals(log.eventType, semantic)
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = bg,
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = log.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatTimestampId(log.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val identity = listOfNotNull(
                    log.studentName.takeIf { it.isNotBlank() },
                    log.nis.takeIf { it.isNotBlank() }?.let { "NIS $it" },
                    buildString {
                        if (log.classLevel.isNotBlank()) append("Kls ${log.classLevel}")
                        if (log.classRoom.isNotBlank()) append(" ${log.classRoom}")
                    }.trim().takeIf { it.isNotBlank() },
                    log.email.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (identity.isNotBlank()) {
                    Text(
                        text = identity,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (log.description.isNotBlank()) {
                    Text(
                        text = log.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (log.eventType in setOf("GANTI_FOTO", "GANTI_PROFIL") && log.photoUri.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudentAvatarThumbnail(
                            photoUri = log.photoUri,
                            displayName = log.studentName,
                            sizeDp = 42,
                            onClick = { onPreviewPhoto(log.photoUri) }
                        )
                        Text(
                            text = "Ketuk foto profil baru untuk memperbesar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            if (log.id.isNotBlank()) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Hapus log aktivitas",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExamCheatLogCard(
    cheat: ExamCheatLogDoc,
    onDelete: () -> Unit
) {
    val violationLabel = when (cheat.violationType) {
        "PINDAH_APP_TAB" -> "Keluar / Pindah App & Tab"
        "SPLIT_SCREEN" -> "Membuka Split-Screen"
        "LEPAS_SEMATAN" -> "Melepas Sematan Layar"
        "PASSWORD_KELUAR_SALAH" -> "Password Keluar Salah"
        "PAKSA_TUTUP_3X" -> "Paksa Keluar 3x"
        else -> cheat.violationType
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (cheat.autoSubmitted) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (cheat.autoSubmitted) 1.5.dp else 1.dp,
            color = MaterialTheme.colorScheme.error.copy(alpha = if (cheat.autoSubmitted) 0.7f else 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = violationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = if (cheat.autoSubmitted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = if (cheat.autoSubmitted) {
                                "${cheat.violationCount}/${cheat.maxViolations} • Auto-Selesai"
                            } else {
                                "Pelanggaran ${cheat.violationCount}/${cheat.maxViolations}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (cheat.autoSubmitted) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (cheat.id.isNotBlank()) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Hapus log kecurangan",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = cheat.studentName.ifBlank { "Siswa" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            val meta = listOfNotNull(
                cheat.nis.takeIf { it.isNotBlank() }?.let { "NIS $it" },
                buildString {
                    if (cheat.classLevel.isNotBlank()) append("Kelas ${cheat.classLevel}")
                    if (cheat.classRoom.isNotBlank()) append(" • ${cheat.classRoom}")
                }.trim().takeIf { it.isNotBlank() },
                cheat.email.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = "Ulangan: ${cheat.examTitle}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = cheat.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Waktu kejadian: ${formatTimestampId(cheat.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun StudentAvatarThumbnail(
    photoUri: String,
    displayName: String,
    base64Fallback: String = "",
    sizeDp: Int = 48,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val candidates = remember(photoUri) {
        if (photoUri.isBlank()) emptyList()
        else GoogleDriveMediaManager.buildImageCandidateUrls(photoUri, context)
    }
    var candidateIdx by remember(photoUri) { mutableIntStateOf(0) }
    val activeUrl = candidates.getOrNull(candidateIdx)
    val base64Bytes = remember(base64Fallback) {
        if (base64Fallback.isBlank()) null
        else runCatching { Base64.decode(base64Fallback, Base64.DEFAULT) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }
    val modelData: Any? = when {
        activeUrl != null && (!activeUrl.startsWith("file://", ignoreCase = true) || File(Uri.parse(activeUrl).path.orEmpty()).exists()) -> activeUrl
        base64Bytes != null -> base64Bytes
        else -> activeUrl
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .clickable(enabled = modelData != null, onClick = onClick)
    ) {
        if (modelData != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelData)
                    .crossfade(true)
                    .build(),
                contentDescription = "Foto profil $displayName",
                contentScale = ContentScale.Crop,
                onError = {
                    if (candidateIdx + 1 < candidates.size) {
                        candidateIdx += 1
                    }
                },
                loading = {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                },
                error = {
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = "Avatar $displayName",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size((sizeDp / 2).dp)
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = "Avatar default $displayName",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size((sizeDp / 2).dp)
                )
            }
        }
    }
}

private fun writeBase64PreviewFile(
    context: android.content.Context,
    reportId: String,
    base64Data: String
): String? = runCatching {
    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
    if (bytes.isEmpty()) return null
    val safeId = reportId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "preview" }
    val outFile = File(context.cacheDir, "admin_avatar_preview_$safeId.jpg")
    outFile.writeBytes(bytes)
    Uri.fromFile(outFile).toString()
}.getOrNull()

@Composable
private fun LogKpiCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyLogCard(title: String, subtitle: String) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorBannerCard(message: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@Composable
private fun activityEventVisuals(
    eventType: String,
    semantic: com.example.ui.theme.StudySemanticColors
): Triple<ImageVector, Color, Color> = when (eventType) {
    "LOGIN_GOOGLE" -> Triple(
        Icons.AutoMirrored.Rounded.Login,
        semantic.onSuccessContainer,
        semantic.successContainer
    )
    "LOGOUT" -> Triple(
        Icons.AutoMirrored.Rounded.Logout,
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.surfaceVariant
    )
    "AKTIVASI_NIS" -> Triple(
        Icons.Rounded.VerifiedUser,
        MaterialTheme.colorScheme.onPrimaryContainer,
        MaterialTheme.colorScheme.primaryContainer
    )
    "MODE_TAMU" -> Triple(
        Icons.Rounded.AccountCircle,
        MaterialTheme.colorScheme.onSecondaryContainer,
        MaterialTheme.colorScheme.secondaryContainer
    )
    "GANTI_FOTO" -> Triple(
        Icons.Rounded.PhotoCamera,
        MaterialTheme.colorScheme.onTertiaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer
    )
    "GANTI_EMAIL", "GANTI_PROFIL" -> Triple(
        Icons.Rounded.Badge,
        MaterialTheme.colorScheme.onPrimaryContainer,
        MaterialTheme.colorScheme.primaryContainer
    )
    "MULAI_ULANGAN" -> Triple(
        Icons.Rounded.Security,
        semantic.onMarigoldContainer,
        semantic.marigoldContainer
    )
    "SELESAI_ULANGAN", "KELUAR_ULANGAN_PASSWORD" -> Triple(
        Icons.Rounded.FactCheck,
        semantic.onSuccessContainer,
        semantic.successContainer
    )
    "KUIS_KARTU" -> Triple(
        Icons.Rounded.Quiz,
        MaterialTheme.colorScheme.onSecondaryContainer,
        MaterialTheme.colorScheme.secondaryContainer
    )
    "SELESAI_MATERI", "MULAI_LATIHAN", "SELESAI_LATIHAN" -> Triple(
        Icons.Rounded.School,
        MaterialTheme.colorScheme.onPrimaryContainer,
        MaterialTheme.colorScheme.primaryContainer
    )
    else -> Triple(
        Icons.Rounded.CheckCircle,
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.surfaceVariant
    )
}

private fun formatTimestampId(ts: Timestamp?): String {
    if (ts == null) return "Baru saja"
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.forLanguageTag("id-ID"))
    return fmt.format(ts.toDate())
}

private fun formatMillisId(millis: Long): String {
    if (millis <= 0L) return "Baru saja"
    val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID"))
    return fmt.format(Date(millis))
}

private enum class ActivityLogFilter(val label: String) {
    ALL("Semua"),
    ULANGAN_AKTIF("Sedang Ulangan"),
    LOGIN("Sudah Login"),
    PROFIL_FOTO("Ganti Foto / Profil"),
    SELESAI_BELAJAR("Kuis / Materi")
}

private enum class CheatLogFilter(val label: String) {
    ALL("Semua"),
    AUTO_SUBMIT("Auto-Selesai 3x"),
    PINDAH_APP("Pindah App/Tab"),
    SPLIT_SCREEN("Split-Screen"),
    LEPAS_SEMATAN("Lepas Sematan"),
    PASSWORD_SALAH("Password Salah")
}
