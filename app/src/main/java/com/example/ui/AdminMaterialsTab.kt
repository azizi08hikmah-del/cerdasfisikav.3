package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.CurriculumCatalog.toMaterialDoc
import com.example.data.ImportParsers
import com.example.data.ParsedMaterialInput
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsSubChapter
import com.example.sync.DriveMediaFolder
import com.example.ui.components.CloudMediaUploadSection
import com.example.ui.components.LatexDisplayFormulaBox
import com.example.ui.components.LatexEngine
import com.example.ui.components.MathText

private data class AdminChapterEntry(
    val key: String,
    val number: Int,
    val fullTitle: String,
    val cleanTitle: String,
    val builtInChapterId: String?,
    val customCount: Int
)

@Composable
fun AdminMaterialsTab(
    materials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    onAddMaterial: (ClassLevel, String, String, String, String, String, String, String, String, Int) -> Unit,
    onUpdateMaterial: (String, ClassLevel, String, String, String, String, String, String, String, String, Int) -> Unit,
    onAddMaterialsBatch: (List<ParsedMaterialInput>) -> Unit,
    onDeleteMaterial: (String) -> Unit,
    onUpdateBuiltInChapterTitle: (chapterId: String, newTitle: String, classLevel: ClassLevel, oldChapterTitle: String) -> Unit,
    onRenameCustomChapter: (classLevel: ClassLevel, oldTitle: String, newTitle: String) -> Unit,
    onSaveSubChapterOrder: (classLevel: ClassLevel, chapterOrderKey: String, orderedSubChapterIds: List<String>) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var inputMode by remember { mutableStateOf(BulkInputMode.MANUAL) }
    var classLevel by remember { mutableStateOf(ClassLevel.X) }

    // Manual fields — "Bab $chapterNumber: " is added automatically
    var chapterNumber by remember(classLevel) { mutableIntStateOf(1) }
    var chapterTitle by remember { mutableStateOf("") }
    var subChapterTitle by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var contentBody by remember { mutableStateOf("") }
    var formula by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf("") }
    var videoUri by remember { mutableStateOf("") }
    var simulationUrl by remember { mutableStateOf("") }

    // Edit & Delete dialogs
    var editingChapter by remember { mutableStateOf<AdminChapterEntry?>(null) }
    var editingMaterial by remember { mutableStateOf<PhysicsMaterialDoc?>(null) }
    var deletingMaterial by remember { mutableStateOf<PhysicsMaterialDoc?>(null) }
    var listFilterClass by remember { mutableStateOf<ClassLevel?>(null) }
    var listFilterSource by remember { mutableStateOf<String?>(null) }

    // Copas / Upload fields
    var pasteText by remember { mutableStateOf("") }
    var uploadedText by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf("") }

    val chaptersInClass = remember(classLevel, materials, chapterTitleOverrides) {
        val builtIns = CurriculumCatalog.chaptersForClass(classLevel, chapterTitleOverrides)
        val classMaterials = materials.filter { it.classLevel == classLevel.code }

        val builtInEntries = builtIns.map { ch ->
            val (num, clean) = CurriculumCatalog.extractChapterNumberAndTitle(ch.title, ch.number)
            val matchingCustom = classMaterials.count {
                !CurriculumCatalog.isSystemSubChapterId(it.id) &&
                    it.chapterTitle.trim().equals(ch.title.trim(), ignoreCase = true)
            }
            AdminChapterEntry(
                key = "builtin_${ch.id}",
                number = num,
                fullTitle = ch.title,
                cleanTitle = clean,
                builtInChapterId = ch.id,
                customCount = matchingCustom
            )
        }
        val builtInTitleKeys = builtInEntries.map { it.fullTitle.trim().lowercase() }.toSet()

        val customEntries = classMaterials
            .filter { it.chapterTitle.trim().lowercase() !in builtInTitleKeys }
            .groupBy { it.chapterTitle.trim().lowercase() }
            .values
            .mapIndexed { idx, group ->
                val raw = group.first().chapterTitle.trim()
                val (num, clean) = CurriculumCatalog.extractChapterNumberAndTitle(raw, builtInEntries.size + idx + 1)
                AdminChapterEntry(
                    key = "custom_${classLevel.code}_${raw.lowercase()}",
                    number = num,
                    fullTitle = raw,
                    cleanTitle = clean,
                    builtInChapterId = null,
                    customCount = group.size
                )
            }

        (builtInEntries + customEntries).sortedWith(compareBy({ it.number }, { it.fullTitle }))
    }

    val nextAvailableChapterNumber = remember(chaptersInClass) {
        ((chaptersInClass.maxOfOrNull { it.number } ?: 0) + 1).coerceIn(1, 99)
    }

    val mergedAllSubChapters = remember(materials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(materials, chapterTitleOverrides)
    }

    val subChaptersByOrderKey = remember(mergedAllSubChapters, classLevel, chapterTitleOverrides) {
        mergedAllSubChapters
            .filter { it.classLevel == classLevel }
            .groupBy { sub ->
                CurriculumCatalog.canonicalChapterOrderKey(sub.classLevel, sub.chapterTitle, chapterTitleOverrides)
            }
    }

    val adminMaterialIds = remember(materials) {
        materials.map { it.id }.toSet()
    }

    val mergedAllMaterialDocs = remember(materials, chapterTitleOverrides) {
        CurriculumCatalog.mergedMaterialDocs(materials, chapterTitleOverrides)
    }

    val mergedMaterialDocById = remember(mergedAllMaterialDocs) {
        mergedAllMaterialDocs.associateBy { it.id }
    }

    val filteredListMaterials = remember(mergedAllMaterialDocs, listFilterClass, listFilterSource) {
        mergedAllMaterialDocs.filter { mat ->
            val isSys = CurriculumCatalog.isSystemSubChapterId(mat.id)
            val matchClass = listFilterClass == null || mat.classLevel.equals(listFilterClass!!.code, ignoreCase = true)
            val matchSource = when (listFilterSource) {
                "ADMIN" -> !isSys
                "SYSTEM" -> isSys
                else -> true
            }
            matchClass && matchSource
        }
    }

    var expandedOrderChapterKeys by remember(classLevel) { mutableStateOf(emptySet<String>()) }


    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = ImportParsers.readTextFromUri(context, uri)
            if (!content.isNullOrBlank()) {
                uploadedText = content
                uploadedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "materi.csv"
            } else {
                onNotify("Gagal membaca isi file materi.")
            }
        }
    }
    val createTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val ok = ImportParsers.writeTextToUri(context, uri, ImportParsers.MATERIAL_TEMPLATE_CSV)
            onNotify(if (ok) "Template CSV materi berhasil disimpan." else "Gagal menyimpan template materi.")
        }
    }

    editingChapter?.let { targetChapter ->
        EditChapterTitleDialog(
            classLevel = classLevel,
            chapter = targetChapter,
            onDismiss = { editingChapter = null },
            onSave = { formattedTitle ->
                if (targetChapter.builtInChapterId != null) {
                    onUpdateBuiltInChapterTitle(
                        targetChapter.builtInChapterId,
                        formattedTitle,
                        classLevel,
                        targetChapter.fullTitle
                    )
                } else {
                    onRenameCustomChapter(classLevel, targetChapter.fullTitle, formattedTitle)
                }
                editingChapter = null
            }
        )
    }

    editingMaterial?.let { targetMaterial ->
        EditMaterialDialog(
            material = targetMaterial,
            onDismiss = { editingMaterial = null },
            onNotify = onNotify,
            onSave = { editedLevel, chapTitle, subTitle, sum, body, form, img, vid, sim ->
                onUpdateMaterial(
                    targetMaterial.id,
                    editedLevel,
                    chapTitle,
                    subTitle,
                    sum,
                    body,
                    form,
                    img,
                    vid,
                    sim,
                    targetMaterial.estimatedMinutes.toInt().coerceIn(1, 120)
                )
                editingMaterial = null
            }
        )
    }

    deletingMaterial?.let { targetMaterial ->
        val isSysDelete = CurriculumCatalog.isSystemSubChapterId(targetMaterial.id)
        AlertDialog(
            onDismissRequest = { deletingMaterial = null },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (isSysDelete) "Hapus Materi Sistem dari Daftar?" else "Hapus Materi dari Database?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isSysDelete) {
                            "Materi bawaan sistem ini akan disembunyikan dari daftar Materi, Latihan, dan Kuis siswa setelah sinkronisasi:"
                        } else {
                            "Materi tambahan admin ini akan dihapus permanen dari penyimpanan lokal & cloud setelah sinkronisasi:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Kelas ${targetMaterial.classLevel} • ${targetMaterial.chapterTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = targetMaterial.subChapterTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMaterial(targetMaterial.id)
                        deletingMaterial = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_material_button")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMaterial = null }) {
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
                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Input Materi Fisika (Judul Bab & Sub Bab Wajib)", style = MaterialTheme.typography.titleMedium)
                    }
                    ClassSelectorRow(
                        selected = classLevel,
                        onSelect = {
                            classLevel = it
                            chapterTitle = ""
                        }
                    )
                    InputModeSelectorRow(selected = inputMode, onSelect = { inputMode = it }, tagPrefix = "material_mode")

                    when (inputMode) {
                        BulkInputMode.MANUAL -> {
                            Text(
                                text = "Pilih Bab yang ada atau buat Bab baru (awalan \"Bab $chapterNumber:\" otomatis):",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(chaptersInClass, key = { it.key }) { entry ->
                                    val isSelected = chapterNumber == entry.number &&
                                        chapterTitle.trim().equals(entry.cleanTitle, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            chapterNumber = entry.number
                                            chapterTitle = entry.cleanTitle
                                        },
                                        label = { Text("Bab ${entry.number}: ${entry.cleanTitle}", maxLines = 1) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = chapterNumber == nextAvailableChapterNumber && chapterTitle.isBlank(),
                                        onClick = {
                                            chapterNumber = nextAvailableChapterNumber
                                            chapterTitle = ""
                                        },
                                        label = { Text("+ Bab $nextAvailableChapterNumber Baru", maxLines = 1) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Nomor Bab Otomatis",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { if (chapterNumber > 1) chapterNumber-- },
                                            enabled = chapterNumber > 1,
                                            modifier = Modifier.testTag("admin_bab_number_minus")
                                        ) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi nomor Bab")
                                        }
                                        Text(
                                            text = "Bab $chapterNumber",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        IconButton(
                                            onClick = { if (chapterNumber < 99) chapterNumber++ },
                                            enabled = chapterNumber < 99,
                                            modifier = Modifier.testTag("admin_bab_number_plus")
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Tambah nomor Bab")
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = chapterTitle,
                                onValueChange = { raw ->
                                    val match = Regex("""^\s*bab\s+(\d+)\s*[:.\-]\s*(.*)$""", RegexOption.IGNORE_CASE).matchEntire(raw)
                                    if (match != null) {
                                        match.groupValues[1].toIntOrNull()?.let { parsedNum ->
                                            chapterNumber = parsedNum.coerceIn(1, 99)
                                        }
                                        chapterTitle = match.groupValues[2]
                                    } else {
                                        chapterTitle = raw
                                    }
                                },
                                label = { Text("Judul Bab $chapterNumber * (Wajib, isi judulnya saja)") },
                                prefix = {
                                    Text(
                                        text = "Bab $chapterNumber: ",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                placeholder = { Text("Contoh: Pengukuran & Besaran") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_chapter_title_input")
                            )
                            val previewChapter = remember(chapterNumber, chapterTitle) {
                                CurriculumCatalog.formatChapterTitle(chapterNumber, chapterTitle)
                            }
                            if (previewChapter.isNotBlank()) {
                                Text(
                                    text = "Tampil di menu Materi sebagai: $previewChapter",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            OutlinedTextField(
                                value = subChapterTitle,
                                onValueChange = { subChapterTitle = it },
                                label = { Text("Sub Bab * (Wajib)") },
                                modifier = Modifier.fillMaxWidth().testTag("admin_subchapter_title_input")
                            )
                            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Ringkasan Singkat (Opsional, dukung LaTeX \$...\$)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = contentBody, onValueChange = { contentBody = it }, label = { Text("Isi Penjelasan Materi (Opsional, dukung LaTeX \$...\$)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = formula, onValueChange = { formula = it }, label = { Text("Rumus LaTeX / KaTeX (Opsional, mis. \\frac{F}{A})") }, modifier = Modifier.fillMaxWidth())

                            if (formula.isNotBlank() || LatexEngine.containsLatexSyntax(summary) || LatexEngine.containsLatexSyntax(contentBody)) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Pratinjau Rumus LaTeX / KaTeX:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        if (formula.isNotBlank()) {
                                            LatexDisplayFormulaBox(latex = formula)
                                        }
                                        if (LatexEngine.containsLatexSyntax(summary)) {
                                            MathText(text = summary, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        if (LatexEngine.containsLatexSyntax(contentBody)) {
                                            MathText(text = contentBody, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider()
                            Text("Media Pembelajaran (Opsional • Otomatis Bagikan via Google Drive)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            CloudMediaUploadSection(
                                mediaUri = imageUri,
                                onMediaUriChange = { imageUri = it },
                                isVideo = false,
                                fieldLabel = "URL Gambar / Link Google Drive (Opsional)",
                                pickButtonLabel = "Pilih Gambar",
                                onNotify = onNotify,
                                testTagPrefix = "admin_material_image",
                                showImagePreview = true,
                                driveFolder = DriveMediaFolder.MATERI,
                                classLevelCode = classLevel.code
                            )
                            CloudMediaUploadSection(
                                mediaUri = videoUri,
                                onMediaUriChange = { videoUri = it },
                                isVideo = true,
                                fieldLabel = "Link Video (YouTube/Drive/MP4) (Opsional)",
                                pickButtonLabel = "Pilih Video",
                                onNotify = onNotify,
                                testTagPrefix = "admin_material_video",
                                showImagePreview = false,
                                driveFolder = DriveMediaFolder.MATERI,
                                classLevelCode = classLevel.code
                            )

                            OutlinedTextField(value = simulationUrl, onValueChange = { simulationUrl = it }, label = { Text("Link Simulasi Virtual (Opsional)") }, modifier = Modifier.fillMaxWidth())

                            Button(
                                onClick = {
                                    val formattedChapter = CurriculumCatalog.formatChapterTitle(chapterNumber, chapterTitle)
                                    onAddMaterial(classLevel, formattedChapter, subChapterTitle, summary, contentBody, formula, imageUri, videoUri, simulationUrl, 8)
                                    chapterTitle = ""
                                    subChapterTitle = ""
                                    summary = ""
                                    contentBody = ""
                                    formula = ""
                                    imageUri = ""
                                    videoUri = ""
                                    simulationUrl = ""
                                },
                                enabled = chapterTitle.trim().isNotBlank() && subChapterTitle.trim().isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_add_material_button")
                            ) {
                                Text("Simpan Materi Fisika")
                            }
                        }

                        BulkInputMode.COPAS -> {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Format Copas Materi (pemisah ; atau Tab Excel):\n[Tingkat opsional];Judul Bab*;Sub Bab*;Ringkasan;Isi Materi;Rumus LaTeX;Gambar;Video;Simulasi\nHanya Judul Bab & Sub Bab yang wajib diisi. Jika tanpa awalan \"Bab N:\", sistem menambahkan otomatis.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(ImportParsers.MATERIAL_COPY_PASTE_EXAMPLE))
                                        onNotify("Contoh format copas materi disalin ke clipboard.")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Salin Contoh", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { pasteText = ImportParsers.MATERIAL_COPY_PASTE_EXAMPLE },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Isi Contoh", maxLines = 1)
                                }
                            }
                            OutlinedTextField(
                                value = pasteText,
                                onValueChange = { pasteText = it },
                                label = { Text("Tempel (Copas) Daftar Materi") },
                                minLines = 5,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth().testTag("admin_material_paste_input")
                            )
                            val parsed = remember(pasteText, classLevel) { ImportParsers.parseMaterialsText(pasteText, classLevel) }
                            if (pasteText.isNotBlank()) {
                                Text(
                                    text = "${parsed.items.size} materi valid siap diimpor.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.items.firstOrNull { it.formula.isNotBlank() }?.let { sample ->
                                    LatexDisplayFormulaBox(latex = sample.formula)
                                }
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddMaterialsBatch(parsed.items)
                                    pasteText = ""
                                },
                                enabled = parsed.items.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_material_paste_button")
                            ) {
                                Text("Impor ${parsed.items.size} Materi")
                            }
                        }

                        BulkInputMode.UPLOAD -> {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Format File CSV/TXT Materi:\nTingkat;Judul Bab;Sub Bab;Ringkasan;Isi Materi;Rumus LaTeX;URL Gambar;URL Video;Link Simulasi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { createTemplateLauncher.launch("template_materi_fisika.csv") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Unduh Template Materi (.csv)")
                            }
                            OutlinedButton(
                                onClick = {
                                    openDocLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/csv", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_upload_material_file_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (uploadedFileName.isBlank()) "Pilih File CSV / TXT Materi" else "File: $uploadedFileName")
                            }
                            val parsed = remember(uploadedText, classLevel) { ImportParsers.parseMaterialsText(uploadedText, classLevel) }
                            if (uploadedText.isNotBlank()) {
                                Text(
                                    text = "${parsed.items.size} materi siap diimpor dari file.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddMaterialsBatch(parsed.items)
                                    uploadedText = ""
                                    uploadedFileName = ""
                                },
                                enabled = parsed.items.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_material_file_button")
                            ) {
                                Text("Impor ${parsed.items.size} Materi dari File")
                            }
                        }
                    }
                }
            }
        }

        // Editable Chapter Titles & Sub-Chapter Reordering for the active classLevel (Built-in + Custom)
        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Daftar Bab & Urutan Sub Bab (${classLevel.label})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Ketuk Bab untuk membuka & menggeser urutan sub bab (yang paling atas akan tampil paling atas di siswa). Ketuk ikon pensil untuk edit judul Bab.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    chaptersInClass.forEachIndexed { idx, entry ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        val orderKey = entry.builtInChapterId ?: entry.fullTitle.trim().lowercase()
                        val subsInChapter = subChaptersByOrderKey[orderKey].orEmpty()
                        val isExpanded = entry.key in expandedOrderChapterKeys

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedOrderChapterKeys = if (isExpanded) {
                                            expandedOrderChapterKeys - entry.key
                                        } else {
                                            expandedOrderChapterKeys + entry.key
                                        }
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("admin_expand_chapter_order_${entry.key}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = entry.fullTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = buildString {
                                            append("${subsInChapter.size} sub bab • ")
                                            if (entry.builtInChapterId != null) {
                                                if (entry.customCount > 0) append("Bab Bawaan + ${entry.customCount} admin")
                                                else append("Bab Bawaan")
                                            } else {
                                                append("Bab Tambahan Admin")
                                            }
                                            if (subsInChapter.size > 1) {
                                                append(if (isExpanded) " • Tutup urutan" else " • Atur urutan")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingChapter = entry },
                                        modifier = Modifier.testTag("admin_edit_chapter_${entry.key}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit judul ${entry.fullTitle}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            expandedOrderChapterKeys = if (isExpanded) {
                                                expandedOrderChapterKeys - entry.key
                                            } else {
                                                expandedOrderChapterKeys + entry.key
                                            }
                                        },
                                        modifier = Modifier.testTag("admin_toggle_order_${entry.key}")
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = if (isExpanded) "Tutup daftar sub bab" else "Atur urutan sub bab",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            if (isExpanded) {
                                if (subsInChapter.isEmpty()) {
                                    Text(
                                        text = "Belum ada sub bab pada bab ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
                                    )
                                } else {
                                    ChapterSubChapterReorderList(
                                        chapterKey = "${classLevel.code}|$orderKey",
                                        subChapters = subsInChapter,
                                        overriddenSystemIds = adminMaterialIds,
                                        onCommitOrder = { newOrderedIds ->
                                            onSaveSubChapterOrder(classLevel, orderKey, newOrderedIds)
                                        },
                                        onEditMaterial = { subId ->
                                            editingMaterial = mergedMaterialDocById[subId]
                                                ?: mergedAllSubChapters.firstOrNull { it.id == subId }?.toMaterialDoc()
                                        },
                                        onDeleteMaterial = { subId ->
                                            deletingMaterial = mergedMaterialDocById[subId]
                                                ?: mergedAllSubChapters.firstOrNull { it.id == subId }?.toMaterialDoc()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Daftar Semua Materi Sistem & Admin (${mergedAllMaterialDocs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Materi bawaan sistem maupun tambahan admin dapat diedit atau dihapus langsung dari daftar di bawah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = listFilterClass == null,
                            onClick = { listFilterClass = null },
                            label = { Text("Semua", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_mat_filter_level_all")
                        )
                        ClassLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = listFilterClass == lvl,
                                onClick = { listFilterClass = lvl },
                                label = { Text(lvl.code, maxLines = 1) },
                                modifier = Modifier.weight(1f).testTag("admin_mat_filter_level_${lvl.code.lowercase()}")
                            )
                        }
                    }
                    val adminOnlyCount = mergedAllMaterialDocs.count { !CurriculumCatalog.isSystemSubChapterId(it.id) }
                    val systemOnlyCount = mergedAllMaterialDocs.size - adminOnlyCount
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = listFilterSource == null,
                            onClick = { listFilterSource = null },
                            label = { Text("Semua (${mergedAllMaterialDocs.size})", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_mat_filter_source_all")
                        )
                        FilterChip(
                            selected = listFilterSource == "ADMIN",
                            onClick = { listFilterSource = "ADMIN" },
                            label = { Text("Admin ($adminOnlyCount)", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_mat_filter_source_admin")
                        )
                        FilterChip(
                            selected = listFilterSource == "SYSTEM",
                            onClick = { listFilterSource = "SYSTEM" },
                            label = { Text("Sistem ($systemOnlyCount)", maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("admin_mat_filter_source_system")
                        )
                    }
                }
            }
        }
        if (filteredListMaterials.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        text = "Tidak ada materi yang cocok dengan filter kelas/sumber saat ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredListMaterials, key = { it.id }) { mat ->
                val isSysMat = CurriculumCatalog.isSystemSubChapterId(mat.id)
                val isOverriddenSys = isSysMat && mat.id in adminMaterialIds
                val sourceBadgeText = when {
                    isOverriddenSys -> "Sistem • Diedit"
                    isSysMat -> "Materi Sistem"
                    else -> "Materi Admin"
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = if (isSysMat) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = sourceBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSysMat) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "Kelas ${mat.classLevel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = mat.chapterTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(mat.subChapterTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (mat.summary.isNotBlank()) {
                                MathText(
                                    text = mat.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (mat.formula.isNotBlank()) {
                                MathText(
                                    text = mat.formula,
                                    forceMathBlock = true,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { editingMaterial = mat },
                                modifier = Modifier.testTag("admin_edit_material_${mat.id}")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${mat.subChapterTitle}", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { deletingMaterial = mat },
                                modifier = Modifier.testTag("admin_delete_material_${mat.id}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus ${mat.subChapterTitle}", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChapterSubChapterReorderList(
    chapterKey: String,
    subChapters: List<PhysicsSubChapter>,
    overriddenSystemIds: Set<String>,
    onCommitOrder: (List<String>) -> Unit,
    onEditMaterial: (String) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val workingList = remember(chapterKey) { mutableStateListOf<PhysicsSubChapter>() }
    val rowHeights = remember(chapterKey) { mutableStateMapOf<String, Float>() }
    var draggedItemId by remember(chapterKey) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(chapterKey) { mutableFloatStateOf(0f) }

    val latestSubChapters by rememberUpdatedState(subChapters)
    val latestOnCommit by rememberUpdatedState(onCommitOrder)

    LaunchedEffect(subChapters, draggedItemId) {
        if (draggedItemId == null) {
            workingList.clear()
            workingList.addAll(subChapters)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (workingList.size > 1) {
            Text(
                text = "Geser ikon garis (=) ke atas/bawah atau tekan tombol panah untuk mengatur urutan tampil di siswa.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        workingList.forEachIndexed { idx, sub ->
            key(sub.id) {
                val isDragging = draggedItemId == sub.id
                val isFirst = idx == 0
                val isLast = idx == workingList.lastIndex

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isDragging) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else if (isFirst) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                    },
                    border = BorderStroke(
                        width = if (isDragging) 1.5.dp else 1.dp,
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.primary
                        } else if (isFirst) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        }
                    ),
                    tonalElevation = if (isDragging) 6.dp else 0.dp,
                    shadowElevation = if (isDragging) 6.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 10f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = if (isDragging) 1.02f else 1f
                            scaleY = if (isDragging) 1.02f else 1f
                        }
                        .onGloballyPositioned { coords ->
                            rowHeights[sub.id] = coords.size.height.toFloat()
                        }
                        .testTag("admin_reorder_sub_row_${sub.id}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (workingList.size > 1) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .pointerInput(sub.id) {
                                            detectVerticalDragGestures(
                                                onDragStart = {
                                                    draggedItemId = sub.id
                                                    dragOffsetY = 0f
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onVerticalDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount
                                                    val rowGapPx = 6.dp.toPx()
                                                    while (dragOffsetY < 0f) {
                                                        val idxNow = workingList.indexOfFirst { it.id == sub.id }
                                                        if (idxNow <= 0) break
                                                        val prevId = workingList[idxNow - 1].id
                                                        val prevHeight = (rowHeights[prevId] ?: 120f) + rowGapPx
                                                        if (-dragOffsetY >= prevHeight * 0.45f) {
                                                            val moved = workingList.removeAt(idxNow)
                                                            workingList.add(idxNow - 1, moved)
                                                            dragOffsetY += prevHeight
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        } else {
                                                            break
                                                        }
                                                    }
                                                    while (dragOffsetY > 0f) {
                                                        val idxNow = workingList.indexOfFirst { it.id == sub.id }
                                                        if (idxNow < 0 || idxNow >= workingList.lastIndex) break
                                                        val nextId = workingList[idxNow + 1].id
                                                        val nextHeight = (rowHeights[nextId] ?: 120f) + rowGapPx
                                                        if (dragOffsetY >= nextHeight * 0.45f) {
                                                            val moved = workingList.removeAt(idxNow)
                                                            workingList.add(idxNow + 1, moved)
                                                            dragOffsetY -= nextHeight
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        } else {
                                                            break
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    val finalIds = workingList.map { it.id }
                                                    draggedItemId = null
                                                    dragOffsetY = 0f
                                                    if (finalIds != latestSubChapters.map { it.id }) {
                                                        latestOnCommit(finalIds)
                                                    }
                                                },
                                                onDragCancel = {
                                                    draggedItemId = null
                                                    dragOffsetY = 0f
                                                }
                                            )
                                        }
                                        .testTag("admin_drag_handle_${sub.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Geser urutan ${sub.title}",
                                        tint = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFirst) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = sub.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isFirst) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val isOverriddenSys = !sub.isCustomAdmin && sub.id in overriddenSystemIds
                                Text(
                                    text = when {
                                        sub.isCustomAdmin && isFirst -> "Admin • Paling atas di siswa"
                                        sub.isCustomAdmin -> "Materi Admin"
                                        isOverriddenSys && isFirst -> "Sistem (Diedit) • Paling atas di siswa"
                                        isOverriddenSys -> "Materi Sistem • Diedit"
                                        isFirst -> "Bawaan • Paling atas di siswa"
                                        else -> "Materi Sistem"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFirst) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (workingList.size > 1) {
                                IconButton(
                                    onClick = {
                                        val currentIdx = workingList.indexOfFirst { it.id == sub.id }
                                        if (currentIdx > 0) {
                                            val moved = workingList.removeAt(currentIdx)
                                            workingList.add(0, moved)
                                            latestOnCommit(workingList.map { it.id })
                                        }
                                    },
                                    enabled = !isFirst,
                                    modifier = Modifier.testTag("admin_move_top_${sub.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerticalAlignTop,
                                        contentDescription = "Taruh ${sub.title} paling atas",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val currentIdx = workingList.indexOfFirst { it.id == sub.id }
                                        if (currentIdx > 0) {
                                            val moved = workingList.removeAt(currentIdx)
                                            workingList.add(currentIdx - 1, moved)
                                            latestOnCommit(workingList.map { it.id })
                                        }
                                    },
                                    enabled = !isFirst,
                                    modifier = Modifier.testTag("admin_move_up_${sub.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Naikkan ${sub.title}",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val currentIdx = workingList.indexOfFirst { it.id == sub.id }
                                        if (currentIdx in 0 until workingList.lastIndex) {
                                            val moved = workingList.removeAt(currentIdx)
                                            workingList.add(currentIdx + 1, moved)
                                            latestOnCommit(workingList.map { it.id })
                                        }
                                    },
                                    enabled = !isLast,
                                    modifier = Modifier.testTag("admin_move_down_${sub.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Turunkan ${sub.title}",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onEditMaterial(sub.id) },
                                modifier = Modifier.testTag("admin_reorder_edit_${sub.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${sub.title}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMaterial(sub.id) },
                                modifier = Modifier.testTag("admin_reorder_delete_${sub.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Hapus ${sub.title}",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(19.dp)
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
private fun EditChapterTitleDialog(
    classLevel: ClassLevel,
    chapter: AdminChapterEntry,
    onDismiss: () -> Unit,
    onSave: (formattedChapterTitle: String) -> Unit
) {
    var babNumber by remember(chapter.key) { mutableIntStateOf(chapter.number.coerceIn(1, 99)) }
    var cleanTitle by remember(chapter.key) { mutableStateOf(chapter.cleanTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        title = { Text("Edit Judul Bab (${classLevel.label})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nomor Bab", style = MaterialTheme.typography.labelLarge)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (babNumber > 1) babNumber-- },
                                enabled = babNumber > 1
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi nomor Bab")
                            }
                            Text(
                                text = "Bab $babNumber",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            IconButton(
                                onClick = { if (babNumber < 99) babNumber++ },
                                enabled = babNumber < 99
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah nomor Bab")
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = cleanTitle,
                    onValueChange = { raw ->
                        val match = Regex("""^\s*bab\s+(\d+)\s*[:.\-]\s*(.*)$""", RegexOption.IGNORE_CASE).matchEntire(raw)
                        if (match != null) {
                            match.groupValues[1].toIntOrNull()?.let { babNumber = it.coerceIn(1, 99) }
                            cleanTitle = match.groupValues[2]
                        } else {
                            cleanTitle = raw
                        }
                    },
                    label = { Text("Judul Bab $babNumber *") },
                    prefix = {
                        Text(
                            text = "Bab $babNumber: ",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_chapter_dialog_input")
                )
                val preview = CurriculumCatalog.formatChapterTitle(babNumber, cleanTitle)
                if (preview.isNotBlank()) {
                    Text(
                        text = "Tampil sebagai: $preview",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(CurriculumCatalog.formatChapterTitle(babNumber, cleanTitle)) },
                enabled = cleanTitle.trim().isNotBlank(),
                modifier = Modifier.testTag("edit_chapter_dialog_save")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun EditMaterialDialog(
    material: PhysicsMaterialDoc,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit,
    onSave: (
        classLevel: ClassLevel,
        chapterTitle: String,
        subChapterTitle: String,
        summary: String,
        contentBody: String,
        formula: String,
        imageUri: String,
        videoUri: String,
        simulationUrl: String
    ) -> Unit
) {
    val isSystemMaterial = CurriculumCatalog.isSystemSubChapterId(material.id)
    var editedClassLevel by remember(material.id) { mutableStateOf(ClassLevel.fromCode(material.classLevel)) }
    val initialPair = remember(material.id) {
        CurriculumCatalog.extractChapterNumberAndTitle(material.chapterTitle, 1)
    }
    var babNumber by remember(material.id) { mutableIntStateOf(initialPair.first) }
    var cleanChapterTitle by remember(material.id) { mutableStateOf(initialPair.second) }
    var subChapterTitle by remember(material.id) { mutableStateOf(material.subChapterTitle) }
    var summary by remember(material.id) { mutableStateOf(material.summary) }
    var contentBody by remember(material.id) { mutableStateOf(material.contentBody) }
    var formula by remember(material.id) { mutableStateOf(material.formula) }
    var imageUri by remember(material.id) { mutableStateOf(material.imageUri) }
    var videoUri by remember(material.id) { mutableStateOf(material.videoUri) }
    var simulationUrl by remember(material.id) { mutableStateOf(material.simulationUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        title = {
            Text(
                if (isSystemMaterial) "Edit Materi Sistem (${editedClassLevel.label})"
                else "Edit Materi Admin (${editedClassLevel.label})"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ClassSelectorRow(
                    selected = editedClassLevel,
                    onSelect = { editedClassLevel = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Nomor Bab", style = MaterialTheme.typography.labelLarge)
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.medium) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (babNumber > 1) babNumber-- }, enabled = babNumber > 1) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi nomor Bab")
                            }
                            Text(
                                text = "Bab $babNumber",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            IconButton(onClick = { if (babNumber < 99) babNumber++ }, enabled = babNumber < 99) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah nomor Bab")
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = cleanChapterTitle,
                    onValueChange = { raw ->
                        val match = Regex("""^\s*bab\s+(\d+)\s*[:.\-]\s*(.*)$""", RegexOption.IGNORE_CASE).matchEntire(raw)
                        if (match != null) {
                            match.groupValues[1].toIntOrNull()?.let { babNumber = it.coerceIn(1, 99) }
                            cleanChapterTitle = match.groupValues[2]
                        } else {
                            cleanChapterTitle = raw
                        }
                    },
                    label = { Text("Judul Bab $babNumber *") },
                    prefix = {
                        Text(
                            text = "Bab $babNumber: ",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_material_chapter_input")
                )
                OutlinedTextField(
                    value = subChapterTitle,
                    onValueChange = { subChapterTitle = it },
                    label = { Text("Sub Bab *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_material_subchapter_input")
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Ringkasan Singkat") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contentBody,
                    onValueChange = { contentBody = it },
                    label = { Text("Isi Penjelasan Materi") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = formula,
                    onValueChange = { formula = it },
                    label = { Text("Rumus LaTeX / KaTeX") },
                    modifier = Modifier.fillMaxWidth()
                )
                CloudMediaUploadSection(
                    mediaUri = imageUri,
                    onMediaUriChange = { imageUri = it },
                    isVideo = false,
                    fieldLabel = "URL Gambar / Google Drive",
                    pickButtonLabel = "Ganti Gambar",
                    onNotify = onNotify,
                    testTagPrefix = "edit_material_image",
                    showImagePreview = true,
                    driveFolder = DriveMediaFolder.MATERI,
                    classLevelCode = editedClassLevel.code
                )
                CloudMediaUploadSection(
                    mediaUri = videoUri,
                    onMediaUriChange = { videoUri = it },
                    isVideo = true,
                    fieldLabel = "URL Video / Google Drive",
                    pickButtonLabel = "Ganti Video",
                    onNotify = onNotify,
                    testTagPrefix = "edit_material_video",
                    showImagePreview = false,
                    driveFolder = DriveMediaFolder.MATERI,
                    classLevelCode = editedClassLevel.code
                )
                OutlinedTextField(
                    value = simulationUrl,
                    onValueChange = { simulationUrl = it },
                    label = { Text("Link Simulasi Virtual") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        editedClassLevel,
                        CurriculumCatalog.formatChapterTitle(babNumber, cleanChapterTitle),
                        subChapterTitle.trim(),
                        summary,
                        contentBody,
                        formula,
                        imageUri,
                        videoUri,
                        simulationUrl
                    )
                },
                enabled = cleanChapterTitle.trim().isNotBlank() && subChapterTitle.trim().isNotBlank(),
                modifier = Modifier.testTag("edit_material_dialog_save")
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

