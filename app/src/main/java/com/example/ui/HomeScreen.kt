package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccessPolicy
import com.example.data.AppThemePreference
import com.example.data.AssessmentAttempt
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.PhysicsMaterialDoc
import com.example.data.QuizExamConfig
import com.example.data.StudentSession
import com.example.data.SyncMetadataState
import com.example.data.UserProgress
import com.example.ui.components.AboutAppSummaryCard
import com.example.ui.components.StudentAccessStatusBanner
import com.example.ui.components.SyncOverviewBanner
import com.example.ui.components.ThemeToggleIconButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MarigoldAmber
import com.example.ui.theme.StudyTheme

@Composable
fun HomeScreen(
    progressState: UiState<UserProgress>,
    assessmentsState: UiState<List<AssessmentAttempt>>,
    adminMaterials: List<PhysicsMaterialDoc>,
    quizExamConfig: QuizExamConfig,
    isAdmin: Boolean,
    studentSession: StudentSession,
    syncMetadata: SyncMetadataState,
    isSyncing: Boolean = false,
    themePreference: AppThemePreference,
    onToggleTheme: () -> Unit,
    onOpenSyncDialog: () -> Unit,
    onRequestNisLogin: () -> Unit,
    onStudentLogout: () -> Unit,
    onOpenMateriTab: (ClassLevel?) -> Unit,
    onOpenQuizTab: () -> Unit,
    onOpenUlanganTab: () -> Unit,
    onOpenAdminTab: () -> Unit,
    onRequestAdminUnlock: () -> Unit,
    onOpenSubChapter: (String) -> Unit,
    onQuickLatihan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = (progressState as? UiState.Success)?.data
    val attempts = (assessmentsState as? UiState.Success)?.data.orEmpty()
    val allSubChapters = CurriculumCatalog.mergeSubChapters(adminMaterials, quizExamConfig.chapterTitleOverrides)
    val accessibleSubChapters = allSubChapters.filter {
        AccessPolicy.canAccessSubChapter(it, allSubChapters, isAdmin, studentSession)
    }.ifEmpty { allSubChapters }
    val totalModules = accessibleSubChapters.size.coerceAtLeast(1)
    val completedSet = progress?.completedModuleIds?.toSet().orEmpty()
    val completedCount = completedSet.count { id -> accessibleSubChapters.any { it.id == id } }
    val nextSubChapter = accessibleSubChapters.firstOrNull { it.id !in completedSet } ?: accessibleSubChapters.firstOrNull()
    val canAccessEvaluations = AccessPolicy.canAccessQuiz(isAdmin, studentSession)
    val semantic = StudyTheme.colors

    val visibleClassLevels = ClassLevel.entries.filter {
        AccessPolicy.canAccessClassLevel(it, isAdmin, studentSession)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Top Header:
        // 1) Auto-fit 1-line Greeting ("Hello, <Name>")
        // 2) NIS & Kelas on left + Theme, XP, Admin symbol-only on right
        // 3) Subtitle ("Modul Belajar Fisika Tingkat MA/SMA Kelas ...")
        item {
            val rawName = if (studentSession.isActiveStudent) {
                studentSession.fullName
            } else {
                progress?.displayName ?: "Siswa"
            }
            val greetingText = "${stringResource(R.string.home_greeting_prefix)} $rawName"
            val nisKelasLabel = when {
                isAdmin -> "Admin • Kelas X–XII"
                studentSession.isActiveStudent ->
                    "NIS ${studentSession.nis} • ${studentSession.classRoom.ifBlank { studentSession.classLevel.label }}"
                else -> "Mode Tamu • Bab 1 Terbuka"
            }
            val modulTitle = if (!isAdmin && studentSession.isActiveStudent) {
                "Modul Belajar Fisika Tingkat MA/SMA ${studentSession.classLevel.label}"
            } else {
                "Modul Belajar Fisika Tingkat MA/SMA Kelas X, XI & XII"
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoFitSingleLineText(
                    text = greetingText,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxFontSize = 24.sp,
                    minFontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().testTag("home_greeting_text")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nisKelasLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ThemeToggleIconButton(
                            themePreference = themePreference,
                            onToggleTheme = onToggleTheme
                        )

                        Surface(
                            color = semantic.marigoldContainer,
                            shape = MaterialTheme.shapes.large
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = semantic.marigoldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${progress?.totalXp ?: 0L} XP",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onMarigoldContainer
                                )
                            }
                        }

                        IconButton(
                            onClick = { if (isAdmin) onOpenAdminTab() else onRequestAdminUnlock() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_admin_button")
                        ) {
                            Surface(
                                color = if (isAdmin) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = if (isAdmin) "Panel Admin Aktif" else "Masuk Admin",
                                        tint = if (isAdmin) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = modulTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Student Role & Identity Card
        item {
            StudentAccessStatusBanner(
                isAdmin = isAdmin,
                studentSession = studentSession,
                onRequestNisLogin = onRequestNisLogin,
                onLogout = onStudentLogout
            )
        }

        // Sync Banner (Auto Online-first then Offline)
        item {
            SyncOverviewBanner(
                syncMetadata = syncMetadata,
                isSyncing = isSyncing,
                onOpenSyncDialog = onOpenSyncDialog
            )
        }

        // Hero Banner
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = semantic.heroStart),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    semantic.heroStart,
                                    semantic.heroEnd
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            color = Color.White.copy(alpha = 0.18f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = stringResource(R.string.home_hero_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.onHero,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.home_hero_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = semantic.onHero
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Progres Penguasaan Sub Bab",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.onHero.copy(alpha = 0.92f)
                                )
                                Text(
                                    text = "$completedCount / $totalModules sub bab",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.onHero
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (completedCount.toFloat() / totalModules).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MarigoldAmber,
                                trackColor = Color.White.copy(alpha = 0.28f)
                            )
                        }
                    }
                }
            }
        }

        // Admin Banner if authorized
        if (isAdmin) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdminTab)
                        .testTag("home_admin_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Mode Admin Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "Kelola soal (${quizExamConfig.resolvedLatihanQuestionCount()} latihan / ${quizExamConfig.ulanganQuestionCount} ulangan / ${quizExamConfig.quizCardCount} kartu), murid & materi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // 4 Quick Modes
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.home_quick_actions_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickModeCard(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        title = stringResource(R.string.mode_materi),
                        subtitle = "Bab & Sub Bab",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onOpenMateriTab(null) },
                        modifier = Modifier.weight(1f).testTag("quick_mode_materi")
                    )
                    QuickModeCard(
                        icon = Icons.Rounded.Quiz,
                        title = stringResource(R.string.mode_latihan),
                        subtitle = "Latihan Cepat",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = { nextSubChapter?.let { onQuickLatihan(it.id) } ?: onOpenMateriTab(null) },
                        modifier = Modifier.weight(1f).testTag("quick_mode_latihan")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickModeCard(
                        icon = if (canAccessEvaluations) Icons.Rounded.Style else Icons.Rounded.Lock,
                        title = "Kuis ${quizExamConfig.quizCardCount} Kartu",
                        subtitle = if (canAccessEvaluations) "Skor Berlevel" else "Khusus Siswa NIS",
                        containerColor = semantic.marigoldContainer,
                        contentColor = semantic.onMarigoldContainer,
                        onClick = onOpenQuizTab,
                        modifier = Modifier.weight(1f).testTag("quick_mode_quiz")
                    )
                    QuickModeCard(
                        icon = if (canAccessEvaluations) Icons.Rounded.Assignment else Icons.Rounded.Lock,
                        title = stringResource(R.string.mode_ulangan),
                        subtitle = if (canAccessEvaluations) {
                            "${quizExamConfig.ulanganQuestionCount} Soal • ${quizExamConfig.examDurationMinutes}m"
                        } else {
                            "Khusus Siswa NIS"
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onOpenUlanganTab,
                        modifier = Modifier.weight(1f).testTag("quick_mode_ulangan")
                    )
                }
            }
        }

        // Classes (filtered automatically when Siswa Aktif level is known)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (!isAdmin && studentSession.isActiveStudent) {
                        "Materi ${studentSession.classLevel.label}"
                    } else {
                        stringResource(R.string.home_classes_title)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                visibleClassLevels.forEach { level ->
                    val classSubs = allSubChapters.filter { it.classLevel == level }
                    val classDone = classSubs.count { it.id in completedSet }
                    val imageRes = when (level) {
                        ClassLevel.X -> R.drawable.img_subject_math
                        ClassLevel.XI -> R.drawable.img_subject_ipa
                        ClassLevel.XII -> R.drawable.img_subject_bahasa
                    }
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMateriTab(level) }
                            .testTag("home_class_card_${level.code}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = imageRes),
                                contentDescription = level.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text("Fisika ${level.label}", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    level.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (!isAdmin && !studentSession.isActiveStudent) {
                                        "Mode Tamu: Bab 1 & Latihan terbuka ($classDone/${classSubs.size})"
                                    } else {
                                        "$classDone/${classSubs.size} sub bab dikuasai"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Buka materi ${level.label}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Continue Next Sub Chapter
        if (nextSubChapter != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.home_continue_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${nextSubChapter.classLevel.label} • ${nextSubChapter.chapterTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(nextSubChapter.title, style = MaterialTheme.typography.titleMedium)
                            if (nextSubChapter.summary.isNotBlank()) {
                                Text(
                                    text = nextSubChapter.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onOpenSubChapter(nextSubChapter.id) },
                                modifier = Modifier.fillMaxWidth().testTag("continue_module_button")
                            ) {
                                Text("Buka Materi Sub Bab")
                            }
                        }
                    }
                }
            }
        }

        // Recent Results
        if (attempts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Aktivitas Evaluasi Terbaru",
                        style = MaterialTheme.typography.titleMedium
                    )
                    attempts.take(2).forEach { attempt ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(attempt.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${attempt.mode} • ${attempt.correctCount}/${attempt.totalQuestions} benar",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = if (attempt.passed) semantic.successAccent else MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (attempt.mode == "QUIZ") "${attempt.score} pt" else "${attempt.score}%",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // About App Summary Card
        item {
            AboutAppSummaryCard()
        }
    }
}

@Composable
private fun QuickModeCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun AutoFitSingleLineText(
    text: String,
    style: TextStyle,
    color: Color,
    maxFontSize: TextUnit,
    minFontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val availableWidthPx = with(density) { maxWidth.toPx() }
        var fittedSize = maxFontSize
        if (availableWidthPx > 0f && text.isNotEmpty()) {
            var candidate = maxFontSize.value
            val minVal = minFontSize.value
            while (candidate > minVal) {
                val measured = textMeasurer.measure(
                    text = text,
                    style = style.copy(fontSize = candidate.sp),
                    maxLines = 1,
                    softWrap = false
                )
                if (measured.size.width <= availableWidthPx) {
                    break
                }
                candidate -= 0.5f
            }
            fittedSize = candidate.coerceAtLeast(minVal).sp
        }
        Text(
            text = text,
            style = style.copy(fontSize = fittedSize, lineHeight = (fittedSize.value * 1.18f).sp),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
