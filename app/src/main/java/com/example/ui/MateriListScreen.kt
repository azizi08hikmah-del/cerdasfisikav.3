package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.CurriculumCatalog
import com.example.data.InteractiveWidgetType
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsSubChapter
import com.example.data.StudentSession
import com.example.data.UserProgress
import com.example.ui.components.MathText
import com.example.ui.theme.StudyTheme
import com.example.ui.theme.SuccessGreen

private data class MateriChapterGroup(
    val key: String,
    val classLevel: ClassLevel,
    val chapterTitle: String,
    val subChapters: List<PhysicsSubChapter>
)

@Composable
fun MateriListScreen(
    initialFilterClass: ClassLevel?,
    progressState: UiState<UserProgress>,
    adminMaterials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    isAdmin: Boolean,
    studentSession: StudentSession,
    onRequestNisLogin: () -> Unit,
    onNotify: (String) -> Unit,
    onOpenSubChapter: (String) -> Unit,
    onStartLatihan: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember(initialFilterClass, isAdmin, studentSession.role, studentSession.classLevel) {
        mutableStateOf(
            when {
                initialFilterClass != null && AccessPolicy.canAccessClassLevel(initialFilterClass, isAdmin, studentSession) ->
                    initialFilterClass.code
                !isAdmin && studentSession.isActiveStudent -> studentSession.classLevel.code
                else -> "all"
            }
        )
    }
    val progress = (progressState as? UiState.Success)?.data
    val completedSet = progress?.completedModuleIds?.toSet().orEmpty()
    val bookmarkedSet = progress?.bookmarkedModuleIds?.toSet().orEmpty()

    val allSubChapters = remember(adminMaterials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(adminMaterials, chapterTitleOverrides)
    }

    val visibleClassLevels = remember(isAdmin, studentSession.role, studentSession.classLevel) {
        ClassLevel.entries.filter { AccessPolicy.canAccessClassLevel(it, isAdmin, studentSession) }
    }

    val scopedSubChapters = remember(allSubChapters, isAdmin, studentSession.role, studentSession.classLevel) {
        allSubChapters.filter { AccessPolicy.canAccessClassLevel(it.classLevel, isAdmin, studentSession) }
    }

    val filtered = remember(selectedFilter, bookmarkedSet, scopedSubChapters) {
        when (selectedFilter) {
            "all" -> scopedSubChapters
            "bookmarked" -> scopedSubChapters.filter { it.id in bookmarkedSet }
            else -> scopedSubChapters.filter { it.classLevel.code == selectedFilter }
        }
    }

    val chapterGroups = remember(filtered) {
        filtered
            .groupBy { "${it.classLevel.code}|${it.chapterTitle.trim().lowercase()}" }
            .map { (key, list) ->
                MateriChapterGroup(
                    key = key,
                    classLevel = list.first().classLevel,
                    chapterTitle = list.first().chapterTitle.trim(),
                    subChapters = list
                )
            }
    }

    var expandedChapterKeys by remember(selectedFilter) {
        mutableStateOf(
            if (selectedFilter == "bookmarked") {
                chapterGroups.map { it.key }.toSet()
            } else {
                emptySet()
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = "Materi Fisika SMA",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = when {
                    isAdmin -> "Ketuk judul Bab untuk membuka daftar sub bab. Semua kelas terbuka."
                    studentSession.isActiveStudent ->
                        "Siswa Aktif (${studentSession.classLevel.label}): ketuk judul Bab untuk membuka sub bab."
                    else -> "Mode Tamu: ketuk Bab 1 tiap kelas untuk belajar gratis. Bab lanjutan khusus Siswa Aktif."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isAdmin || !studentSession.isActiveStudent) {
                item {
                    FilterChip(
                        selected = selectedFilter == "all",
                        onClick = { selectedFilter = "all" },
                        label = { Text("Semua Kelas") }
                    )
                }
            }
            items(visibleClassLevels) { level ->
                FilterChip(
                    selected = selectedFilter == level.code,
                    onClick = { selectedFilter = level.code },
                    label = { Text(level.label) }
                )
            }
            item {
                FilterChip(
                    selected = selectedFilter == "bookmarked",
                    onClick = { selectedFilter = "bookmarked" },
                    label = { Text("Tersimpan (${bookmarkedSet.size})") }
                )
            }
        }

        if (chapterGroups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Belum ada materi pada filter ini.",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Tandai sub bab sebagai favorit atau pilih kelas lain.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                chapterGroups.forEach { group ->
                    val isExpanded = group.key in expandedChapterKeys
                    val doneCount = group.subChapters.count { it.id in completedSet }
                    val anyLocked = group.subChapters.any {
                        !AccessPolicy.canAccessSubChapter(it, allSubChapters, isAdmin, studentSession)
                    }
                    val allLocked = group.subChapters.all {
                        !AccessPolicy.canAccessSubChapter(it, allSubChapters, isAdmin, studentSession)
                    }
                    val chapterLockBadge = when {
                        !anyLocked -> null
                        !studentSession.isActiveStudent -> "Perlu NIS"
                        else -> "Khusus ${studentSession.classLevel.label}"
                    }

                    item(key = "hdr_${group.key}") {
                        ChapterHeaderCard(
                            group = group,
                            isExpanded = isExpanded,
                            doneCount = doneCount,
                            showClassChip = selectedFilter == "all" || selectedFilter == "bookmarked",
                            isLocked = allLocked,
                            lockBadge = chapterLockBadge,
                            onToggleExpand = {
                                expandedChapterKeys = if (isExpanded) {
                                    expandedChapterKeys - group.key
                                } else {
                                    expandedChapterKeys + group.key
                                }
                            }
                        )
                    }

                    if (isExpanded) {
                        items(group.subChapters, key = { it.id }) { sub ->
                            val isAllowed = AccessPolicy.canAccessSubChapter(sub, allSubChapters, isAdmin, studentSession)
                            val lockReason = AccessPolicy.lockReasonForSubChapter(sub, allSubChapters, isAdmin, studentSession)
                            val lockBadge = when {
                                isAllowed -> null
                                !studentSession.isActiveStudent -> "Perlu NIS"
                                else -> "Khusus ${studentSession.classLevel.label}"
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp)
                                    .animateItem()
                            ) {
                                SubChapterCard(
                                    sub = sub,
                                    isCompleted = sub.id in completedSet,
                                    isBookmarked = sub.id in bookmarkedSet,
                                    isLocked = !isAllowed,
                                    lockBadge = lockBadge,
                                    onOpen = {
                                        if (isAllowed) {
                                            onOpenSubChapter(sub.id)
                                        } else if (!studentSession.isActiveStudent) {
                                            onRequestNisLogin()
                                        } else {
                                            onNotify(lockReason ?: "Materi tidak tersedia untuk kelas ini.")
                                        }
                                    },
                                    onLatihan = {
                                        if (isAllowed) {
                                            onStartLatihan(sub.id)
                                        } else if (!studentSession.isActiveStudent) {
                                            onRequestNisLogin()
                                        } else {
                                            onNotify(lockReason ?: "Latihan tidak tersedia untuk kelas ini.")
                                        }
                                    },
                                    onToggleBookmark = { onToggleBookmark(sub.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterHeaderCard(
    group: MateriChapterGroup,
    isExpanded: Boolean,
    doneCount: Int,
    showClassChip: Boolean,
    isLocked: Boolean,
    lockBadge: String?,
    onToggleExpand: () -> Unit
) {
    val semantic = StudyTheme.colors
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isExpanded) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            } else if (isLocked) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 2.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .testTag("chapter_header_${group.classLevel.code}_${group.chapterTitle}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = if (isExpanded) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showClassChip || (isLocked && lockBadge != null)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showClassChip) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = group.classLevel.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isLocked && lockBadge != null) {
                            Surface(
                                color = semantic.marigoldContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = lockBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onMarigoldContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = group.chapterTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "${group.subChapters.size} sub bab • $doneCount/${group.subChapters.size} selesai",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (doneCount == group.subChapters.size && group.subChapters.isNotEmpty()) {
                        SuccessGreen
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "Tutup ${group.chapterTitle}" else "Buka ${group.chapterTitle}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SubChapterCard(
    sub: PhysicsSubChapter,
    isCompleted: Boolean,
    isBookmarked: Boolean,
    isLocked: Boolean,
    lockBadge: String?,
    onOpen: () -> Unit,
    onLatihan: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val semantic = StudyTheme.colors
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isLocked) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLocked) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("module_card_${sub.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = sub.classLevel.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (isLocked && lockBadge != null) {
                        Surface(
                            color = semantic.marigoldContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = semantic.onMarigoldContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = lockBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.onMarigoldContainer
                                )
                            }
                        }
                    } else {
                        if (sub.widgetType != InteractiveWidgetType.NONE || sub.simulationUrl.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Simulasi", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (sub.videoUri.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Video", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Sudah selesai",
                                tint = SuccessGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Simpan sub bab favorit",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(sub.title, style = MaterialTheme.typography.titleMedium)
            if (sub.summary.isNotBlank()) {
                MathText(
                    text = sub.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isLocked) "Terkunci" else "${sub.estimatedMinutes} menit belajar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onLatihan,
                    modifier = Modifier.testTag("module_latihan_${sub.id}")
                ) {
                    Icon(
                        if (isLocked) Icons.Rounded.Lock else Icons.Rounded.Quiz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isLocked) "Buka" else "Latihan")
                }
            }
        }
    }
}
