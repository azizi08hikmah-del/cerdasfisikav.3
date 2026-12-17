package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ClassLevel
import com.example.data.ClassUlanganPolicy
import com.example.data.ClientStudentReportDoc
import com.example.data.ClientSyncSettings
import com.example.data.DifficultyLevel
import com.example.data.ExamCheatLogDoc
import com.example.data.ExamSecurityPolicy
import com.example.data.ParsedMaterialInput
import com.example.data.ParsedQuestionInput
import com.example.data.ParsedStudentInput
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.QuizExamConfig
import com.example.data.StudentActivityLogDoc
import com.example.data.StudentPresenceDoc
import com.example.data.StudentRecord
import com.example.data.SyncMetadataState
import com.example.sync.LocalServerStatus
import com.example.ui.components.AdminUlanganPolicyCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    config: QuizExamConfig,
    studentsState: UiState<List<StudentRecord>>,
    studentPresencesState: UiState<List<StudentPresenceDoc>> = UiState.Success(emptyList()),
    studentActivityLogsState: UiState<List<StudentActivityLogDoc>> = UiState.Success(emptyList()),
    examCheatLogsState: UiState<List<ExamCheatLogDoc>> = UiState.Success(emptyList()),
    clientReportsState: UiState<List<ClientStudentReportDoc>> = UiState.Success(emptyList()),
    adminMaterials: List<PhysicsMaterialDoc>,
    adminQuestions: List<PhysicsQuestionDoc>,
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
    onSaveClientSyncSettings: (ClientSyncSettings) -> Unit,
    onSyncCloud: () -> Unit,
    onToggleLocalServer: (Boolean) -> Unit,
    onRefreshLanIps: () -> Unit,
    onPushToLocalServer: (String) -> Unit,
    onPullFromLocalServer: (String) -> Unit,
    onSaveConfig: (
        ulanganCount: Int,
        latihanCount: Int,
        quizCardCount: Int,
        durationMinutes: Int,
        passingScore: Int,
        shuffleQuestions: Boolean,
        shuffleOptions: Boolean,
        showUlanganReview: Boolean
    ) -> Unit,
    onSaveUlanganPolicies: (Map<ClassLevel, ClassUlanganPolicy>) -> Unit,
    onAddStudent: (nis: String, fullName: String, gender: String, classLevel: ClassLevel, classRoom: String, email: String) -> Unit,
    onUpdateStudent: (studentId: String, nis: String, fullName: String, gender: String, classLevel: ClassLevel, classRoom: String, email: String) -> Unit,
    onAddStudentsBatch: (List<ParsedStudentInput>) -> Unit,
    onDeleteStudent: (String) -> Unit,
    onDeleteStudentsBatch: (List<String>) -> Unit = {},
    onAddMaterial: (
        classLevel: ClassLevel,
        chapterTitle: String,
        subChapterTitle: String,
        summary: String,
        contentBody: String,
        formula: String,
        imageUri: String,
        videoUri: String,
        simulationUrl: String,
        estimatedMinutes: Int
    ) -> Unit,
    onUpdateMaterial: (
        materialId: String,
        classLevel: ClassLevel,
        chapterTitle: String,
        subChapterTitle: String,
        summary: String,
        contentBody: String,
        formula: String,
        imageUri: String,
        videoUri: String,
        simulationUrl: String,
        estimatedMinutes: Int
    ) -> Unit,
    onAddMaterialsBatch: (List<ParsedMaterialInput>) -> Unit,
    onDeleteMaterial: (String) -> Unit,
    onUpdateBuiltInChapterTitle: (
        chapterId: String,
        newTitle: String,
        classLevel: ClassLevel,
        oldChapterTitle: String
    ) -> Unit,
    onRenameCustomChapter: (ClassLevel, String, String) -> Unit,
    onSaveSubChapterOrder: (ClassLevel, String, List<String>) -> Unit,
    onAddQuestion: (
        classLevel: ClassLevel,
        chapterId: String,
        subChapterId: String,
        questionType: QuestionType,
        difficultyLevel: DifficultyLevel,
        points: Int,
        prompt: String,
        options: List<String>,
        correctIndices: List<Int>,
        imageUri: String,
        hint: String,
        explanation: String
    ) -> Unit,
    onUpdateQuestion: (
        questionId: String,
        classLevel: ClassLevel,
        chapterId: String,
        subChapterId: String,
        questionType: QuestionType,
        difficultyLevel: DifficultyLevel,
        points: Int,
        prompt: String,
        options: List<String>,
        correctIndices: List<Int>,
        imageUri: String,
        hint: String,
        explanation: String
    ) -> Unit,
    onAddQuestionsBatch: (List<ParsedQuestionInput>) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onDeleteActivityLog: (String) -> Unit = {},
    onClearActivityLogs: () -> Unit = {},
    onDeleteCheatLog: (String) -> Unit = {},
    onClearCheatLogs: () -> Unit = {},
    onDeleteClientReport: (String) -> Unit = {},
    onUpdateAdminPassword: (String) -> Unit,
    onUpdateExamExitPassword: (String?) -> Unit,
    onLockAdmin: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Atur Soal", "Murid", "Materi", "Input Soal", "Daftar Soal", "Sinkron", "Log Siswa")

    Column(modifier = modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Panel Admin Fisika",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Manual, Copas & Upload File • Sinkron Cloud & Server Lokal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                OutlinedButton(
                    onClick = onLockAdmin,
                    modifier = Modifier.testTag("admin_lock_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Kunci Mode Admin", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kunci", maxLines = 1)
                }
            }
        }

    val mergedQuestionCount = remember(adminQuestions, config.chapterTitleOverrides) {
        QuestionBank.mergedQuestionDocs(adminQuestions, config.chapterTitleOverrides).size
    }
    val activeExamCount = remember(studentPresencesState) {
        (studentPresencesState as? UiState.Success)?.data?.count { it.status == "ULANGAN_AKTIF" } ?: 0
    }
    val cheatLogCount = remember(examCheatLogsState) {
        (examCheatLogsState as? UiState.Success)?.data?.size ?: 0
    }
    val clientReportsCount = remember(clientReportsState) {
        (clientReportsState as? UiState.Success)?.data?.size ?: 0
    }

    PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = {
                        val badgeLabel = when {
                            idx == 4 && mergedQuestionCount > 0 -> "$label ($mergedQuestionCount)"
                            idx == 5 && (pendingUploadCount > 0 || pendingProfilePhotoCount > 0 || localServerStatus.isRunning) -> "$label •"
                            idx == 6 && cheatLogCount > 0 -> "$label ($cheatLogCount)"
                            idx == 6 && clientReportsCount > 0 -> "$label ($clientReportsCount)"
                            idx == 6 && activeExamCount > 0 -> "$label •"
                            else -> label
                        }
                        Text(badgeLabel, maxLines = 1)
                    },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminConfigTab(
                config = config,
                studentsState = studentsState,
                onSaveConfig = onSaveConfig,
                onSaveUlanganPolicies = onSaveUlanganPolicies,
                onUpdateAdminPassword = onUpdateAdminPassword,
                onUpdateExamExitPassword = onUpdateExamExitPassword,
                onNotify = onNotify
            )
            1 -> AdminStudentsTab(
                studentsState = studentsState,
                onAddStudent = onAddStudent,
                onUpdateStudent = onUpdateStudent,
                onAddStudentsBatch = onAddStudentsBatch,
                onDeleteStudent = onDeleteStudent,
                onDeleteStudentsBatch = onDeleteStudentsBatch,
                onNotify = onNotify
            )
            2 -> AdminMaterialsTab(
                materials = adminMaterials,
                chapterTitleOverrides = config.chapterTitleOverrides,
                onAddMaterial = onAddMaterial,
                onUpdateMaterial = onUpdateMaterial,
                onAddMaterialsBatch = onAddMaterialsBatch,
                onDeleteMaterial = onDeleteMaterial,
                onUpdateBuiltInChapterTitle = onUpdateBuiltInChapterTitle,
                onRenameCustomChapter = onRenameCustomChapter,
                onSaveSubChapterOrder = onSaveSubChapterOrder,
                onNotify = onNotify
            )
            3 -> AdminQuestionsTab(
                questions = adminQuestions,
                materials = adminMaterials,
                chapterTitleOverrides = config.chapterTitleOverrides,
                onAddQuestion = onAddQuestion,
                onUpdateQuestion = onUpdateQuestion,
                onAddQuestionsBatch = onAddQuestionsBatch,
                onDeleteQuestion = onDeleteQuestion,
                onNotify = onNotify
            )
            4 -> AdminQuestionBankTab(
                questions = adminQuestions,
                materials = adminMaterials,
                chapterTitleOverrides = config.chapterTitleOverrides,
                onUpdateQuestion = onUpdateQuestion,
                onDeleteQuestion = onDeleteQuestion,
                onNotify = onNotify
            )
            5 -> AdminSyncTab(
                syncSettings = config.clientSyncSettings(),
                localServerStatus = localServerStatus,
                syncMetadata = syncMetadata,
                pendingUploadCount = pendingUploadCount,
                pendingProfilePhotoCount = pendingProfilePhotoCount,
                isSyncing = isSyncing,
                syncStatusMessage = syncStatusMessage,
                adminGoogleEmail = adminGoogleEmail,
                onAdminGoogleSignIn = onAdminGoogleSignIn,
                onAdminGoogleSignOut = onAdminGoogleSignOut,
                onPublishToAdminDrive = onPublishToAdminDrive,
                onUploadPendingPhotosToDrive = onUploadPendingPhotosToDrive,
                onSaveSyncSettings = onSaveClientSyncSettings,
                onSyncCloud = onSyncCloud,
                onToggleLocalServer = onToggleLocalServer,
                onRefreshLanIps = onRefreshLanIps,
                onPushToLocalServer = onPushToLocalServer,
                onPullFromLocalServer = onPullFromLocalServer,
                onNotify = onNotify
            )
            6 -> AdminStudentLogsTab(
                presencesState = studentPresencesState,
                activityLogsState = studentActivityLogsState,
                cheatLogsState = examCheatLogsState,
                clientReportsState = clientReportsState,
                pendingPhotoUploadCount = pendingProfilePhotoCount,
                isUploadingDrivePhotos = isSyncing,
                onUploadPendingPhotosToDrive = onUploadPendingPhotosToDrive,
                onDeleteClientReport = onDeleteClientReport,
                onDeleteActivityLog = onDeleteActivityLog,
                onClearActivityLogs = onClearActivityLogs,
                onDeleteCheatLog = onDeleteCheatLog,
                onClearCheatLogs = onClearCheatLogs,
                onNotify = onNotify
            )
        }
    }
}

@Composable
private fun AdminConfigTab(
    config: QuizExamConfig,
    studentsState: UiState<List<StudentRecord>>,
    onSaveConfig: (Int, Int, Int, Int, Int, Boolean, Boolean, Boolean) -> Unit,
    onSaveUlanganPolicies: (Map<ClassLevel, ClassUlanganPolicy>) -> Unit,
    onUpdateAdminPassword: (String) -> Unit,
    onUpdateExamExitPassword: (String?) -> Unit,
    onNotify: (String) -> Unit
) {
    var ulanganCount by remember(config) { mutableStateOf(config.ulanganQuestionCount.toString()) }
    var latihanCount by remember(config) { mutableStateOf(config.resolvedLatihanQuestionCount().toString()) }
    var quizCardCount by remember(config) { mutableStateOf(config.quizCardCount.toString()) }
    var durationMinutes by remember(config) { mutableStateOf(config.examDurationMinutes.toString()) }
    var passingScore by remember(config) { mutableStateOf(config.passingScore.toString()) }
    var shuffleQuestions by remember(config) { mutableStateOf(config.shuffleQuestions) }
    var shuffleOptions by remember(config) { mutableStateOf(config.shuffleOptions) }
    var showUlanganReview by remember(config) { mutableStateOf(config.showUlanganReviewAfterSubmit()) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var examExitNewPassword by remember { mutableStateOf("") }
    var examExitConfirmPassword by remember { mutableStateOf("") }
    var showExamExitPassword by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Pengaturan Soal, Latihan & Ulangan", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = latihanCount,
                        onValueChange = { latihanCount = it.filter { c -> c.isDigit() } },
                        label = { Text("Jumlah Soal Latihan per Sub Bab (1–50)") },
                        supportingText = { Text("Default: 10 soal yang tersimpan pada sub bab materi.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_latihan_count_input")
                    )
                    OutlinedTextField(
                        value = ulanganCount,
                        onValueChange = { ulanganCount = it.filter { c -> c.isDigit() } },
                        label = { Text("Jumlah Soal Ulangan Ditampilkan (1–50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_ulangan_count_input")
                    )
                    OutlinedTextField(
                        value = quizCardCount,
                        onValueChange = { quizCardCount = it.filter { c -> c.isDigit() } },
                        label = { Text("Jumlah Kartu Kuis Permainan (10–30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_quiz_cards_input")
                    )
                    OutlinedTextField(
                        value = durationMinutes,
                        onValueChange = { durationMinutes = it.filter { c -> c.isDigit() } },
                        label = { Text("Durasi Ulangan (Menit, 5–120)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passingScore,
                        onValueChange = { passingScore = it.filter { c -> c.isDigit() } },
                        label = { Text("KKM / Nilai Lulus Ulangan (50–100)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Acak Urutan Soal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Soal diacak otomatis saat kuis kartu, latihan, dan ulangan dimulai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = shuffleQuestions,
                            onCheckedChange = { shuffleQuestions = it },
                            modifier = Modifier.testTag("admin_shuffle_questions_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Acak Option Soal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Urutan pilihan jawaban A–E diacak otomatis (kecuali soal Benar/Salah).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = shuffleOptions,
                            onCheckedChange = { shuffleOptions = it },
                            modifier = Modifier.testTag("admin_shuffle_options_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Tampilkan Review Soal & Pembahasan Ulangan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Jika nonaktif (disarankan saat ulangan berlangsung), siswa hanya melihat skor setelah selesai tanpa daftar soal, kunci jawaban, dan pembahasan agar jawaban tidak bocor.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = showUlanganReview,
                            onCheckedChange = { showUlanganReview = it },
                            modifier = Modifier.testTag("admin_show_ulangan_review_switch")
                        )
                    }

                    Button(
                        onClick = {
                            onSaveConfig(
                                (ulanganCount.toIntOrNull() ?: 10).coerceIn(1, 50),
                                (latihanCount.toIntOrNull() ?: 10).coerceIn(1, 50),
                                (quizCardCount.toIntOrNull() ?: 30).coerceIn(10, 30),
                                (durationMinutes.toIntOrNull() ?: 15).coerceIn(5, 120),
                                (passingScore.toIntOrNull() ?: 75).coerceIn(50, 100),
                                shuffleQuestions,
                                shuffleOptions,
                                showUlanganReview
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_save_config_button")
                    ) {
                        Text("Simpan Pengaturan")
                    }
                }
            }
        }

        item {
            AdminUlanganPolicyCard(
                config = config,
                studentsState = studentsState,
                onSaveUlanganPolicies = onSaveUlanganPolicies,
                onNotify = onNotify
            )
        }

        item {
            val hasCustomExitPwd = config.hasCustomExamExitPassword()
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Keamanan Ulangan & Password Keluar", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Saat siswa memulai ulangan, layar dikunci (anti-screenshot, anti-pindah aplikasi/tab, dan pin layar). Jika siswa memaksa keluar 3 kali atau keluar memakai password ini, ulangan otomatis selesai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = if (hasCustomExitPwd) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (hasCustomExitPwd) {
                                "Status Password Keluar: Password Khusus Admin (sinkron otomatis ke HP siswa)."
                            } else {
                                "Status Password Keluar: Default (${ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasCustomExitPwd) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    val reviewVisible = config.showUlanganReviewAfterSubmit()
                    Surface(
                        color = if (reviewVisible) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().testTag("admin_review_status_banner")
                    ) {
                        Text(
                            text = if (reviewVisible) {
                                "Review Soal Setelah Ulangan: Ditampilkan (siswa dapat melihat soal, kunci & pembahasan)."
                            } else {
                                "Review Soal Setelah Ulangan: Disembunyikan (Anti-Bocor — siswa hanya melihat nilai)."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (reviewVisible) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    OutlinedTextField(
                        value = examExitNewPassword,
                        onValueChange = { examExitNewPassword = it },
                        label = { Text("Password Keluar Ulangan Baru (min. 4 karakter)") },
                        singleLine = true,
                        visualTransformation = if (showExamExitPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showExamExitPassword = !showExamExitPassword }) {
                                Icon(
                                    imageVector = if (showExamExitPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showExamExitPassword) "Sembunyikan password" else "Tampilkan password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_exam_exit_password_input")
                    )
                    OutlinedTextField(
                        value = examExitConfirmPassword,
                        onValueChange = { examExitConfirmPassword = it },
                        label = { Text("Konfirmasi Password Keluar Ulangan") },
                        singleLine = true,
                        visualTransformation = if (showExamExitPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_exam_exit_password_confirm_input")
                    )
                    if (examExitConfirmPassword.isNotEmpty() && examExitNewPassword != examExitConfirmPassword) {
                        Text(
                            text = "Konfirmasi password keluar ulangan tidak cocok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            onUpdateExamExitPassword(examExitNewPassword.trim())
                            examExitNewPassword = ""
                            examExitConfirmPassword = ""
                        },
                        enabled = examExitNewPassword.trim().length in ExamSecurityPolicy.MIN_EXIT_PASSWORD_LENGTH..ExamSecurityPolicy.MAX_EXIT_PASSWORD_LENGTH &&
                            examExitNewPassword == examExitConfirmPassword,
                        modifier = Modifier.fillMaxWidth().testTag("admin_save_exam_exit_password_button")
                    ) {
                        Text("Simpan Password Keluar Ulangan")
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdateExamExitPassword(null)
                            examExitNewPassword = ""
                            examExitConfirmPassword = ""
                        },
                        enabled = hasCustomExitPwd,
                        modifier = Modifier.fillMaxWidth().testTag("admin_reset_exam_exit_password_button")
                    ) {
                        Text("Reset ke Default (${ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD})")
                    }
                }
            }
        }

        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Keamanan & Password Admin", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Password utama bersifat permanen dan tidak tersimpan di database. Password admin (default: guru123) dapat diubah di bawah ini untuk digunakan dari akun mana pun.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("Password Admin Baru (min. 4 karakter)") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPassword) "Sembunyikan password" else "Tampilkan password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("admin_new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Konfirmasi Password Baru") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("admin_confirm_password_input")
                    )
                    if (confirmPassword.isNotEmpty() && newPassword != confirmPassword) {
                        Text(
                            text = "Konfirmasi password tidak cocok.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            onUpdateAdminPassword(newPassword.trim())
                            newPassword = ""
                            confirmPassword = ""
                        },
                        enabled = newPassword.trim().length >= 4 && newPassword == confirmPassword,
                        modifier = Modifier.fillMaxWidth().testTag("admin_update_password_button")
                    ) {
                        Text("Ubah Password Admin")
                    }
                }
            }
        }
    }
}
