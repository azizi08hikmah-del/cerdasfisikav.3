package com.example.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AppThemePreference
import com.example.data.AssessmentAttempt
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.PhysicsMaterialDoc
import com.example.data.StudentSession
import com.example.data.StudyNote
import com.example.data.SyncMetadataState
import com.example.data.UserProgress
import com.example.sync.GoogleDriveMediaManager
import com.example.ui.components.AboutAppFullCard
import com.example.ui.components.CloudMediaUploadSection
import com.example.ui.components.FullscreenZoomImageDialog
import com.example.ui.components.StudentAccessStatusBanner
import com.example.ui.components.StudentSyncCard
import com.example.ui.components.ThemeSelectorCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudyTheme

@Composable
fun ProgresScreen(
    progressState: UiState<UserProgress>,
    assessmentsState: UiState<List<AssessmentAttempt>>,
    notesState: UiState<List<StudyNote>>,
    adminMaterials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    isAdmin: Boolean,
    studentSession: StudentSession,
    syncMetadata: SyncMetadataState,
    isSyncing: Boolean = false,
    syncStatusMessage: String? = null,
    isOnline: Boolean = false,
    pendingClientUploadCount: Int = 0,
    themePreference: AppThemePreference,
    onSelectTheme: (AppThemePreference) -> Unit,
    onOpenSyncDialog: () -> Unit,
    onRequestNisLogin: () -> Unit,
    onOpenAdminTab: () -> Unit,
    onRequestAdminUnlock: () -> Unit,
    onLockAdmin: () -> Unit,
    onSaveProfile: (email: String, photoUri: String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit = {},
    onDeleteNote: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = StudyTheme.colors
    val progress = (progressState as? UiState.Success)?.data
    val attempts = (assessmentsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val completedSet = progress?.completedModuleIds?.toSet().orEmpty()
    val allSubs = CurriculumCatalog.mergeSubChapters(adminMaterials, chapterTitleOverrides)

    val examAttempts = attempts.filter { it.mode != "QUIZ" }
    val avgScore = if (examAttempts.isEmpty()) 0 else examAttempts.map { it.score.toInt() }.average().toInt()
    val bestQuizPts = attempts.filter { it.mode == "QUIZ" }.maxOfOrNull { it.score } ?: 0L

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Progres Fisika Saya",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (studentSession.isActiveStudent) {
                            "${studentSession.fullName} • NIS ${studentSession.nis}"
                        } else {
                            progress?.displayName ?: "Siswa"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalIconButton(
                    onClick = onSignOut,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = stringResource(R.string.action_sign_out),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Student Access Mode Card (Tamu vs Siswa Aktif)
        item {
            StudentAccessStatusBanner(
                isAdmin = isAdmin,
                studentSession = studentSession,
                onRequestNisLogin = onRequestNisLogin,
                onLogout = onSignOut
            )
        }

        // Info Profil Siswa (Foto Profil & Email dapat diedit; NIS, Nama, Kelas, Jenis Kelamin terkunci)
        item {
            StudentProfileCard(
                studentSession = studentSession,
                progress = progress,
                onSaveProfile = onSaveProfile,
                onNotify = onNotify
            )
        }

        // Client Phone ROM Storage Info Card
        item {
            StudentRomStorageInfoCard(
                studentSession = studentSession,
                isOnline = isOnline,
                pendingClientUploadCount = pendingClientUploadCount
            )
        }

        // Sync Online / Local Offline Server Card
        item {
            StudentSyncCard(
                syncMetadata = syncMetadata,
                isSyncing = isSyncing,
                syncStatusMessage = syncStatusMessage,
                onOpenSyncDialog = onOpenSyncDialog
            )
        }

        // Light / Dark / System Theme Selector
        item {
            ThemeSelectorCard(
                themePreference = themePreference,
                onSelectTheme = onSelectTheme
            )
        }

        // Universal Admin Access Card (works from ANY account with password)
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (isAdmin) "Mode Admin / Guru Aktif" else "Akses Admin / Guru",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isAdmin) "Kelola soal, murid, materi, & password." else "Buka panel admin dari akun ini dengan password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isAdmin) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onOpenAdminTab,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("Buka", maxLines = 1, softWrap = false)
                            }
                            FilledTonalIconButton(
                                onClick = onLockAdmin,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Kunci Admin", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else {
                        Button(
                            onClick = onRequestAdminUnlock,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("progres_unlock_admin_button")
                        ) {
                            Text("Masuk Admin", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Stats Summary Cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(
                    label = "Total XP",
                    value = "${progress?.totalXp ?: 0L}",
                    containerColor = semantic.marigoldContainer,
                    contentColor = semantic.onMarigoldContainer,
                    iconTint = semantic.marigoldAccent,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Rekor Kuis",
                    value = "$bestQuizPts pt",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Rata Nilai",
                    value = "$avgScore%",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    iconTint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Class Mastery
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Ketuntasan Materi per Kelas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    ClassLevel.entries
                        .filter { com.example.data.AccessPolicy.canAccessClassLevel(it, isAdmin, studentSession) }
                        .forEach { level ->
                        val subs = allSubs.filter { it.classLevel == level }
                        val done = subs.count { it.id in completedSet }
                        val pct = if (subs.isEmpty()) 0f else done.toFloat() / subs.size
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Fisika ${level.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = "$done/${subs.size} sub bab",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth().height(7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Assessment History
        item {
            Text(
                text = "Riwayat Kuis, Latihan & Ulangan (${attempts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (attempts.isEmpty()) {
            item {
                Text(
                    text = "Belum ada riwayat evaluasi. Buka Kuis 30 Kartu atau Ulangan untuk melihat grafik skormu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(attempts, key = { it.id }) { attempt ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(attempt.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${attempt.mode} • ${attempt.correctCount}/${attempt.totalQuestions} benar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = if (attempt.passed) semantic.successContainer else semantic.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = if (attempt.mode == "QUIZ") "${attempt.score} pt" else "${attempt.score}%",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (attempt.passed) semantic.onSuccessContainer else semantic.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Notes History
        item {
            Text("Catatan Fisikaku (${notes.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (notes.isEmpty()) {
            item {
                Text(
                    text = "Catatan yang kamu tulis di halaman detail materi akan muncul di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(notes, key = { it.id }) { note ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(note.moduleTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(note.content, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus catatan", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // About App Card
        item {
            AboutAppFullCard()
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (label.contains("XP")) Icons.Rounded.Bolt else Icons.Rounded.School,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudentProfileCard(
    studentSession: StudentSession,
    progress: UserProgress?,
    onSaveProfile: (email: String, photoUri: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val savedEmail = studentSession.email
        .ifBlank { progress?.email.orEmpty() }
    val savedPhoto = studentSession.photoUri.ifBlank { progress?.photoUri.orEmpty() }

    var emailDraft by remember(savedEmail) { mutableStateOf(savedEmail) }
    var photoDraft by remember(savedPhoto) { mutableStateOf(savedPhoto) }
    var showZoomPhoto by remember { mutableStateOf(false) }

    val displayName = if (studentSession.isActiveStudent) {
        studentSession.fullName.ifBlank { progress?.displayName?.ifBlank { "Siswa Fisika" } ?: "Siswa Fisika" }
    } else {
        progress?.displayName?.ifBlank { "Siswa (Mode Tamu)" } ?: "Siswa (Mode Tamu)"
    }
    val nisValue = if (studentSession.isActiveStudent) {
        studentSession.nis.ifBlank { "-" }
    } else {
        "Belum masuk NIS (Mode Tamu)"
    }
    val classValue = if (studentSession.isActiveStudent) {
        val room = studentSession.classRoom.trim()
        when {
            room.isBlank() -> studentSession.classLevel.label
            room.contains(studentSession.classLevel.code, ignoreCase = true) -> room
            else -> "${studentSession.classLevel.label} • $room"
        }
    } else {
        "-"
    }
    val genderValue = when {
        !studentSession.isActiveStudent -> "-"
        studentSession.gender.equals("P", ignoreCase = true) -> "Perempuan"
        studentSession.gender.equals("L", ignoreCase = true) -> "Laki-laki"
        else -> "-"
    }

    val trimmedEmail = emailDraft.trim()
    val emailFormatValid = trimmedEmail.isEmpty() ||
        Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""").matches(trimmedEmail)
    val hasChanges = trimmedEmail != savedEmail.trim() || photoDraft.trim() != savedPhoto.trim()

    val photoCandidates = remember(photoDraft, context) {
        if (photoDraft.isBlank()) emptyList() else GoogleDriveMediaManager.buildImageCandidateUrls(photoDraft, context)
    }
    var candidateIdx by remember(photoDraft) { mutableIntStateOf(0) }

    if (showZoomPhoto && photoCandidates.isNotEmpty()) {
        FullscreenZoomImageDialog(
            imageCandidates = photoCandidates,
            initialIndex = candidateIdx,
            title = "Foto Profil • $displayName",
            onDismiss = { showZoomPhoto = false }
        )
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_profile_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Info Profil Siswa",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Identitas akademik terkunci",
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Data Terkunci",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Circular Profile Avatar + Identity Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .clickable(enabled = photoCandidates.isNotEmpty()) {
                            showZoomPhoto = true
                        }
                        .testTag("profile_avatar_preview")
                ) {
                    if (photoCandidates.isNotEmpty()) {
                        val activeUrl = photoCandidates.getOrElse(candidateIdx) { photoCandidates.first() }
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(activeUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = "Foto profil $displayName",
                            contentScale = ContentScale.Crop,
                            onError = {
                                if (candidateIdx + 1 < photoCandidates.size) {
                                    candidateIdx++
                                }
                            },
                            loading = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                }
                            },
                            error = {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = "Foto profil belum termuat",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(38.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Avatar profil default",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (photoCandidates.isNotEmpty()) {
                            val driveName = GoogleDriveMediaManager.buildStudentProfilePhotoFileName(
                                nis = studentSession.nis,
                                fullName = displayName
                            )
                            "Ketuk foto untuk memperbesar. Nama berkas Drive Admin: $driveName"
                        } else {
                            "Tambahkan foto profil dari galeri atau URL di bawah."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (photoDraft.isNotBlank()) {
                        TextButton(
                            onClick = {
                                photoDraft = ""
                                if (emailFormatValid) {
                                    onSaveProfile(trimmedEmail, "")
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("profile_photo_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus Foto", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Read-Only Student Identity Section (NIS, Nama, Kelas, Jenis Kelamin)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Identitas Siswa (Tidak dapat diedit)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ProfileReadOnlyRow(label = "NIS", value = nisValue, tag = "profile_readonly_nis")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ProfileReadOnlyRow(label = "Nama Lengkap", value = displayName, tag = "profile_readonly_name")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ProfileReadOnlyRow(label = "Kelas", value = classValue, tag = "profile_readonly_class")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ProfileReadOnlyRow(label = "Jenis Kelamin", value = genderValue, tag = "profile_readonly_gender")
                }
            }

            // Editable Foto Profil Input (lokal HP / URL, tanpa Drive siswa)
            CloudMediaUploadSection(
                mediaUri = photoDraft,
                onMediaUriChange = { newUri ->
                    photoDraft = newUri
                    if (emailFormatValid && (newUri.startsWith("file://") || newUri.startsWith("http"))) {
                        onSaveProfile(trimmedEmail, newUri)
                    }
                },
                isVideo = false,
                fieldLabel = "Foto Profil (Galeri HP / URL)",
                pickButtonLabel = "Pilih Foto",
                enableDriveUpload = false,
                onNotify = onNotify,
                testTagPrefix = "profile_photo",
                showImagePreview = false
            )

            // Editable Email Input
            OutlinedTextField(
                value = emailDraft,
                onValueChange = { emailDraft = it },
                label = { Text("Alamat Email") },
                placeholder = { Text("contoh: nama.siswa@sekolah.sch.id") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                singleLine = true,
                isError = !emailFormatValid,
                supportingText = if (!emailFormatValid) {
                    { Text("Masukkan format alamat email yang valid.") }
                } else {
                    { Text("Dapat diperbarui langsung oleh siswa.") }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_email_input")
            )

            Button(
                onClick = { onSaveProfile(trimmedEmail, photoDraft.trim()) },
                enabled = emailFormatValid && hasChanges,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_save_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (hasChanges) "Simpan Profil" else "Profil Tersimpan",
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun ProfileReadOnlyRow(
    label: String,
    value: String,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StudentRomStorageInfoCard(
    studentSession: StudentSession,
    isOnline: Boolean = false,
    pendingClientUploadCount: Int = 0
) {
    val activeClassText = if (studentSession.isActiveStudent) {
        "Hanya gambar & data ${studentSession.classLevel.label} yang diunduh ke ROM HP. Saat online, pembaruan Admin diunduh otomatis dan progres/nilai/foto profil dikirim ke Admin."
    } else {
        "Data belajar, XP, catatan, nilai, & foto profil disimpan di ROM HP tanpa login Google, dan otomatis diunggah ke Admin saat terhubung internet."
    }
    val statusBadge = when {
        pendingClientUploadCount > 0 && isOnline -> "Mengunggah $pendingClientUploadCount perubahan..."
        pendingClientUploadCount > 0 -> "$pendingClientUploadCount perubahan menunggu online"
        isOnline -> "Online • Sinkron & unggah otomatis aktif"
        else -> "Offline • Tersimpan di ROM HP"
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("progres_rom_storage_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Penyimpanan ROM Internal HP",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = activeClassText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
