package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccessPolicy
import com.example.data.CurriculumCatalog
import com.example.data.InteractiveWidgetType
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestion
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.StudentSession
import com.example.data.StudyNote
import com.example.data.UserProgress
import com.example.ui.components.ElectricCircuitWidget
import com.example.ui.components.HydrostaticPressureSimWidget
import com.example.ui.components.KinematicsGlbbSimWidget
import com.example.ui.components.LatexDisplayFormulaBox
import com.example.ui.components.MaterialImageCard
import com.example.ui.components.MaterialVideoCard
import com.example.ui.components.MathText
import com.example.ui.components.NewtonForceSimulatorWidget
import com.example.ui.components.OptionContentView
import com.example.ui.components.SimulationLinkCard
import com.example.ui.components.VernierCaliperSimWidget
import com.example.ui.components.WaveOscillationSimWidget
import com.example.ui.theme.StudyTheme
import com.example.ui.theme.SuccessGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MateriDetailScreen(
    subChapterId: String,
    progressState: UiState<UserProgress>,
    notesState: UiState<List<StudyNote>>,
    adminMaterials: List<PhysicsMaterialDoc>,
    adminQuestions: List<PhysicsQuestion>,
    hiddenSystemQuestionIds: Set<String> = emptySet(),
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    isAdmin: Boolean,
    studentSession: StudentSession,
    onRequestNisLogin: () -> Unit,
    onBack: () -> Unit,
    onMarkCompleted: (String) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onSaveNote: (String, String, String) -> Unit,
    onStartLatihan: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val allSubChapters = remember(adminMaterials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(adminMaterials, chapterTitleOverrides)
    }
    val subChapter = remember(subChapterId, allSubChapters) {
        allSubChapters.firstOrNull { it.id == subChapterId }
    }
    if (subChapter == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Sub bab tidak ditemukan.")
            Button(onClick = onBack) { Text("Kembali") }
        }
        return
    }

    val canAccess = AccessPolicy.canAccessSubChapter(subChapter, allSubChapters, isAdmin, studentSession)
    val lockReason = AccessPolicy.lockReasonForSubChapter(subChapter, allSubChapters, isAdmin, studentSession)
    val semantic = StudyTheme.colors
    val progress = (progressState as? UiState.Success)?.data
    val isCompleted = subChapter.id in progress?.completedModuleIds.orEmpty()
    val isBookmarked = subChapter.id in progress?.bookmarkedModuleIds.orEmpty()

    val existingNote = (notesState as? UiState.Success)?.data?.firstOrNull { it.moduleId == subChapter.id }
    var noteText by remember(subChapter.id) { mutableStateOf(existingNote?.content.orEmpty()) }
    LaunchedEffect(existingNote?.content) {
        if (existingNote != null && noteText.isEmpty()) {
            noteText = existingNote.content
        }
    }

    val quickCheckQuestion = remember(subChapter.id, adminQuestions, hiddenSystemQuestionIds) {
        QuestionBank.questionsForSubChapter(
            subChapterId = subChapter.id,
            extra = adminQuestions,
            hiddenSystemIds = hiddenSystemQuestionIds
        ).firstOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(subChapter.title, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${subChapter.classLevel.label} • ${subChapter.chapterTitle}",
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (canAccess) {
                        IconButton(onClick = { onToggleBookmark(subChapter.id) }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = stringResource(R.string.materi_bookmark_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        if (!canAccess) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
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
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Materi Terkunci",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = lockReason ?: "Anda belum memiliki akses ke bab ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!studentSession.isActiveStudent) {
                            Button(
                                onClick = onRequestNisLogin,
                                modifier = Modifier.fillMaxWidth().testTag("detail_gate_nis_button")
                            ) {
                                Text("Masuk dengan NIS Siswa Aktif")
                            }
                        }
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Kembali")
                        }
                    }
                }
            }
            return@Scaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Image Media — always displayed right at the top after the sub-chapter title
            if (subChapter.imageUri.isNotBlank()) {
                item {
                    MaterialImageCard(imageUri = subChapter.imageUri, title = subChapter.title)
                }
            }

            // Concept Card (only render if any optional/concept content exists)
            val hasConceptContent = subChapter.summary.isNotBlank() ||
                subChapter.contentBody.isNotBlank() ||
                subChapter.formula.isNotBlank() ||
                subChapter.keyPoint.isNotBlank() ||
                subChapter.exampleDetail.isNotBlank()
            if (hasConceptContent) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (subChapter.summary.isNotBlank()) {
                                MathText(
                                    text = subChapter.summary,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (subChapter.contentBody.isNotBlank()) {
                                MathText(
                                    text = subChapter.contentBody,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (subChapter.formula.isNotBlank()) {
                                LatexDisplayFormulaBox(
                                    latex = subChapter.formula,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (subChapter.keyPoint.isNotBlank()) {
                                Surface(color = semantic.marigoldContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = semantic.marigoldAccent)
                                        MathText(
                                            text = subChapter.keyPoint,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = semantic.onMarigoldContainer
                                        )
                                    }
                                }
                            }
                            if (subChapter.exampleDetail.isNotBlank()) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Contoh Soal & Penerapan:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        MathText(
                                            text = subChapter.exampleDetail,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Video Media
            if (subChapter.videoUri.isNotBlank()) {
                item {
                    MaterialVideoCard(videoUri = subChapter.videoUri)
                }
            }

            // External Simulation Link
            if (subChapter.simulationUrl.isNotBlank()) {
                item {
                    SimulationLinkCard(simulationUrl = subChapter.simulationUrl)
                }
            }

            // Built-in Physics Interactive Simulator
            if (subChapter.widgetType != InteractiveWidgetType.NONE) {
                item {
                    when (subChapter.widgetType) {
                        InteractiveWidgetType.VERNIER_CALIPER_SIM -> VernierCaliperSimWidget()
                        InteractiveWidgetType.KINEMATICS_GLBB_SIM -> KinematicsGlbbSimWidget()
                        InteractiveWidgetType.NEWTON_FORCE_SIM -> NewtonForceSimulatorWidget()
                        InteractiveWidgetType.HYDROSTATIC_PRESSURE_SIM -> HydrostaticPressureSimWidget()
                        InteractiveWidgetType.WAVE_OSCILLATION_SIM -> WaveOscillationSimWidget()
                        InteractiveWidgetType.ELECTRIC_CIRCUIT_SIM -> ElectricCircuitWidget()
                        InteractiveWidgetType.NONE -> Unit
                    }
                }
            }

            // Inline Quick Check
            if (quickCheckQuestion != null) {
                item {
                    InlineQuickCheckCard(question = quickCheckQuestion)
                }
            }

            // Mark Complete + Launch Practice
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onMarkCompleted(subChapter.id) },
                        enabled = !isCompleted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCompleted) SuccessGreen else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("mark_complete_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isCompleted) stringResource(R.string.materi_already_done) else stringResource(R.string.materi_mark_done))
                    }

                    Button(
                        onClick = { onStartLatihan(subChapter.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier.fillMaxWidth().testTag("detail_start_latihan")
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Latihan Soal Sub Bab Ini")
                    }
                }
            }

            // Study Notes
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.materi_notes_title), style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            placeholder = { Text(stringResource(R.string.materi_notes_hint)) },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("study_note_input")
                        )
                        Button(
                            onClick = { onSaveNote(subChapter.id, subChapter.title, noteText) },
                            enabled = noteText.isNotBlank(),
                            modifier = Modifier.align(Alignment.End).testTag("save_note_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.materi_notes_save))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineQuickCheckCard(question: PhysicsQuestion) {
    var selected by remember(question.id) { mutableStateOf<Set<Int>>(emptySet()) }
    var checked by remember(question.id) { mutableStateOf(false) }
    val semantic = StudyTheme.colors

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.materi_inline_check_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            if (question.imageUri.isNotBlank()) {
                MaterialImageCard(imageUri = question.imageUri, title = question.topicTag)
            }
            MathText(
                text = question.prompt,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )

            question.options.forEachIndexed { idx, opt ->
                val isSelected = idx in selected
                val isCorrectOpt = idx in question.correctIndices
                val (bg, fg) = when {
                    checked && isCorrectOpt -> semantic.successContainer to semantic.onSuccessContainer
                    checked && isSelected && !isCorrectOpt -> semantic.errorContainer to semantic.onErrorContainer
                    isSelected -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f) to MaterialTheme.colorScheme.onSurface
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = bg,
                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !checked) {
                            selected = when (question.questionType) {
                                QuestionType.KOMPLEKS -> if (idx in selected) selected - idx else if (selected.size < 3) selected + idx else selected
                                else -> setOf(idx)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (question.questionType == QuestionType.KOMPLEKS) {
                            Checkbox(checked = isSelected, onCheckedChange = null)
                        } else {
                            RadioButton(selected = isSelected, onClick = null)
                        }
                        OptionContentView(
                            rawOption = opt,
                            prefix = "",
                            textStyle = MaterialTheme.typography.bodyMedium,
                            textColor = fg,
                            optionLabelForZoom = "Opsi ${idx + 1}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!checked) {
                Button(
                    onClick = { checked = true },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.latihan_check_answer))
                }
            } else {
                val isRight = question.isCorrectSelection(selected)
                val resBg = if (isRight) semantic.successContainer else semantic.errorContainer
                val resFg = if (isRight) semantic.onSuccessContainer else semantic.onErrorContainer
                Surface(
                    color = resBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isRight) "Benar!" else "Belum tepat",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isRight) semantic.successAccent else semantic.errorAccent
                        )
                        MathText(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = resFg
                        )
                    }
                }
            }
        }
    }
}
