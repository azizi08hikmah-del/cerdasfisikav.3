package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.PhysicsSubChapter
import com.example.data.QuestionBank
import com.example.data.QuestionOptionCodec
import com.example.data.QuestionType
import com.example.sync.DriveMediaFolder
import com.example.ui.components.CloudMediaUploadSection
import com.example.ui.components.LatexEngine
import com.example.ui.components.MathText
import com.example.ui.components.OptionContentView
import com.example.ui.components.ZoomableMediaImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminQuestionBankTab(
    questions: List<PhysicsQuestionDoc>,
    materials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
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
    onDeleteQuestion: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterLevel by remember { mutableStateOf<ClassLevel?>(null) }
    var filterSubChapterId by remember { mutableStateOf("") }
    var subChapterFilterExpanded by remember { mutableStateOf(false) }
    var filterType by remember { mutableStateOf<QuestionType?>(null) }
    var filterSource by remember { mutableStateOf<String?>(null) }
    var pageSize by remember { mutableIntStateOf(20) }
    var currentPage by remember { mutableIntStateOf(1) }

    var editingQuestion by remember { mutableStateOf<PhysicsQuestionDoc?>(null) }
    var deletingQuestion by remember { mutableStateOf<PhysicsQuestionDoc?>(null) }

    val adminQuestionIds = remember(questions) { questions.map { it.id }.toSet() }
    val allBankQuestions = remember(questions, chapterTitleOverrides) {
        QuestionBank.mergedQuestionDocs(questions, chapterTitleOverrides)
    }

    val allSubChapters = remember(materials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(materials, chapterTitleOverrides)
    }
    val subChapterLookup = remember(allSubChapters) {
        allSubChapters.associateBy { it.id }
    }
    val filterableSubChapters = remember(allSubChapters, filterLevel) {
        if (filterLevel == null) allSubChapters
        else allSubChapters.filter { it.classLevel == filterLevel }
    }
    val activeSubChapterFilterId = remember(filterSubChapterId, filterableSubChapters) {
        if (filterSubChapterId.isBlank()) ""
        else filterableSubChapters.firstOrNull { it.id == filterSubChapterId }?.id.orEmpty()
    }

    val filteredQuestions = remember(
        allBankQuestions,
        filterLevel,
        activeSubChapterFilterId,
        filterType,
        filterSource,
        searchQuery
    ) {
        val qTrim = searchQuery.trim().lowercase()
        allBankQuestions.filter { q ->
            val isSys = QuestionBank.isSystemQuestionId(q.id)
            val matchSource = when (filterSource) {
                "ADMIN" -> !isSys
                "SYSTEM" -> isSys
                else -> true
            }
            val matchLevel = filterLevel == null || q.classLevel.equals(filterLevel!!.code, ignoreCase = true)
            val matchSub = activeSubChapterFilterId.isBlank() || q.subChapterId == activeSubChapterFilterId
            val parsedType = QuestionType.fromString(q.questionType)
            val matchType = filterType == null || parsedType == filterType
            val matchSearch = qTrim.isEmpty() ||
                q.prompt.lowercase().contains(qTrim) ||
                q.explanation.lowercase().contains(qTrim) ||
                q.options.any { QuestionOptionCodec.decode(it).text.lowercase().contains(qTrim) }
            matchSource && matchLevel && matchSub && matchType && matchSearch
        }
    }

    val totalCount = filteredQuestions.size
    val totalPages = if (totalCount == 0) 1 else ((totalCount - 1) / pageSize) + 1
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIdx = (safePage - 1) * pageSize
    val endIdx = (startIdx + pageSize).coerceAtMost(totalCount)
    val pagedQuestions = if (totalCount == 0) emptyList() else filteredQuestions.subList(startIdx, endIdx)

    LaunchedEffect(filterLevel, activeSubChapterFilterId, filterType, filterSource, searchQuery, pageSize) {
        currentPage = 1
    }
    LaunchedEffect(totalPages) {
        if (currentPage > totalPages) currentPage = totalPages
    }

    editingQuestion?.let { target ->
        EditQuestionDialog(
            question = target,
            materials = materials,
            chapterTitleOverrides = chapterTitleOverrides,
            onDismiss = { editingQuestion = null },
            onNotify = onNotify,
            onSave = { lvl, chapId, subId, qType, diff, pts, prmpt, opts, corr, img, hnt, exp ->
                onUpdateQuestion(target.id, lvl, chapId, subId, qType, diff, pts, prmpt, opts, corr, img, hnt, exp)
                editingQuestion = null
            }
        )
    }

    deletingQuestion?.let { target ->
        val isSysDelete = QuestionBank.isSystemQuestionId(target.id)
        AlertDialog(
            onDismissRequest = { deletingQuestion = null },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (isSysDelete) "Hapus Soal Sistem dari Daftar?" else "Hapus Soal dari Database?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isSysDelete) {
                            "Soal bawaan sistem ini akan disembunyikan dari Daftar Soal, Latihan, Kuis, dan Ulangan setelah sinkronisasi:"
                        } else {
                            "Soal ini akan dihapus permanen dari penyimpanan lokal & cloud setelah sinkronisasi:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                        MathText(
                            text = target.prompt,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteQuestion(target.id)
                        deletingQuestion = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_question_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingQuestion = null }) {
                    Text("Batal")
                }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.FilterList, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Daftar Soal Database (${allBankQuestions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Cari teks soal, pilihan, atau pembahasan") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Bersihkan pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_bank_search_input")
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = filterLevel == null,
                            onClick = {
                                filterLevel = null
                                filterSubChapterId = ""
                            },
                            label = { Text("Semua", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_bank_filter_level_all")
                        )
                        ClassLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = filterLevel == lvl,
                                onClick = {
                                    filterLevel = lvl
                                    filterSubChapterId = ""
                                },
                                label = { Text(lvl.code, maxLines = 1) },
                                modifier = Modifier.weight(1f).testTag("admin_bank_filter_level_${lvl.code.lowercase()}")
                            )
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = subChapterFilterExpanded,
                        onExpandedChange = { subChapterFilterExpanded = !subChapterFilterExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val activeSub = subChapterLookup[activeSubChapterFilterId]
                        OutlinedTextField(
                            value = activeSub?.let { "${it.title} (${it.classLevel.code})" } ?: "Semua Sub Bab (${filterableSubChapters.size})",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text("Filter Sub Bab") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = subChapterFilterExpanded)
                            },
                            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("admin_bank_filter_subchapter_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = subChapterFilterExpanded,
                            onDismissRequest = { subChapterFilterExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Semua Sub Bab",
                                        fontWeight = if (activeSubChapterFilterId.isBlank()) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    filterSubChapterId = ""
                                    subChapterFilterExpanded = false
                                }
                            )
                            filterableSubChapters.forEach { sub ->
                                val countInSub = allBankQuestions.count { it.subChapterId == sub.id }
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "${sub.title} ($countInSub)",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (sub.id == activeSubChapterFilterId) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sub.classLevel.label} • ${sub.chapterTitle}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    },
                                    onClick = {
                                        filterSubChapterId = sub.id
                                        subChapterFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = filterSource == null,
                            onClick = { filterSource = null },
                            label = { Text("Semua (${allBankQuestions.size})", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_bank_filter_source_all")
                        )
                        val adminCount = allBankQuestions.count { !QuestionBank.isSystemQuestionId(it.id) }
                        val sysCount = allBankQuestions.size - adminCount
                        FilterChip(
                            selected = filterSource == "ADMIN",
                            onClick = { filterSource = "ADMIN" },
                            label = { Text("Admin ($adminCount)", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_bank_filter_source_admin")
                        )
                        FilterChip(
                            selected = filterSource == "SYSTEM",
                            onClick = { filterSource = "SYSTEM" },
                            label = { Text("Sistem ($sysCount)", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_bank_filter_source_system")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = filterType == null,
                                onClick = { filterType = null },
                                label = { Text("Semua Jenis", maxLines = 1) }
                            )
                        }
                        items(QuestionType.entries) { type ->
                            FilterChip(
                                selected = filterType == type,
                                onClick = { filterType = type },
                                label = { Text(questionTypeDisplayLabel(type), maxLines = 1) }
                            )
                        }
                    }

                    if (totalCount > 0) {
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Menampilkan ${startIdx + 1}–$endIdx dari $totalCount soal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(10, 20, 50).forEach { sizeOption ->
                                    FilterChip(
                                        selected = pageSize == sizeOption,
                                        onClick = { pageSize = sizeOption },
                                        label = { Text("$sizeOption", maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (allBankQuestions.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Quiz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("Belum Ada Soal di Database", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Tambahkan soal secara manual, copas, atau upload file di tab Input Soal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (pagedQuestions.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "Tidak ada soal yang cocok dengan filter atau kata kunci pencarian.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(pagedQuestions, key = { it.id }) { q ->
                val resolvedSub = subChapterLookup[q.subChapterId]
                val qType = QuestionType.fromString(q.questionType)
                val diff = DifficultyLevel.fromString(q.difficultyLevel)
                val letters = listOf("A", "B", "C", "D", "E")
                val correctSet = q.correctIndices.map { it.toInt() }.toSet()
                val isSystemQ = QuestionBank.isSystemQuestionId(q.id)
                val isOverriddenSys = isSystemQ && q.id in adminQuestionIds
                val sourceLabel = when {
                    isOverriddenSys -> "Sistem • Diedit"
                    isSystemQ -> "Sistem"
                    else -> "Admin"
                }

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = if (isSystemQ) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        shape = MaterialTheme.shapes.small
                                    ) {
                                        Text(
                                            text = sourceLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSystemQ) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = "Kelas ${q.classLevel} • ${questionTypeDisplayLabel(qType)} • ${q.points} pt",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "${diff.label} • " + (resolvedSub?.let { "${it.title} (${it.chapterTitle})" } ?: "Sub Bab ID: ${q.subChapterId}"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { editingQuestion = q },
                                    modifier = Modifier.testTag("admin_bank_edit_question_${q.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit soal",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { deletingQuestion = q },
                                    modifier = Modifier.testTag("admin_bank_delete_question_${q.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Hapus soal",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        MathText(
                            text = q.prompt,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )

                        if (q.imageUri.isNotBlank()) {
                            ZoomableMediaImage(
                                imageUri = q.imageUri,
                                contentDescription = "Gambar soal",
                                title = "Gambar Soal",
                                showZoomHint = true,
                                tagName = "admin_bank_question_image_${q.id}"
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            q.options.forEachIndexed { idx, rawOpt ->
                                val isCorrect = idx in correctSet
                                val prefix = if (qType == QuestionType.BENAR_SALAH) "" else "${letters.getOrElse(idx) { "${idx + 1}" }}. "
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (isCorrect) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    },
                                    border = if (isCorrect) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OptionContentView(
                                            rawOption = rawOpt,
                                            prefix = prefix,
                                            textStyle = MaterialTheme.typography.bodySmall,
                                            textColor = if (isCorrect) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            optionLabelForZoom = "Opsi ${letters.getOrElse(idx) { "${idx + 1}" }}"
                                        )
                                        if (isCorrect) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Kunci jawaban benar",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (q.explanation.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Pembahasan:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    MathText(
                                        text = q.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (totalPages > 1) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { if (safePage > 1) currentPage = safePage - 1 },
                                enabled = safePage > 1,
                                modifier = Modifier.testTag("admin_bank_prev_page")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Halaman sebelumnya", modifier = Modifier.size(18.dp))
                                Text("Prev")
                            }
                            Text(
                                text = "Hal. $safePage / $totalPages",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { if (safePage < totalPages) currentPage = safePage + 1 },
                                enabled = safePage < totalPages,
                                modifier = Modifier.testTag("admin_bank_next_page")
                            ) {
                                Text("Next")
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Halaman berikutnya", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun questionTypeDisplayLabel(type: QuestionType): String = when (type) {
    QuestionType.PILIHAN_GANDA -> "Pilihan Ganda"
    QuestionType.KOMPLEKS -> "PG Kompleks"
    QuestionType.BENAR_SALAH -> "Benar / Salah"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditQuestionDialog(
    question: PhysicsQuestionDoc,
    materials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var classLevel by remember(question.id) { mutableStateOf(ClassLevel.fromCode(question.classLevel)) }

    val subChaptersForClass: List<PhysicsSubChapter> = remember(classLevel, materials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(materials, chapterTitleOverrides)
            .filter { it.classLevel == classLevel && it.title.isNotBlank() }
    }

    var selectedSubChapterId by remember(question.id) { mutableStateOf(question.subChapterId) }
    var subChapterMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(classLevel, subChaptersForClass) {
        if (subChaptersForClass.isNotEmpty() && subChaptersForClass.none { it.id == selectedSubChapterId }) {
            selectedSubChapterId = subChaptersForClass.first().id
        }
    }
    val selectedSubChapter = remember(selectedSubChapterId, subChaptersForClass) {
        subChaptersForClass.firstOrNull { it.id == selectedSubChapterId }
    }

    var questionType by remember(question.id) { mutableStateOf(QuestionType.fromString(question.questionType)) }
    var prompt by remember(question.id) { mutableStateOf(question.prompt) }
    var imageUri by remember(question.id) { mutableStateOf(question.imageUri) }

    val decodedInitialOptions = remember(question.id) {
        (0 until 5).map { idx ->
            val raw = question.options.getOrNull(idx).orEmpty()
            QuestionOptionCodec.decode(raw)
        }
    }
    val optionTexts = remember(question.id) {
        mutableStateListOf<String>().apply {
            if (questionType == QuestionType.BENAR_SALAH) {
                addAll(listOf("", "", "", "", ""))
            } else {
                addAll(decodedInitialOptions.map { it.text })
            }
        }
    }
    val optionImageUris = remember(question.id) {
        mutableStateListOf<String>().apply {
            if (questionType == QuestionType.BENAR_SALAH) {
                addAll(listOf("", "", "", "", ""))
            } else {
                addAll(decodedInitialOptions.map { it.imageUri })
            }
        }
    }
    val expandedOptionImage = remember(question.id) {
        mutableStateListOf<Boolean>().apply {
            if (questionType == QuestionType.BENAR_SALAH) {
                addAll(listOf(false, false, false, false, false))
            } else {
                addAll(decodedInitialOptions.map { it.hasImage })
            }
        }
    }
    var selectedCorrect by remember(question.id) {
        mutableStateOf(
            question.correctIndices.map { it.toInt() }.toSet().ifEmpty { setOf(0) }
        )
    }
    var pointsStr by remember(question.id) { mutableStateOf(question.points.toString()) }
    var hint by remember(question.id) { mutableStateOf(question.hint) }
    var explanation by remember(question.id) { mutableStateOf(question.explanation) }

    val parsedPoints = (pointsStr.toIntOrNull() ?: 10).coerceIn(5, 100)
    val autoDifficulty = when {
        parsedPoints <= 15 -> DifficultyLevel.MUDAH
        parsedPoints <= 25 -> DifficultyLevel.SEDANG
        else -> DifficultyLevel.SULIT
    }

    val indexedNonBlankOptions = (0 until 5).mapNotNull { idx ->
        val encoded = QuestionOptionCodec.encode(optionTexts[idx], optionImageUris[idx])
        if (encoded.isNotBlank()) idx to encoded else null
    }
    val remappedCorrectIndices = if (questionType == QuestionType.BENAR_SALAH) {
        selectedCorrect.filter { it in 0..1 }.sorted().ifEmpty { listOf(0) }
    } else {
        indexedNonBlankOptions.mapIndexedNotNull { newIdx, (origIdx, _) ->
            if (origIdx in selectedCorrect) newIdx else null
        }
    }
    val isOptionsReady = if (questionType == QuestionType.BENAR_SALAH) true else indexedNonBlankOptions.size >= 2
    val isCorrectReady = if (questionType == QuestionType.KOMPLEKS) {
        remappedCorrectIndices.size in 2..3
    } else {
        remappedCorrectIndices.size == 1
    }

    val letters = listOf("A", "B", "C", "D", "E")

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        title = { Text("Edit Soal (${classLevel.label})") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Tingkat Kelas", style = MaterialTheme.typography.labelLarge)
                ClassSelectorRow(
                    selected = classLevel,
                    onSelect = {
                        classLevel = it
                        subChapterMenuExpanded = false
                    }
                )

                Text("Sub Bab", style = MaterialTheme.typography.labelLarge)
                ExposedDropdownMenuBox(
                    expanded = subChapterMenuExpanded,
                    onExpandedChange = {
                        if (subChaptersForClass.isNotEmpty()) {
                            subChapterMenuExpanded = !subChapterMenuExpanded
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val displaySubChapter = selectedSubChapter?.let { sub ->
                        "${sub.title} (${sub.chapterTitle})"
                    } ?: "Sub Bab ID: $selectedSubChapterId"
                    OutlinedTextField(
                        value = displaySubChapter,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Pilih Sub Bab (${classLevel.label})") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = subChapterMenuExpanded)
                        },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("edit_question_subchapter_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = subChapterMenuExpanded,
                        onDismissRequest = { subChapterMenuExpanded = false }
                    ) {
                        subChaptersForClass.forEach { sub ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (sub.id == selectedSubChapterId) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sub.chapterTitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                onClick = {
                                    selectedSubChapterId = sub.id
                                    subChapterMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Text("Jenis Soal", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuestionType.entries.forEach { t ->
                        FilterChip(
                            selected = questionType == t,
                            onClick = {
                                questionType = t
                                selectedCorrect = when (t) {
                                    QuestionType.KOMPLEKS -> if (selectedCorrect.size in 2..3) selectedCorrect else setOf(0, 1)
                                    QuestionType.BENAR_SALAH -> setOf(selectedCorrect.firstOrNull()?.coerceIn(0, 1) ?: 0)
                                    QuestionType.PILIHAN_GANDA -> setOf(selectedCorrect.firstOrNull() ?: 0)
                                }
                            },
                            label = { Text(t.name.replace('_', ' '), maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Soal / Teks Pertanyaan *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_question_prompt_input")
                )

                if (LatexEngine.containsLatexSyntax(prompt)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            MathText(text = prompt, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                CloudMediaUploadSection(
                    mediaUri = imageUri,
                    onMediaUriChange = { imageUri = it },
                    isVideo = false,
                    fieldLabel = "Gambar Soal — URL / Google Drive (Opsional)",
                    pickButtonLabel = "Pilih Gambar Soal",
                    onNotify = onNotify,
                    testTagPrefix = "edit_question_image",
                    showImagePreview = true,
                    driveFolder = DriveMediaFolder.SOAL,
                    classLevelCode = classLevel.code
                )

                if (questionType == QuestionType.BENAR_SALAH) {
                    Text("Kunci Jawaban (Benar / Salah):", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Benar", "Salah").forEachIndexed { idx, lbl ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = idx in selectedCorrect,
                                    onClick = { selectedCorrect = setOf(idx) }
                                )
                                Text(lbl)
                            }
                        }
                    }
                } else {
                    Text(
                        text = if (questionType == QuestionType.KOMPLEKS) {
                            "Option A–E & Kunci (centang 2–3 benar):"
                        } else {
                            "Option A–E & Kunci (pilih 1 benar):"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                    for (i in 0 until 5) {
                        val hasOptImg = optionImageUris[i].isNotBlank()
                        val isImgExpanded = expandedOptionImage[i]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (questionType == QuestionType.KOMPLEKS) {
                                    Checkbox(
                                        checked = i in selectedCorrect,
                                        onCheckedChange = { checked ->
                                            selectedCorrect = if (checked) {
                                                if (selectedCorrect.size < 3) selectedCorrect + i else selectedCorrect
                                            } else {
                                                selectedCorrect - i
                                            }
                                        }
                                    )
                                } else {
                                    RadioButton(
                                        selected = i in selectedCorrect,
                                        onClick = { selectedCorrect = setOf(i) }
                                    )
                                }
                                OutlinedTextField(
                                    value = optionTexts[i],
                                    onValueChange = { optionTexts[i] = it },
                                    label = {
                                        Text(
                                            if (hasOptImg) "Option ${letters[i]} (opsional)"
                                            else "Option ${letters[i]}"
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { expandedOptionImage[i] = !isImgExpanded },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "Gambar option ${letters[i]}",
                                        tint = if (hasOptImg || isImgExpanded) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (isImgExpanded) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth().padding(start = 32.dp)
                                ) {
                                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        CloudMediaUploadSection(
                                            mediaUri = optionImageUris[i],
                                            onMediaUriChange = { optionImageUris[i] = it },
                                            isVideo = false,
                                            fieldLabel = "URL Gambar Option ${letters[i]}",
                                            pickButtonLabel = "Gambar ${letters[i]}",
                                            onNotify = onNotify,
                                            testTagPrefix = "edit_option_${letters[i].lowercase()}_image",
                                            showImagePreview = true,
                                            driveFolder = DriveMediaFolder.SOAL,
                                            classLevelCode = classLevel.code
                                        )
                                        if (hasOptImg) {
                                            TextButton(
                                                onClick = {
                                                    optionImageUris[i] = ""
                                                    expandedOptionImage[i] = false
                                                },
                                                modifier = Modifier.align(Alignment.End)
                                            ) {
                                                Text("Hapus Gambar ${letters[i]}", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pointsStr,
                    onValueChange = { pointsStr = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Skor / Poin Soal (5–100)") },
                    supportingText = { Text("Kategori otomatis: ${autoDifficulty.label}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_question_score_input")
                )

                OutlinedTextField(
                    value = hint,
                    onValueChange = { hint = it },
                    label = { Text("Petunjuk / Hint (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text("Pembahasan (Opsional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_question_explanation_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetChapterId = selectedSubChapter?.chapterId ?: question.chapterId
                    val targetSubId = selectedSubChapter?.id ?: question.subChapterId
                    val finalOpts = if (questionType == QuestionType.BENAR_SALAH) {
                        listOf("Benar", "Salah")
                    } else {
                        indexedNonBlankOptions.map { it.second }
                    }
                    onSave(
                        classLevel,
                        targetChapterId,
                        targetSubId,
                        questionType,
                        autoDifficulty,
                        parsedPoints,
                        prompt,
                        finalOpts,
                        remappedCorrectIndices,
                        imageUri,
                        hint,
                        explanation
                    )
                },
                enabled = prompt.trim().isNotBlank() && isOptionsReady && isCorrectReady,
                modifier = Modifier.testTag("edit_question_save_button")
            ) {
                Text("Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
