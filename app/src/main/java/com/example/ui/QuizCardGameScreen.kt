package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AccessPolicy
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestion
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.StudentSession
import com.example.ui.components.MathText
import com.example.ui.components.OptionContentView
import com.example.ui.components.ZoomableMediaImage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MarigoldAmber
import com.example.ui.theme.StudyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizCardGameScreen(
    state: CardQuizState,
    isAdmin: Boolean,
    studentSession: StudentSession,
    adminMaterials: List<PhysicsMaterialDoc> = emptyList(),
    adminQuestions: List<PhysicsQuestion> = emptyList(),
    hiddenSystemQuestionIds: Set<String> = emptySet(),
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    onRequestNisLogin: () -> Unit,
    onOpenMateriTab: () -> Unit,
    onEnsureInitialized: () -> Unit,
    onSelectClassFilter: (ClassLevel?) -> Unit,
    onSelectChapterFilter: (String?) -> Unit = {},
    onSelectSubChapterFilter: (String?) -> Unit = {},
    onResetTopicFilters: () -> Unit = {},
    onOpenCard: (Int) -> Unit,
    onDismissCard: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onToggleHint: () -> Unit,
    onSubmitCard: () -> Unit,
    onReshuffle: () -> Unit,
    onSaveScore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canPlayQuiz = AccessPolicy.canAccessQuiz(isAdmin, studentSession)
    val semantic = StudyTheme.colors

    if (!canPlayQuiz) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = semantic.marigoldAccent,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Kuis 30 Kartu Khusus Siswa Aktif",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Mode Tamu hanya dapat mengakses materi Bab 1 tiap kelas dan latihannya. Masuk menggunakan NIS yang terdaftar di database sekolah untuk membuka permainan Kuis 30 Kartu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRequestNisLogin,
                        modifier = Modifier.fillMaxWidth().testTag("quiz_gate_nis_button")
                    ) {
                        Text("Masuk dengan NIS Siswa Aktif")
                    }
                    OutlinedButton(
                        onClick = onOpenMateriTab,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buka Materi Bab 1")
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(canPlayQuiz) {
        onEnsureInitialized()
    }

    val activeIdx = state.activeCardIndex
    val activeCard = activeIdx?.let { state.cards.getOrNull(it) }
    if (activeCard != null) {
        QuizCardQuestionModal(
            card = activeCard,
            showHint = state.showHint,
            onDismiss = onDismissCard,
            onSelectOption = onSelectOption,
            onToggleHint = onToggleHint,
            onSubmit = onSubmitCard
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Header & Live Score Banner (dark teal banner for crisp contrast in both Light and Dark mode)
        Surface(
            color = semantic.heroStart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Style,
                                contentDescription = null,
                                tint = semantic.onHero
                            )
                            Text(
                                text = "Kuis Permainan ${state.cards.size} Kartu",
                                style = MaterialTheme.typography.titleLarge,
                                color = semantic.onHero
                            )
                        }
                        Text(
                            text = "Klik kartu untuk membuka soal. Poin tiap kartu berbeda sesuai level soal!",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onHero.copy(alpha = 0.88f)
                        )
                    }
                    Surface(
                        color = semantic.marigoldContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${state.totalScore}",
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.onMarigoldContainer
                            )
                            Text(
                                text = "POIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.onMarigoldContainer
                            )
                        }
                    }
                }

                val progress = if (state.cards.isEmpty()) 0f else state.answeredCount.toFloat() / state.cards.size
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = MarigoldAmber,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.answeredCount}/${state.cards.size} kartu dibuka  •  ${state.correctCount} benar",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.onHero
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onReshuffle,
                            border = BorderStroke(1.dp, semantic.onHero.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("quiz_reshuffle_button")
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = semantic.onHero,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Acak",
                                color = semantic.onHero,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Button(
                            onClick = onSaveScore,
                            enabled = state.answeredCount > 0 && !state.isSaved,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("quiz_save_score_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (state.isSaved) "Tersimpan" else "Simpan",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Class Level Filter Chips (Admin can filter any class; Active Student is scoped to their classLevel)
        val effectiveClassFilter = if (isAdmin) state.classFilter else studentSession.classLevel
        if (isAdmin) {
            LazyRow(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = state.classFilter == null,
                        onClick = { onSelectClassFilter(null) },
                        label = { Text("Semua Kelas") }
                    )
                }
                items(ClassLevel.entries.size) { i ->
                    val lvl = ClassLevel.entries[i]
                    FilterChip(
                        selected = state.classFilter == lvl,
                        onClick = { onSelectClassFilter(lvl) },
                        label = { Text(lvl.label) }
                    )
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp)
            ) {
                Text(
                    text = "Kuis khusus ${studentSession.classLevel.label} • ${studentSession.fullName} (NIS ${studentSession.nis})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Bab & Sub Bab Filters
        val chapterPackages = remember(effectiveClassFilter, adminMaterials, chapterTitleOverrides) {
            val levels = effectiveClassFilter?.let { listOf(it) } ?: ClassLevel.entries
            levels.flatMap { lvl ->
                CurriculumCatalog.chapterPackagesForClass(lvl, adminMaterials, chapterTitleOverrides)
            }
        }
        val selectedChapter = remember(chapterPackages, state.chapterFilterKey) {
            chapterPackages.firstOrNull { it.packageKey == state.chapterFilterKey }
        }
        val allMergedSubs = remember(adminMaterials, chapterTitleOverrides) {
            CurriculumCatalog.mergeSubChapters(adminMaterials, chapterTitleOverrides)
        }
        val subChapters = remember(allMergedSubs, effectiveClassFilter, selectedChapter) {
            allMergedSubs.filter { sub ->
                val matchesClass = effectiveClassFilter == null || sub.classLevel == effectiveClassFilter
                val matchesChapter = selectedChapter == null || sub.id in selectedChapter.subChapterIds
                matchesClass && matchesChapter
            }
        }
        val selectedSubChapter = remember(subChapters, state.subChapterFilterId) {
            subChapters.firstOrNull { it.id == state.subChapterFilterId }
        }
        val matchingPoolCount = remember(
            effectiveClassFilter,
            selectedChapter,
            selectedSubChapter,
            adminQuestions,
            hiddenSystemQuestionIds
        ) {
            QuestionBank.questionsMatchingFilter(
                classLevel = effectiveClassFilter,
                chapterPackage = selectedChapter,
                subChapterId = selectedSubChapter?.id,
                extra = adminQuestions,
                hiddenSystemIds = hiddenSystemQuestionIds
            ).size
        }

        var chapterExpanded by remember { mutableStateOf(false) }
        var subChapterExpanded by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Dropdown Filter Bab
                ExposedDropdownMenuBox(
                    expanded = chapterExpanded,
                    onExpandedChange = { chapterExpanded = !chapterExpanded },
                    modifier = Modifier.weight(1f)
                ) {
                    val chapterLabelText = when {
                        selectedChapter == null -> "Semua Bab"
                        effectiveClassFilter == null -> "${selectedChapter.classLevel.code} • ${selectedChapter.chapterTitle}"
                        else -> selectedChapter.chapterTitle
                    }
                    OutlinedTextField(
                        value = chapterLabelText,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Filter Bab") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = chapterExpanded) },
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("quiz_chapter_filter_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = chapterExpanded,
                        onDismissRequest = { chapterExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Semua Bab (${chapterPackages.size} bab)") },
                            onClick = {
                                chapterExpanded = false
                                onSelectChapterFilter(null)
                            }
                        )
                        chapterPackages.forEach { pkg ->
                            val qCount = QuestionBank.countQuestionsForChapter(
                                chapterPackage = pkg,
                                extra = adminQuestions,
                                hiddenSystemIds = hiddenSystemQuestionIds
                            )
                            val itemTitle = if (effectiveClassFilter == null) {
                                "${pkg.classLevel.code} • ${pkg.chapterTitle} ($qCount soal)"
                            } else {
                                "${pkg.chapterTitle} ($qCount soal)"
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = itemTitle,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    chapterExpanded = false
                                    onSelectChapterFilter(pkg.packageKey)
                                }
                            )
                        }
                    }
                }

                // Dropdown Filter Sub Bab
                ExposedDropdownMenuBox(
                    expanded = subChapterExpanded,
                    onExpandedChange = { subChapterExpanded = !subChapterExpanded },
                    modifier = Modifier.weight(1f)
                ) {
                    val subLabelText = when {
                        selectedSubChapter == null -> "Semua Sub Bab"
                        effectiveClassFilter == null && selectedChapter == null ->
                            "${selectedSubChapter.classLevel.code} • ${selectedSubChapter.title}"
                        else -> selectedSubChapter.title
                    }
                    OutlinedTextField(
                        value = subLabelText,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Filter Sub Bab") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subChapterExpanded) },
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("quiz_subchapter_filter_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = subChapterExpanded,
                        onDismissRequest = { subChapterExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Semua Sub Bab (${subChapters.size})") },
                            onClick = {
                                subChapterExpanded = false
                                onSelectSubChapterFilter(null)
                            }
                        )
                        subChapters.forEach { sub ->
                            val qCount = QuestionBank.questionsForSubChapter(
                                subChapterId = sub.id,
                                extra = adminQuestions,
                                hiddenSystemIds = hiddenSystemQuestionIds
                            ).size
                            val itemTitle = if (effectiveClassFilter == null && selectedChapter == null) {
                                "${sub.classLevel.code} • ${sub.title} ($qCount soal)"
                            } else {
                                "${sub.title} ($qCount soal)"
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = itemTitle,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    subChapterExpanded = false
                                    onSelectSubChapterFilter(sub.id)
                                }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sumber soal filter: $matchingPoolCount soal unik",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selectedChapter != null || selectedSubChapter != null) {
                    TextButton(
                        onClick = onResetTopicFilters,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.testTag("quiz_reset_topic_filter_button")
                    ) {
                        Text("Reset Bab/Sub Bab", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // 30-Card Grid or Empty State when filtered topic has 0 questions
        if (state.cards.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Belum Ada Soal pada Filter Ini",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Bab atau Sub Bab yang dipilih belum memiliki soal di bank soal. Pilih Bab/Sub Bab lain atau reset filter untuk menampilkan semua kartu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onResetTopicFilters,
                            modifier = Modifier.testTag("quiz_empty_reset_filter_button")
                        ) {
                            Text("Tampilkan Semua Bab")
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = if (maxWidth >= 600.dp) 5 else 3
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(state.cards, key = { idx, item -> "${item.cardNumber}_${item.question.id}_$idx" }) { index, card ->
                        QuizDeckCardTile(
                            card = card,
                            onClick = { onOpenCard(index) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizDeckCardTile(
    card: QuizCardItem,
    onClick: () -> Unit
) {
    val semantic = StudyTheme.colors
    val difficulty = card.question.difficultyLevel

    val (bgColor, contentColor, borderColor) = when {
        card.isAnswered && card.isCorrect -> Triple(
            semantic.successContainer,
            semantic.onSuccessContainer,
            semantic.successAccent
        )
        card.isAnswered && !card.isCorrect -> Triple(
            semantic.errorContainer,
            semantic.onErrorContainer,
            semantic.errorAccent
        )
        difficulty == DifficultyLevel.SULIT -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
        difficulty == DifficultyLevel.SEDANG -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
        else -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    }

    val typeTag = when (card.question.questionType) {
        QuestionType.PILIHAN_GANDA -> "PG 5"
        QuestionType.KOMPLEKS -> "Kompleks"
        QuestionType.BENAR_SALAH -> "B / S"
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .clickable(onClick = onClick)
            .testTag("quiz_card_${card.cardNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${card.cardNumber}",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
                if (card.isAnswered) {
                    Icon(
                        imageVector = if (card.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                        contentDescription = if (card.isCorrect) "Benar" else "Salah",
                        tint = if (card.isCorrect) semantic.successAccent else semantic.errorAccent,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "+${card.question.points}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = difficulty.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = "${card.question.classLevel.label} • $typeTag",
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuizCardQuestionModal(
    card: QuizCardItem,
    showHint: Boolean,
    onDismiss: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onToggleHint: () -> Unit,
    onSubmit: () -> Unit
) {
    val q = card.question
    val semantic = StudyTheme.colors

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Kartu #${card.cardNumber}",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = semantic.marigoldContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "${q.difficultyLevel.label} • +${q.points} Poin",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.onMarigoldContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup kartu")
                    }
                }

                Text(
                    text = "${q.classLevel.label} • ${q.questionType.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )

                MathText(
                    text = q.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (q.imageUri.isNotBlank()) {
                    ZoomableMediaImage(
                        imageUri = q.imageUri,
                        contentDescription = "Gambar soal kartu ${card.cardNumber}",
                        title = "Gambar Kartu #${card.cardNumber}",
                        tagName = "quiz_card_question_image"
                    )
                }

                if (q.questionType == QuestionType.KOMPLEKS) {
                    Text(
                        text = "Pilih 2 atau 3 jawaban yang benar (${card.selectedIndices.size} dipilih):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Options
                val letters = listOf("A", "B", "C", "D", "E")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    q.options.forEachIndexed { idx, opt ->
                        val isSelected = idx in card.selectedIndices
                        val isCorrectOpt = idx in q.correctIndices
                        val (containerColor, textColor, border) = when {
                            card.isAnswered && isCorrectOpt -> Triple(
                                semantic.successContainer,
                                semantic.onSuccessContainer,
                                BorderStroke(1.5.dp, semantic.successAccent)
                            )
                            card.isAnswered && isSelected && !isCorrectOpt -> Triple(
                                semantic.errorContainer,
                                semantic.onErrorContainer,
                                BorderStroke(1.5.dp, semantic.errorAccent)
                            )
                            isSelected -> Triple(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            )
                            else -> Triple(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                MaterialTheme.colorScheme.onSurface,
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            )
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = containerColor,
                            border = border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !card.isAnswered) { onSelectOption(idx) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (q.questionType == QuestionType.KOMPLEKS) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = if (!card.isAnswered) { _ -> onSelectOption(idx) } else null
                                    )
                                } else {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = if (!card.isAnswered) { -> onSelectOption(idx) } else null
                                    )
                                }
                                val prefix = if (q.questionType == QuestionType.BENAR_SALAH) "" else "${letters.getOrElse(idx) { "${idx + 1}" }}. "
                                OptionContentView(
                                    rawOption = opt,
                                    prefix = prefix,
                                    textStyle = MaterialTheme.typography.bodyMedium,
                                    textColor = textColor,
                                    optionLabelForZoom = if (q.questionType == QuestionType.BENAR_SALAH) {
                                        "Opsi ${idx + 1}"
                                    } else {
                                        "Opsi ${letters.getOrElse(idx) { "${idx + 1}" }}"
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (!card.isAnswered && q.hint.isNotBlank()) {
                    TextButton(onClick = onToggleHint) {
                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showHint) "Sembunyikan Petunjuk" else "Lihat Petunjuk")
                    }
                    if (showHint) {
                        Surface(
                            color = semantic.marigoldContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MathText(
                                text = q.hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.onMarigoldContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (card.isAnswered) {
                    val resultBg = if (card.isCorrect) semantic.successContainer else semantic.errorContainer
                    val resultFg = if (card.isCorrect) semantic.onSuccessContainer else semantic.onErrorContainer
                    val resultAccent = if (card.isCorrect) semantic.successAccent else semantic.errorAccent
                    Surface(
                        color = resultBg,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (card.isCorrect) Icons.Rounded.AutoAwesome else Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = resultAccent
                                )
                                Text(
                                    text = if (card.isCorrect) "Tepat! +${card.earnedPoints} Poin Kartu" else "Belum Tepat (+0 Poin)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = resultFg
                                )
                            }
                            if (q.explanation.isNotBlank()) {
                                MathText(
                                    text = "Pembahasan: ${q.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = resultFg
                                )
                            }
                        }
                    }
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Text("Kembali ke Papan Kartu")
                    }
                } else {
                    Button(
                        onClick = onSubmit,
                        enabled = card.selectedIndices.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().testTag("submit_quiz_card_button")
                    ) {
                        Text("Kunci & Periksa Jawaban (+${q.points} Poin)")
                    }
                }
            }
        }
    }
}
