package com.example.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccessPolicy
import com.example.data.ClassLevel
import com.example.data.ClassUlanganPolicy
import com.example.data.CurriculumCatalog
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.QuestionBank
import com.example.data.QuizExamConfig
import com.example.data.StudentSession
import com.example.data.UlanganAccessDecision
import com.example.data.UlanganAvailabilityMode
import com.example.data.UlanganChapterPackage
import com.example.data.UlanganTargetMode
import com.example.ui.theme.StudyTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EvaluasiHubScreen(
    quizExamConfig: QuizExamConfig,
    adminMaterials: List<PhysicsMaterialDoc>,
    adminQuestions: List<PhysicsQuestionDoc> = emptyList(),
    isAdmin: Boolean,
    studentSession: StudentSession,
    nisUlanganAttempts: Map<String, Int> = emptyMap(),
    onRequestNisLogin: () -> Unit,
    onNotify: (String) -> Unit,
    onStartUlangan: (
        classLevel: ClassLevel?,
        packageKey: String,
        chapterPackage: UlanganChapterPackage?,
        title: String,
        questionLimit: Int,
        timeLimitSeconds: Int,
        passingScore: Int
    ) -> Unit,
    onStartLatihan: (subChapterId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val questionCount = quizExamConfig.ulanganQuestionCount.toInt().coerceIn(1, 50)
    val latihanLimit = quizExamConfig.resolvedLatihanQuestionCount()
    val durationMinutes = quizExamConfig.examDurationMinutes.toInt().coerceIn(5, 120)
    val passingScore = quizExamConfig.passingScore.toInt().coerceIn(50, 100)
    val hiddenIds = remember(quizExamConfig.chapterTitleOverrides) { quizExamConfig.hiddenSystemQuestionIds() }
    val allSubs = remember(adminMaterials, quizExamConfig.chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(adminMaterials, quizExamConfig.chapterTitleOverrides)
    }
    val mergedPhysicsQuestions = remember(adminQuestions, hiddenIds) {
        QuestionBank.mergedQuestions(
            extra = adminQuestions.map { it.toPhysicsQuestion() },
            hiddenSystemIds = hiddenIds
        )
    }
    val questionCountBySub = remember(mergedPhysicsQuestions) {
        mergedPhysicsQuestions.groupingBy { it.subChapterId }.eachCount()
    }
    val visibleClassLevels = remember(isAdmin, studentSession) {
        ClassLevel.entries.filter {
            AccessPolicy.canAccessClassLevel(it, isAdmin, studentSession)
        }
    }
    var adminSelectedClass by remember { mutableStateOf<ClassLevel?>(null) }
    val displayedUlanganLevels = remember(visibleClassLevels, isAdmin, adminSelectedClass) {
        if (isAdmin && adminSelectedClass != null) {
            listOf(adminSelectedClass!!)
        } else if (!isAdmin && studentSession.isActiveStudent) {
            listOf(studentSession.classLevel)
        } else {
            visibleClassLevels
        }
    }

    val visibleLatihanSubs = remember(allSubs, isAdmin, studentSession, adminSelectedClass) {
        allSubs.filter { sub ->
            AccessPolicy.canAccessClassLevel(sub.classLevel, isAdmin, studentSession) &&
                (!isAdmin || adminSelectedClass == null || sub.classLevel == adminSelectedClass)
        }
    }
    val semantic = StudyTheme.colors
    val nowMillis = System.currentTimeMillis()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ulangan & Latihan Fisika", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Pilih Ulangan per Bab atau Ulangan Utama Seluruh Bab. Soal mencakup PG 5 opsi, PG Kompleks, dan Benar/Salah.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!isAdmin && !studentSession.isActiveStudent) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = semantic.marigoldContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = semantic.onMarigoldContainer)
                            Text(
                                text = "Ulangan Terkunci di Mode Tamu",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onMarigoldContainer
                            )
                        }
                        Text(
                            text = "Tamu hanya dapat mengerjakan Latihan pada materi Bab 1 tiap kelas. Masuk menggunakan NIS Siswa Aktif untuk mengikuti Ulangan per Bab & Ulangan Utama.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onMarigoldContainer
                        )
                        Button(
                            onClick = onRequestNisLogin,
                            modifier = Modifier.fillMaxWidth().testTag("evaluasi_nis_login_button")
                        ) {
                            Text("Masuk dengan NIS Siswa Aktif")
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = adminSelectedClass == null,
                            onClick = { adminSelectedClass = null },
                            label = { Text("Semua Kelas") },
                            modifier = Modifier.testTag("eval_admin_filter_all")
                        )
                        ClassLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = adminSelectedClass == lvl,
                                onClick = { adminSelectedClass = lvl },
                                label = { Text(lvl.label) },
                                modifier = Modifier.testTag("eval_admin_filter_${lvl.code}")
                            )
                        }
                    }
                    UlanganPackageCard(
                        title = "Ulangan Fisika Campuran (Kelas X, XI & XII)",
                        description = "Pratinjau Admin seluruh soal campuran lintas jenjang. KKM: $passingScore%.",
                        badgeTopLeft = "$durationMinutes Menit • Maks. $questionCount Soal",
                        statusBadge = "Mode Admin",
                        isPrimaryFeatured = false,
                        isLocked = false,
                        buttonLabel = "Mulai Ulangan Campuran",
                        tag = "ulangan_campuran",
                        onStart = {
                            onStartUlangan(
                                null,
                                "campuran",
                                null,
                                "Ulangan Fisika Campuran",
                                questionCount,
                                durationMinutes * 60,
                                passingScore
                            )
                        }
                    )
                }
            }
        }

        displayedUlanganLevels.forEach { level ->
            val policy = quizExamConfig.policyForClass(level)
            val classQuestionPoolCount = mergedPhysicsQuestions.count { it.classLevel == level }
            val chaptersForClass = CurriculumCatalog.chapterPackagesForClass(
                level = level,
                adminMaterials = adminMaterials,
                chapterTitleOverrides = quizExamConfig.chapterTitleOverrides
            )

            item(key = "ulangan_header_${level.code}") {
                ClassUlanganPolicyBanner(
                    level = level,
                    policy = policy,
                    questionCount = questionCount,
                    durationMinutes = durationMinutes,
                    passingScore = passingScore
                )
            }

            // 1. Ulangan Utama Seluruh Bab
            item(key = "ulangan_utama_${level.code}") {
                val utamaKey = "utama_${level.code}"
                val attemptsUsed = if (studentSession.isActiveStudent) {
                    nisUlanganAttempts[AccessPolicy.nisAttemptMapKey(studentSession.nis, utamaKey)] ?: 0
                } else 0
                val decision = AccessPolicy.evaluateUlanganAccess(
                    targetClassLevel = level,
                    isAdmin = isAdmin,
                    session = studentSession,
                    policy = policy,
                    attemptsUsed = attemptsUsed,
                    nowMillis = nowMillis
                )
                val shownCount = classQuestionPoolCount.coerceAtMost(questionCount)
                val desc = buildString {
                    append("Mencakup seluruh bab materi ${level.label} (${level.tagline}). ")
                    if (classQuestionPoolCount == 0) {
                        append("Belum ada soal tersedia.")
                    } else {
                        append("Menampilkan $shownCount dari $classQuestionPoolCount soal • KKM $passingScore%.")
                    }
                    if (!decision.isAllowed && decision.reason != null) {
                        append("\n${decision.reason}")
                    }
                }
                UlanganPackageCard(
                    title = "Ulangan Utama ${level.label} (Seluruh Bab)",
                    description = desc,
                    badgeTopLeft = "$durationMinutes Menit • $shownCount Soal • Utama",
                    statusBadge = decision.badgeLabel,
                    isPrimaryFeatured = true,
                    isLocked = !decision.isAllowed,
                    buttonLabel = resolveUlanganButtonLabel(decision, classQuestionPoolCount),
                    tag = "ulangan_utama_${level.code}",
                    onStart = {
                        handleUlanganClick(
                            decision = decision,
                            availableCount = classQuestionPoolCount,
                            onRequestNisLogin = onRequestNisLogin,
                            onNotify = onNotify
                        ) {
                            onStartUlangan(
                                level,
                                utamaKey,
                                null,
                                "Ulangan Utama ${level.label} (Seluruh Bab)",
                                questionCount,
                                durationMinutes * 60,
                                passingScore
                            )
                        }
                    }
                )
            }

            // 2. Ulangan per Bab
            items(chaptersForClass, key = { "ulangan_bab_${it.packageKey}" }) { pkg ->
                val attemptsUsed = if (studentSession.isActiveStudent) {
                    nisUlanganAttempts[AccessPolicy.nisAttemptMapKey(studentSession.nis, pkg.packageKey)] ?: 0
                } else 0
                val decision = AccessPolicy.evaluateUlanganAccess(
                    targetClassLevel = level,
                    isAdmin = isAdmin,
                    session = studentSession,
                    policy = policy,
                    attemptsUsed = attemptsUsed,
                    nowMillis = nowMillis
                )
                val chapQuestionCount = mergedPhysicsQuestions.count { q ->
                    q.classLevel == pkg.classLevel &&
                        (q.subChapterId in pkg.subChapterIds || q.chapterId in pkg.chapterIds)
                }
                val shownCount = chapQuestionCount.coerceAtMost(questionCount)
                val desc = buildString {
                    append(pkg.description)
                    append(" • ")
                    if (chapQuestionCount == 0) {
                        append("Belum ada soal pada bab ini.")
                    } else {
                        append("$shownCount dari $chapQuestionCount soal • KKM $passingScore%.")
                    }
                    if (!decision.isAllowed && decision.reason != null) {
                        append("\n${decision.reason}")
                    }
                }
                UlanganPackageCard(
                    title = "Ulangan ${pkg.chapterTitle}",
                    description = desc,
                    badgeTopLeft = "$durationMinutes Menit • $shownCount/$chapQuestionCount Soal",
                    statusBadge = decision.badgeLabel,
                    isPrimaryFeatured = false,
                    isLocked = !decision.isAllowed,
                    buttonLabel = resolveUlanganButtonLabel(decision, chapQuestionCount),
                    tag = "ulangan_${pkg.packageKey}",
                    onStart = {
                        handleUlanganClick(
                            decision = decision,
                            availableCount = chapQuestionCount,
                            onRequestNisLogin = onRequestNisLogin,
                            onNotify = onNotify
                        ) {
                            onStartUlangan(
                                level,
                                pkg.packageKey,
                                pkg,
                                "Ulangan ${pkg.chapterTitle} (${level.label})",
                                questionCount,
                                durationMinutes * 60,
                                passingScore
                            )
                        }
                    }
                )
            }
        }

        // Latihan Per Sub Bab
        item {
            Text(
                text = "Latihan Soal per Sub Bab (Maks. $latihanLimit Soal)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(visibleLatihanSubs, key = { it.id }) { sub ->
            val canLatihan = AccessPolicy.canAccessLatihan(sub, allSubs, isAdmin, studentSession)
            val lockReason = AccessPolicy.lockReasonForSubChapter(sub, allSubs, isAdmin, studentSession)
            val availableQuestions = questionCountBySub[sub.id] ?: 0
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (canLatihan) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (canLatihan) 1.dp else 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${sub.classLevel.label} • ${sub.chapterTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(sub.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (!canLatihan) {
                            Text(
                                text = if (!studentSession.isActiveStudent) "Khusus Siswa Aktif (NIS)" else "Khusus ${sub.classLevel.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val shownCount = availableQuestions.coerceAtMost(latihanLimit)
                            Text(
                                text = if (availableQuestions == 0) {
                                    "Soal latihan kosong"
                                } else {
                                    "$availableQuestions soal tersedia • tampil $shownCount soal"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (availableQuestions == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (canLatihan) {
                                onStartLatihan(sub.id)
                            } else if (!studentSession.isActiveStudent) {
                                onRequestNisLogin()
                            } else {
                                onNotify(lockReason ?: "Latihan tidak tersedia untuk kelas ini.")
                            }
                        },
                        modifier = Modifier.testTag("eval_latihan_${sub.id}")
                    ) {
                        Icon(
                            if (canLatihan) Icons.Rounded.Quiz else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (canLatihan) "Latihan" else "Terkunci")
                    }
                }
            }
        }
    }
}

private fun resolveUlanganButtonLabel(decision: UlanganAccessDecision, availableCount: Int): String = when {
    !decision.isAllowed -> "Terkunci (${decision.badgeLabel})"
    availableCount <= 0 -> "Belum Ada Soal"
    else -> "Mulai Ulangan"
}

private fun handleUlanganClick(
    decision: UlanganAccessDecision,
    availableCount: Int,
    onRequestNisLogin: () -> Unit,
    onNotify: (String) -> Unit,
    proceed: () -> Unit
) {
    if (!decision.isAllowed) {
        if (decision.requiresNisLogin) {
            onRequestNisLogin()
        } else {
            onNotify(decision.reason ?: "Ulangan belum dapat diakses saat ini.")
        }
        return
    }
    if (availableCount <= 0) {
        onNotify("Belum ada soal pada paket ulangan ini. Silakan hubungi admin.")
        return
    }
    proceed()
}

@Composable
private fun ClassUlanganPolicyBanner(
    level: ClassLevel,
    policy: ClassUlanganPolicy,
    questionCount: Int,
    durationMinutes: Int,
    passingScore: Int
) {
    val statusText = when (policy.availabilityMode) {
        UlanganAvailabilityMode.OPEN -> "Status: Terbuka Bebas"
        UlanganAvailabilityMode.SCHEDULED -> "Jadwal: ${AccessPolicy.formatScheduleWindow(policy.scheduleStartMillis, policy.scheduleEndMillis)}"
        UlanganAvailabilityMode.CLOSED -> "Status: Ditutup Sementara"
    }
    val targetText = when (policy.targetMode) {
        UlanganTargetMode.ALL_REGISTERED -> "Target: Semua Siswa ${level.label}"
        UlanganTargetMode.SPECIFIC_CLASSROOMS -> {
            val rooms = if (policy.targetClassRooms.isEmpty()) "-" else policy.targetClassRooms.joinToString(", ")
            "Target Kelas: $rooms"
        }
        UlanganTargetMode.REMEDIAL_NIS -> "Target: Remidi (${policy.remedialNisList.size} NIS)"
    }
    val quotaText = if (policy.maxAttempts > 0) {
        "Batas: Maks. ${policy.maxAttempts}x per NIS & Bab"
    } else {
        "Kesempatan: Tak Terbatas"
    }

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "Ulangan ${level.label} (Maks. $questionCount Soal • $durationMinutes Menit • KKM $passingScore%)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = "$statusText • $targetText • $quotaText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun UlanganPackageCard(
    title: String,
    description: String,
    badgeTopLeft: String,
    statusBadge: String,
    isPrimaryFeatured: Boolean,
    isLocked: Boolean,
    buttonLabel: String,
    tag: String,
    onStart: () -> Unit
) {
    val containerColor = when {
        isLocked -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        isPrimaryFeatured -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLocked) 0.dp else 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isPrimaryFeatured) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (isPrimaryFeatured) Icons.Rounded.Stars else Icons.Rounded.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(badgeTopLeft, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Surface(
                    color = if (isLocked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isLocked) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLocked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onStart,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isLocked -> MaterialTheme.colorScheme.surfaceVariant
                        isPrimaryFeatured -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    contentColor = when {
                        isLocked -> MaterialTheme.colorScheme.onSurfaceVariant
                        isPrimaryFeatured -> MaterialTheme.colorScheme.onPrimary
                        else -> MaterialTheme.colorScheme.onSecondary
                    }
                ),
                modifier = Modifier.fillMaxWidth().testTag(tag)
            ) {
                Icon(
                    if (isLocked) Icons.Rounded.Lock else Icons.Rounded.Assignment,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
}
