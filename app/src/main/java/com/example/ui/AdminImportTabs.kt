package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.UploadFile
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccessPolicy
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.ImportParsers
import com.example.data.ParsedQuestionInput
import com.example.data.ParsedStudentInput
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.PhysicsSubChapter
import com.example.data.QuestionOptionCodec
import com.example.data.QuestionType
import com.example.data.StudentRecord
import com.example.sync.DriveMediaFolder
import com.example.ui.components.CloudMediaUploadSection
import com.example.ui.components.LatexEngine
import com.example.ui.components.MathText

enum class BulkInputMode(val label: String) {
    MANUAL("Manual"),
    COPAS("Copas"),
    UPLOAD("Upload File")
}

private data class BulkDeleteStudentsRequest(
    val title: String,
    val message: String,
    val targetIds: List<String>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminStudentsTab(
    studentsState: UiState<List<StudentRecord>>,
    onAddStudent: (nis: String, fullName: String, gender: String, classLevel: ClassLevel, classRoom: String, email: String) -> Unit,
    onUpdateStudent: (studentId: String, nis: String, fullName: String, gender: String, classLevel: ClassLevel, classRoom: String, email: String) -> Unit,
    onAddStudentsBatch: (List<ParsedStudentInput>) -> Unit,
    onDeleteStudent: (String) -> Unit,
    onDeleteStudentsBatch: (List<String>) -> Unit = {},
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var inputMode by remember { mutableStateOf(BulkInputMode.MANUAL) }

    var nis by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("L") }
    var classLevel by remember { mutableStateOf(ClassLevel.X) }
    var classRoom by remember { mutableStateOf("") }
    var manualClassEntry by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var lastAutoFilledNis by remember { mutableStateOf<String?>(null) }

    var pasteText by remember { mutableStateOf("") }
    var uploadedFileText by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf("") }

    // Filter, selection, edit, & pagination states for Daftar Murid Terdaftar
    var filterLevel by remember { mutableStateOf<ClassLevel?>(null) }
    var filterClassRoom by remember { mutableStateOf("") }
    var classFilterMenuExpanded by remember { mutableStateOf(false) }
    var pageSize by remember { mutableIntStateOf(20) }
    var currentPage by remember { mutableIntStateOf(1) }
    var editingStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var selectedStudentIds by remember { mutableStateOf(emptySet<String>()) }
    var pendingBulkDelete by remember { mutableStateOf<BulkDeleteStudentsRequest?>(null) }

    val allStudents = (studentsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(allStudents) {
        val validIds = allStudents.map { it.id }.toSet()
        val pruned = selectedStudentIds.intersect(validIds)
        if (pruned.size != selectedStudentIds.size) {
            selectedStudentIds = pruned
        }
    }

    val recordedRoomsByLevel = remember(allStudents) {
        ClassLevel.entries.associateWith { lvl ->
            allStudents
                .filter { it.classLevel.equals(lvl.code, ignoreCase = true) }
                .map { it.classRoom.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .sortedBy { naturalSortKey(it) }
        }
    }
    val studentCountByLevelAndRoom = remember(allStudents) {
        ClassLevel.entries.associateWith { lvl ->
            allStudents
                .filter { it.classLevel.equals(lvl.code, ignoreCase = true) && it.classRoom.isNotBlank() }
                .groupingBy { it.classRoom.trim().lowercase() }
                .eachCount()
        }
    }

    val matchedStudentByNis = remember(nis, allStudents) {
        val clean = nis.trim()
        if (clean.isEmpty()) null
        else allStudents.firstOrNull { it.nis.trim().equals(clean, ignoreCase = true) }
    }

    LaunchedEffect(matchedStudentByNis?.id, matchedStudentByNis?.nis, nis) {
        if (matchedStudentByNis != null) {
            val cleanMatchedNis = matchedStudentByNis.nis.trim()
            if (lastAutoFilledNis != cleanMatchedNis) {
                fullName = matchedStudentByNis.fullName
                gender = if (matchedStudentByNis.gender.equals("P", ignoreCase = true)) "P" else "L"
                val matchedLevel = ClassLevel.fromCode(matchedStudentByNis.classLevel)
                classLevel = matchedLevel
                classRoom = matchedStudentByNis.classRoom.trim()
                val recordedForMatched = recordedRoomsByLevel[matchedLevel].orEmpty()
                manualClassEntry = classRoom.isBlank() ||
                    recordedForMatched.none { it.equals(classRoom, ignoreCase = true) }
                email = matchedStudentByNis.email
                lastAutoFilledNis = cleanMatchedNis
            }
        } else if (lastAutoFilledNis != null && nis.trim() != lastAutoFilledNis) {
            lastAutoFilledNis = null
        }
    }

    val activeRecordedRooms = recordedRoomsByLevel[classLevel].orEmpty()
    LaunchedEffect(activeRecordedRooms, classLevel) {
        if (!manualClassEntry && classRoom.isBlank() && activeRecordedRooms.isNotEmpty()) {
            classRoom = activeRecordedRooms.first()
        }
    }

    editingStudent?.let { target ->
        EditStudentDialog(
            student = target,
            allStudents = allStudents,
            onDismiss = { editingStudent = null },
            onSave = { newNis, newName, newGender, newLevel, newRoom, newEmail ->
                onUpdateStudent(target.id, newNis, newName, newGender, newLevel, newRoom, newEmail)
                editingStudent = null
            }
        )
    }

    pendingBulkDelete?.let { req ->
        AlertDialog(
            onDismissRequest = { pendingBulkDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(req.title) },
            text = {
                Text(
                    text = req.message,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteStudentsBatch(req.targetIds)
                        selectedStudentIds = selectedStudentIds - req.targetIds.toSet()
                        pendingBulkDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_bulk_delete_confirm_button")
                ) {
                    Text("Hapus (${req.targetIds.size})")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingBulkDelete = null },
                    modifier = Modifier.testTag("admin_bulk_delete_cancel_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }

    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = ImportParsers.readTextFromUri(context, uri)
            if (!content.isNullOrBlank()) {
                uploadedFileText = content
                uploadedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "file_murid.csv"
            } else {
                onNotify("Gagal membaca isi file murid.")
            }
        }
    }
    val createStudentTemplate = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val csv = "\uFEFFNIS;Nama Lengkap;Jenis Kelamin;Kelas;Tingkat;Email\n202601;Budi Santoso;L;X IPA 1;X;budi@sekolah.sch.id\n202602;Siti Aminah;P;XI IPA 2;XI;\n"
            val ok = ImportParsers.writeTextToUri(context, uri, csv)
            onNotify(if (ok) "Template CSV murid berhasil disimpan." else "Gagal menyimpan template murid.")
        }
    }

    val studentsInLevel = remember(allStudents, filterLevel) {
        if (filterLevel == null) allStudents
        else allStudents.filter { it.classLevel.equals(filterLevel!!.code, ignoreCase = true) }
    }
    val availableClassRooms = remember(studentsInLevel) {
        studentsInLevel
            .map { it.classRoom.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { naturalSortKey(it) }
    }
    val activeClassRoom = remember(filterClassRoom, availableClassRooms) {
        if (filterClassRoom.isBlank()) ""
        else availableClassRooms.firstOrNull { it.equals(filterClassRoom, ignoreCase = true) }.orEmpty()
    }
    val filteredAndSorted = remember(studentsInLevel, activeClassRoom) {
        studentsInLevel
            .filter { s ->
                activeClassRoom.isBlank() || s.classRoom.trim().equals(activeClassRoom, ignoreCase = true)
            }
            .sortedWith(
                compareBy<StudentRecord>(
                    { naturalSortKey(it.classRoom) },
                    { naturalSortKey(it.fullName) }
                )
            )
    }
    val totalCount = filteredAndSorted.size
    val totalPages = if (totalCount == 0) 1 else ((totalCount - 1) / pageSize) + 1
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIdx = (safePage - 1) * pageSize
    val endIdx = (startIdx + pageSize).coerceAtMost(totalCount)
    val pagedStudents = if (totalCount == 0) emptyList() else filteredAndSorted.subList(startIdx, endIdx)

    LaunchedEffect(filterLevel, activeClassRoom, pageSize) {
        currentPage = 1
    }
    LaunchedEffect(totalPages) {
        if (currentPage > totalPages) currentPage = totalPages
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
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Input Data Murid", style = MaterialTheme.typography.titleMedium)
                    }

                    InputModeSelectorRow(selected = inputMode, onSelect = { inputMode = it }, tagPrefix = "student_mode")

                    when (inputMode) {
                        BulkInputMode.MANUAL -> {
                            OutlinedTextField(
                                value = nis,
                                onValueChange = { raw ->
                                    nis = raw.filter { it.isDigit() }.take(MAX_STUDENT_NIS_DIGITS)
                                },
                                label = { Text("NIS / Nomor Induk (Maks. 6 Digit) *") },
                                supportingText = {
                                    Text(
                                        text = if (matchedStudentByNis != null) {
                                            "NIS ditemukan di database (${matchedStudentByNis.fullName}) • Data terisi otomatis"
                                        } else {
                                            "Hanya angka, maks. 6 digit (${nis.length}/$MAX_STUDENT_NIS_DIGITS)"
                                        },
                                        color = if (matchedStudentByNis != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                },
                                trailingIcon = {
                                    if (nis.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                nis = ""
                                                lastAutoFilledNis = null
                                                fullName = ""
                                                email = ""
                                            },
                                            modifier = Modifier.testTag("admin_student_nis_clear")
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan NIS")
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_student_nis_input")
                            )

                            if (matchedStudentByNis != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_student_autofill_banner")
                                ) {
                                    Text(
                                        text = "NIS ${matchedStudentByNis.nis} sudah terdaftar. Nama, jenis kelamin, tingkat, kelas & email terisi otomatis. Tekan simpan di bawah untuk memperbarui data murid ini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Nama Lengkap Murid *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_student_name_input")
                            )

                            Text("Jenis Kelamin", style = MaterialTheme.typography.labelLarge)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = gender == "L",
                                    onClick = { gender = "L" },
                                    label = { Text("Laki-laki (L)") },
                                    modifier = Modifier.weight(1f).testTag("admin_student_gender_l")
                                )
                                FilterChip(
                                    selected = gender == "P",
                                    onClick = { gender = "P" },
                                    label = { Text("Perempuan (P)") },
                                    modifier = Modifier.weight(1f).testTag("admin_student_gender_p")
                                )
                            }

                            Text("Tingkat", style = MaterialTheme.typography.labelLarge)
                            ClassSelectorRow(
                                selected = classLevel,
                                onSelect = { newLevel ->
                                    classLevel = newLevel
                                    val roomsForNewLevel = recordedRoomsByLevel[newLevel].orEmpty()
                                    if (roomsForNewLevel.isNotEmpty()) {
                                        classRoom = roomsForNewLevel.first()
                                        manualClassEntry = false
                                    } else {
                                        classRoom = ""
                                        manualClassEntry = true
                                    }
                                }
                            )

                            ClassRoomPickerField(
                                classLevel = classLevel,
                                classRoom = classRoom,
                                recordedClassRooms = activeRecordedRooms,
                                studentCountsByRoom = studentCountByLevelAndRoom[classLevel].orEmpty(),
                                manualEntry = manualClassEntry,
                                onManualEntryChange = { manualClassEntry = it },
                                onClassRoomChange = { classRoom = it },
                                testTagPrefix = "admin_student"
                            )

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email Google Murid (Opsional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_student_email_input")
                            )
                            Button(
                                onClick = {
                                    val existing = matchedStudentByNis
                                    if (existing != null) {
                                        onUpdateStudent(existing.id, nis, fullName, gender, classLevel, classRoom, email)
                                    } else {
                                        onAddStudent(nis, fullName, gender, classLevel, classRoom, email)
                                    }
                                    nis = ""
                                    lastAutoFilledNis = null
                                    fullName = ""
                                    email = ""
                                },
                                enabled = nis.isNotBlank() && fullName.isNotBlank() && classRoom.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_add_student_button")
                            ) {
                                Icon(
                                    imageVector = if (matchedStudentByNis != null) Icons.Rounded.Edit else Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (matchedStudentByNis != null) "Perbarui Data Murid" else "Tambah Murid")
                            }
                        }

                        BulkInputMode.COPAS -> {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = "Format tiap baris (pisahkan dengan ; atau Tab dari Excel):\nNIS (maks. 6 digit angka);Nama Lengkap;L/P;Kelas;Tingkat\nContoh:\n202601;Budi Santoso;L;X IPA 1;X\n202602;Siti Aminah;P;XI IPA 2;XI",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val sample = "202601;Budi Santoso;L;X IPA 1;X\n202602;Siti Aminah;P;XI IPA 2;XI"
                                    clipboard.setText(AnnotatedString(sample))
                                    pasteText = sample
                                    onNotify("Contoh format copas murid disalin & diisi.")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin & Isi Contoh Format Murid")
                            }
                            OutlinedTextField(
                                value = pasteText,
                                onValueChange = { pasteText = it },
                                label = { Text("Tempel (Copas) Daftar Murid") },
                                minLines = 5,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth().testTag("admin_student_paste_input")
                            )
                            val parsed = remember(pasteText) { ImportParsers.parseStudentsText(pasteText) }
                            if (pasteText.isNotBlank()) {
                                Text(
                                    text = "${parsed.items.size} baris murid valid terdeteksi.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddStudentsBatch(parsed.items)
                                    pasteText = ""
                                },
                                enabled = parsed.items.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_student_paste_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Impor ${parsed.items.size} Data Murid")
                            }
                        }

                        BulkInputMode.UPLOAD -> {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                                Text(
                                    text = "Pilih file .csv atau .txt dengan kolom:\nNIS (maks. 6 digit angka);Nama;Jenis Kelamin (L/P);Kelas;Tingkat (X/XI/XII)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { createStudentTemplate.launch("template_murid_fisika.csv") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Unduh Template Murid (.csv)")
                            }
                            OutlinedButton(
                                onClick = {
                                    openDocLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/csv", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_upload_student_file_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (uploadedFileName.isBlank()) "Pilih File CSV / TXT Murid" else "File: $uploadedFileName")
                            }
                            val parsed = remember(uploadedFileText) { ImportParsers.parseStudentsText(uploadedFileText) }
                            if (uploadedFileText.isNotBlank()) {
                                Text(
                                    text = "${parsed.items.size} data murid siap diimpor dari file.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddStudentsBatch(parsed.items)
                                    uploadedFileText = ""
                                    uploadedFileName = ""
                                },
                                enabled = parsed.items.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_student_file_button")
                            ) {
                                Text("Impor ${parsed.items.size} Murid dari File")
                            }
                        }
                    }
                }
            }
        }

        when (studentsState) {
            is UiState.Loading -> {
                item {
                    Text("Daftar Murid Terdaftar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                item { Text("Memuat daftar murid...") }
            }
            is UiState.Error -> {
                item {
                    Text("Daftar Murid Terdaftar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                item { Text(studentsState.message, color = MaterialTheme.colorScheme.error) }
            }
            is UiState.Success -> {

                item {
                    Text(
                        text = "Daftar Murid Terdaftar (${allStudents.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (allStudents.isNotEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.FilterList,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Filter Tingkat & Kelas",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    FilterChip(
                                        selected = filterLevel == null,
                                        onClick = {
                                            filterLevel = null
                                            filterClassRoom = ""
                                        },
                                        label = { Text("Semua", maxLines = 1) },
                                        modifier = Modifier.weight(1f).testTag("admin_student_filter_level_all")
                                    )
                                    ClassLevel.entries.forEach { lvl ->
                                        FilterChip(
                                            selected = filterLevel == lvl,
                                            onClick = {
                                                filterLevel = lvl
                                                filterClassRoom = ""
                                            },
                                            label = { Text(lvl.code, maxLines = 1) },
                                            modifier = Modifier.weight(1f).testTag("admin_student_filter_level_${lvl.code.lowercase()}")
                                        )
                                    }
                                }

                                ExposedDropdownMenuBox(
                                    expanded = classFilterMenuExpanded,
                                    onExpandedChange = { classFilterMenuExpanded = !classFilterMenuExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = activeClassRoom.ifBlank { "Semua Kelas (${availableClassRooms.size})" },
                                        onValueChange = {},
                                        readOnly = true,
                                        singleLine = true,
                                        label = { Text("Filter Kelas / Rombel") },
                                        trailingIcon = {
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = classFilterMenuExpanded)
                                        },
                                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                            .testTag("admin_student_filter_classroom_dropdown")
                                    )
                                    ExposedDropdownMenu(
                                        expanded = classFilterMenuExpanded,
                                        onDismissRequest = { classFilterMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Semua Kelas",
                                                    fontWeight = if (activeClassRoom.isBlank()) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            onClick = {
                                                filterClassRoom = ""
                                                classFilterMenuExpanded = false
                                            }
                                        )
                                        availableClassRooms.forEach { room ->
                                            val countInRoom = studentsInLevel.count {
                                                it.classRoom.trim().equals(room, ignoreCase = true)
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "$room ($countInRoom)",
                                                        fontWeight = if (activeClassRoom.equals(room, true)) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    filterClassRoom = room
                                                    classFilterMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (totalCount == 0) {
                                            "0 murid sesuai filter"
                                        } else {
                                            "Menampilkan ${startIdx + 1}–$endIdx dari $totalCount • Urut: Kelas & Nama"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(10, 20, 50).forEach { sizeOption ->
                                            FilterChip(
                                                selected = pageSize == sizeOption,
                                                onClick = { pageSize = sizeOption },
                                                label = { Text("$sizeOption", style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.testTag("admin_student_pagesize_$sizeOption")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (allStudents.isNotEmpty()) {
                    item {
                        val hasActiveFilter = filterLevel != null || activeClassRoom.isNotBlank()
                        val pageIds = pagedStudents.map { it.id }.toSet()
                        val filteredIds = filteredAndSorted.map { it.id }.toSet()
                        val allPageSelected = pageIds.isNotEmpty() && pageIds.all { it in selectedStudentIds }
                        val allFilteredSelected = filteredIds.isNotEmpty() && filteredIds.all { it in selectedStudentIds }

                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.testTag("admin_student_bulk_actions_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteSweep,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Hapus Massal Murid",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (selectedStudentIds.isNotEmpty()) {
                                        Text(
                                            text = "${selectedStudentIds.size} dipilih",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                if (filteredAndSorted.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = allPageSelected,
                                            onClick = {
                                                selectedStudentIds = if (allPageSelected) {
                                                    selectedStudentIds - pageIds
                                                } else {
                                                    selectedStudentIds + pageIds
                                                }
                                            },
                                            label = {
                                                Text(
                                                    if (allPageSelected) "Batal Halaman (${pageIds.size})"
                                                    else "Pilih Halaman (${pageIds.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("admin_students_select_page")
                                        )
                                        FilterChip(
                                            selected = allFilteredSelected,
                                            onClick = {
                                                selectedStudentIds = if (allFilteredSelected) {
                                                    selectedStudentIds - filteredIds
                                                } else {
                                                    selectedStudentIds + filteredIds
                                                }
                                            },
                                            label = {
                                                Text(
                                                    if (allFilteredSelected) "Batal Filter (${filteredIds.size})"
                                                    else "Pilih Semua Filter (${filteredIds.size})"
                                                )
                                            },
                                            modifier = Modifier.testTag("admin_students_select_filtered")
                                        )
                                        if (selectedStudentIds.isNotEmpty()) {
                                            FilterChip(
                                                selected = false,
                                                onClick = { selectedStudentIds = emptySet() },
                                                label = { Text("Kosongkan Pilihan") },
                                                modifier = Modifier.testTag("admin_students_clear_selection")
                                            )
                                        }
                                    }
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val ids = selectedStudentIds.toList()
                                            pendingBulkDelete = BulkDeleteStudentsRequest(
                                                title = "Hapus ${ids.size} Murid Terpilih?",
                                                message = "Sebanyak ${ids.size} data murid yang Anda centang akan dihapus permanen dari daftar dan database NIS.",
                                                targetIds = ids
                                            )
                                        },
                                        enabled = selectedStudentIds.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        modifier = Modifier.testTag("admin_delete_selected_students_button")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Hapus Terpilih (${selectedStudentIds.size})")
                                    }

                                    if (hasActiveFilter && filteredAndSorted.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                val ids = filteredAndSorted.map { it.id }
                                                pendingBulkDelete = BulkDeleteStudentsRequest(
                                                    title = "Hapus Langsung ${ids.size} Murid Filter?",
                                                    message = "Seluruh ${ids.size} murid yang tampil pada filter saat ini akan langsung dihapus permanen dari database.",
                                                    targetIds = ids
                                                )
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            modifier = Modifier.testTag("admin_delete_filtered_students_direct_button")
                                        ) {
                                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Hapus Langsung Filter (${filteredAndSorted.size})")
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val ids = allStudents.map { it.id }
                                            pendingBulkDelete = BulkDeleteStudentsRequest(
                                                title = "Hapus Langsung Semua (${ids.size}) Murid?",
                                                message = "Seluruh ${ids.size} murid terdaftar akan langsung dihapus permanen dari daftar dan database NIS.",
                                                targetIds = ids
                                            )
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier.testTag("admin_delete_all_students_direct_button")
                                    ) {
                                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Hapus Langsung Semua (${allStudents.size})")
                                    }
                                }
                            }
                        }
                    }
                }

                if (allStudents.isEmpty()) {
                    item { Text("Belum ada data murid ditambahkan.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else if (pagedStudents.isEmpty()) {
                    item {
                        Text(
                            "Tidak ada murid yang cocok dengan filter tingkat/kelas terpilih.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(pagedStudents, key = { it.id }) { s ->
                        val genderLabel = if (s.gender.equals("P", true)) "Perempuan (P)" else "Laki-laki (L)"
                        val isSelected = s.id in selectedStudentIds
                        val toggleSelection = {
                            selectedStudentIds = if (isSelected) {
                                selectedStudentIds - s.id
                            } else {
                                selectedStudentIds + s.id
                            }
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = toggleSelection)
                                .testTag("admin_student_card_${s.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        selectedStudentIds = if (checked) {
                                            selectedStudentIds + s.id
                                        } else {
                                            selectedStudentIds - s.id
                                        }
                                    },
                                    modifier = Modifier.testTag("admin_select_student_${s.id}")
                                )
                                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                                    Text(s.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("NIS: ${s.nis}  •  $genderLabel", style = MaterialTheme.typography.bodySmall)
                                    Text("Tingkat ${s.classLevel}  •  Kelas ${s.classRoom}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    if (s.email.isNotBlank()) {
                                        Text(s.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { editingStudent = s },
                                        modifier = Modifier.size(48.dp).testTag("admin_edit_student_${s.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit murid ${s.fullName}", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onDeleteStudent(s.id) },
                                        modifier = Modifier.size(48.dp).testTag("admin_delete_student_${s.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus murid ${s.fullName}", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    if (totalPages > 1) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { if (safePage > 1) currentPage = safePage - 1 },
                                        enabled = safePage > 1,
                                        modifier = Modifier.testTag("admin_students_prev_page")
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                            contentDescription = "Halaman sebelumnya",
                                            modifier = Modifier.size(18.dp)
                                        )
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
                                        modifier = Modifier.testTag("admin_students_next_page")
                                    ) {
                                        Text("Next")
                                        Icon(
                                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Halaman berikutnya",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val NATURAL_DIGIT_REGEX = Regex("""\d+""")

private fun naturalSortKey(raw: String): String =
    NATURAL_DIGIT_REGEX.replace(raw.trim().lowercase()) { match ->
        match.value.padStart(5, '0')
    }

private const val MAX_STUDENT_NIS_DIGITS = AccessPolicy.MAX_STUDENT_NIS_DIGITS

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassRoomPickerField(
    classLevel: ClassLevel,
    classRoom: String,
    recordedClassRooms: List<String>,
    studentCountsByRoom: Map<String, Int>,
    manualEntry: Boolean,
    onManualEntryChange: (Boolean) -> Unit,
    onClassRoomChange: (String) -> Unit,
    testTagPrefix: String
) {
    var expanded by remember { mutableStateOf(false) }
    val trimmed = classRoom.trim()
    val isRecordedMatch = trimmed.isNotEmpty() && recordedClassRooms.any { it.equals(trimmed, ignoreCase = true) }
    val showManualInput = manualEntry || recordedClassRooms.isEmpty() || (trimmed.isNotEmpty() && !isRecordedMatch)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (recordedClassRooms.isNotEmpty()) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                val dropdownDisplay = when {
                    showManualInput -> "Input Manual (${trimmed.ifBlank { "ketik nama kelas di bawah" }})"
                    isRecordedMatch -> recordedClassRooms.first { it.equals(trimmed, ignoreCase = true) }
                    else -> "Pilih kelas (${recordedClassRooms.size} kelas terekam)"
                }
                OutlinedTextField(
                    value = dropdownDisplay,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text("Pilih Kelas Terekam (${classLevel.label})") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_classroom_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    recordedClassRooms.forEach { room ->
                        val count = studentCountsByRoom[room.lowercase()] ?: 0
                        val selectedThis = !showManualInput && room.equals(trimmed, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (count > 0) "$room ($count murid)" else room,
                                    fontWeight = if (selectedThis) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                onManualEntryChange(false)
                                onClassRoomChange(room)
                                expanded = false
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        text = {
                            Text(
                                text = "+ Input Kelas Manual (Kelas Baru)",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            onManualEntryChange(true)
                            if (isRecordedMatch) {
                                onClassRoomChange("")
                            }
                            expanded = false
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !showManualInput,
                    onClick = {
                        onManualEntryChange(false)
                        if (!isRecordedMatch) {
                            onClassRoomChange(recordedClassRooms.first())
                        }
                    },
                    label = { Text("Pilih Terekam (${recordedClassRooms.size})", maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_classroom_mode_saved")
                )
                FilterChip(
                    selected = showManualInput,
                    onClick = {
                        onManualEntryChange(true)
                        if (isRecordedMatch) {
                            onClassRoomChange("")
                        }
                    },
                    label = { Text("Input Manual", maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("${testTagPrefix}_classroom_mode_manual")
                )
            }
        }

        if (showManualInput) {
            OutlinedTextField(
                value = classRoom,
                onValueChange = { onClassRoomChange(it.take(30)) },
                label = { Text("Kelas / Rombel Manual (mis. ${classLevel.code} IPA 1) *") },
                supportingText = {
                    Text(
                        if (recordedClassRooms.isEmpty()) {
                            "Belum ada tulisan kelas terekam untuk ${classLevel.label}. Ketik nama kelas secara manual."
                        } else {
                            "Ketik nama kelas baru jika tidak ada dalam daftar kelas terekam."
                        }
                    )
                },
                trailingIcon = {
                    if (classRoom.isNotEmpty()) {
                        IconButton(onClick = { onClassRoomChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Bersihkan nama kelas")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("${testTagPrefix}_classroom_input")
            )
        }
    }
}

@Composable
private fun EditStudentDialog(
    student: StudentRecord,
    allStudents: List<StudentRecord>,
    onDismiss: () -> Unit,
    onSave: (nis: String, fullName: String, gender: String, classLevel: ClassLevel, classRoom: String, email: String) -> Unit
) {
    var nis by remember(student.id) { mutableStateOf(student.nis.filter { it.isDigit() }.take(MAX_STUDENT_NIS_DIGITS).ifBlank { student.nis.take(MAX_STUDENT_NIS_DIGITS) }) }
    var fullName by remember(student.id) { mutableStateOf(student.fullName) }
    var gender by remember(student.id) { mutableStateOf(if (student.gender.equals("P", true)) "P" else "L") }
    var classLevel by remember(student.id) { mutableStateOf(ClassLevel.fromCode(student.classLevel)) }
    var classRoom by remember(student.id) { mutableStateOf(student.classRoom) }
    var email by remember(student.id) { mutableStateOf(student.email) }

    val recordedRoomsByLevel = remember(allStudents) {
        ClassLevel.entries.associateWith { lvl ->
            allStudents
                .filter { it.classLevel.equals(lvl.code, ignoreCase = true) }
                .map { it.classRoom.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .sortedBy { naturalSortKey(it) }
        }
    }
    val studentCountsByLevel = remember(allStudents) {
        ClassLevel.entries.associateWith { lvl ->
            allStudents
                .filter { it.classLevel.equals(lvl.code, ignoreCase = true) && it.classRoom.isNotBlank() }
                .groupingBy { it.classRoom.trim().lowercase() }
                .eachCount()
        }
    }
    val activeRooms = recordedRoomsByLevel[classLevel].orEmpty()
    var manualEntry by remember(student.id) {
        mutableStateOf(
            classRoom.isBlank() || activeRooms.none { it.equals(classRoom.trim(), ignoreCase = true) }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
        title = { Text("Edit Data Murid") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nis,
                    onValueChange = { raw ->
                        nis = raw.filter { it.isDigit() }.take(MAX_STUDENT_NIS_DIGITS)
                    },
                    label = { Text("NIS / Nomor Induk (Maks. 6 Digit) *") },
                    supportingText = { Text("Hanya angka, maks. 6 digit (${nis.length}/$MAX_STUDENT_NIS_DIGITS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_student_nis_input")
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nama Lengkap Murid *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_student_name_input")
                )
                Text("Jenis Kelamin", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = gender == "L",
                        onClick = { gender = "L" },
                        label = { Text("Laki-laki (L)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = gender == "P",
                        onClick = { gender = "P" },
                        label = { Text("Perempuan (P)") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Tingkat", style = MaterialTheme.typography.labelLarge)
                ClassSelectorRow(
                    selected = classLevel,
                    onSelect = { newLevel ->
                        classLevel = newLevel
                        val rooms = recordedRoomsByLevel[newLevel].orEmpty()
                        if (rooms.isNotEmpty()) {
                            if (rooms.none { it.equals(classRoom.trim(), ignoreCase = true) }) {
                                classRoom = rooms.first()
                            }
                            manualEntry = false
                        } else {
                            manualEntry = true
                        }
                    }
                )
                ClassRoomPickerField(
                    classLevel = classLevel,
                    classRoom = classRoom,
                    recordedClassRooms = activeRooms,
                    studentCountsByRoom = studentCountsByLevel[classLevel].orEmpty(),
                    manualEntry = manualEntry,
                    onManualEntryChange = { manualEntry = it },
                    onClassRoomChange = { classRoom = it },
                    testTagPrefix = "edit_student"
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Google Murid (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_student_email_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nis, fullName, gender, classLevel, classRoom, email) },
                enabled = nis.isNotBlank() && fullName.isNotBlank() && classRoom.isNotBlank(),
                modifier = Modifier.testTag("edit_student_save_button")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminQuestionsTab(
    questions: List<PhysicsQuestionDoc>,
    materials: List<PhysicsMaterialDoc>,
    chapterTitleOverrides: Map<String, String> = emptyMap(),
    onAddQuestion: (ClassLevel, String, String, QuestionType, DifficultyLevel, Int, String, List<String>, List<Int>, String, String, String) -> Unit,
    onUpdateQuestion: (String, ClassLevel, String, String, QuestionType, DifficultyLevel, Int, String, List<String>, List<Int>, String, String, String) -> Unit,
    onAddQuestionsBatch: (List<ParsedQuestionInput>) -> Unit,
    onDeleteQuestion: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var inputMode by remember { mutableStateOf(BulkInputMode.MANUAL) }
    var classLevel by remember { mutableStateOf(ClassLevel.X) }

    val allSubChapters = remember(materials, chapterTitleOverrides) {
        CurriculumCatalog.mergeSubChapters(materials, chapterTitleOverrides)
    }
    val subChapterLookup = remember(allSubChapters) {
        allSubChapters.associateBy { it.id }
    }
    val subChaptersForClass: List<PhysicsSubChapter> = remember(classLevel, allSubChapters) {
        allSubChapters.filter { it.classLevel == classLevel && it.title.isNotBlank() }
    }

    var selectedSubChapterId by remember { mutableStateOf("") }
    var subChapterMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(classLevel, subChaptersForClass) {
        if (subChaptersForClass.none { it.id == selectedSubChapterId }) {
            selectedSubChapterId = subChaptersForClass.firstOrNull()?.id.orEmpty()
        }
    }
    val selectedSubChapter = remember(selectedSubChapterId, subChaptersForClass) {
        subChaptersForClass.firstOrNull { it.id == selectedSubChapterId }
    }

    var questionType by remember { mutableStateOf(QuestionType.PILIHAN_GANDA) }
    var prompt by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf("") }
    val optionTexts = remember { mutableStateListOf("", "", "", "", "") }
    val optionImageUris = remember { mutableStateListOf("", "", "", "", "") }
    val expandedOptionImage = remember { mutableStateListOf(false, false, false, false, false) }
    var selectedCorrect by remember { mutableStateOf(setOf(0)) }
    var pointsStr by remember { mutableStateOf("10") }
    var explanation by remember { mutableStateOf("") }

    var pasteText by remember { mutableStateOf("") }
    var uploadedText by remember { mutableStateOf("") }
    var uploadedFileName by remember { mutableStateOf("") }
    var editingQuestion by remember { mutableStateOf<PhysicsQuestionDoc?>(null) }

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

    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = ImportParsers.readTextFromUri(context, uri)
            if (!content.isNullOrBlank()) {
                uploadedText = content
                uploadedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "bank_soal.csv"
            } else {
                onNotify("Gagal membaca isi file soal.")
            }
        }
    }

    val createTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val ok = ImportParsers.writeTextToUri(context, uri, ImportParsers.QUESTION_TEMPLATE_CSV)
            onNotify(if (ok) "Template soal CSV berhasil disimpan." else "Gagal menyimpan template soal.")
        }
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
                        Icon(Icons.Rounded.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Input Soal Kuis & Ulangan (Dukung LaTeX/KaTeX)", style = MaterialTheme.typography.titleMedium)
                    }

                    // 1. Tingkat Kelas
                    Text("Tingkat Kelas", style = MaterialTheme.typography.labelLarge)
                    ClassSelectorRow(
                        selected = classLevel,
                        onSelect = {
                            classLevel = it
                            subChapterMenuExpanded = false
                        }
                    )

                    // 2. Sub Bab (Dropdown Dinamis dari Tab Materi)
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
                        } ?: "Belum ada sub bab untuk ${classLevel.label}"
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
                                .testTag("admin_question_subchapter_dropdown")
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
                                                text = if (sub.isCustomAdmin) "${sub.chapterTitle} • Admin" else "${sub.chapterTitle} • Sistem",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (sub.isCustomAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    val adminSubCount = subChaptersForClass.count { it.isCustomAdmin }
                    val systemSubCount = subChaptersForClass.size - adminSubCount
                    Text(
                        text = if (adminSubCount > 0) {
                            "$adminSubCount sub bab admin & $systemSubCount sub bab sistem tersedia untuk ${classLevel.label}."
                        } else {
                            "Menampilkan $systemSubCount sub bab aktif untuk ${classLevel.label} dari Tab Materi."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    InputModeSelectorRow(selected = inputMode, onSelect = { inputMode = it }, tagPrefix = "question_mode")

                    when (inputMode) {
                        BulkInputMode.MANUAL -> {
                            // 3. Jenis Soal
                            Text("Jenis Soal", style = MaterialTheme.typography.labelLarge)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QuestionType.entries.forEach { t ->
                                    FilterChip(
                                        selected = questionType == t,
                                        onClick = {
                                            questionType = t
                                            selectedCorrect = when (t) {
                                                QuestionType.KOMPLEKS -> setOf(0, 1)
                                                else -> setOf(0)
                                            }
                                        },
                                        label = { Text(t.name.replace('_', ' '), maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            // 4. Soal
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                label = { Text("Soal / Teks Pertanyaan (Wajib, dukung \$...\$)") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_question_prompt_input")
                            )

                            if (LatexEngine.containsLatexSyntax(prompt)) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Pratinjau Soal LaTeX:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        MathText(text = prompt, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }

                            // 5. Gambar
                            CloudMediaUploadSection(
                                mediaUri = imageUri,
                                onMediaUriChange = { imageUri = it },
                                isVideo = false,
                                fieldLabel = "Gambar Soal — URL / Google Drive (Opsional)",
                                pickButtonLabel = "Pilih Gambar Soal",
                                onNotify = onNotify,
                                testTagPrefix = "admin_question_image",
                                showImagePreview = true,
                                driveFolder = DriveMediaFolder.SOAL,
                                classLevelCode = classLevel.code
                            )

                            // 6 & 7. Option & Kunci Jawaban
                            val letters = listOf("A", "B", "C", "D", "E")
                            if (questionType == QuestionType.BENAR_SALAH) {
                                Text("Option & Kunci Jawaban (Benar / Salah):", style = MaterialTheme.typography.labelLarge)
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
                                val bsKeyLabel = if (0 in selectedCorrect) "Benar" else "Salah"
                                Text(
                                    text = "Kunci terpilih: $bsKeyLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    text = if (questionType == QuestionType.KOMPLEKS) {
                                        "Option A–E (Teks / Gambar) & Kunci (centang 2–3 benar):"
                                    } else {
                                        "Option A–E (Teks / Gambar) & Kunci (pilih 1 benar):"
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
                                                        if (hasOptImg) "Option ${letters[i]} (opsional, sudah bergambar)"
                                                        else "Option ${letters[i]} (teks / \$...\$)"
                                                    )
                                                },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { expandedOptionImage[i] = !isImgExpanded },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("admin_option_${letters[i].lowercase()}_image_toggle")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                                    contentDescription = "Tambah gambar option ${letters[i]}",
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
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 40.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    CloudMediaUploadSection(
                                                        mediaUri = optionImageUris[i],
                                                        onMediaUriChange = { optionImageUris[i] = it },
                                                        isVideo = false,
                                                        fieldLabel = "URL Gambar Option ${letters[i]} / Google Drive",
                                                        pickButtonLabel = "Gambar Option ${letters[i]}",
                                                        onNotify = onNotify,
                                                        testTagPrefix = "admin_option_${letters[i].lowercase()}_image",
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
                                                            Icon(
                                                                Icons.Rounded.Delete,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                "Hapus Gambar ${letters[i]}",
                                                                color = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                val activeKeysLabel = selectedCorrect
                                    .sorted()
                                    .mapNotNull { letters.getOrNull(it) }
                                    .joinToString(", ")
                                    .ifBlank { "-" }
                                Text(
                                    text = "Kunci terpilih: $activeKeysLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (optionTexts.any { LatexEngine.containsLatexSyntax(it) }) {
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Pratinjau Opsi LaTeX:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            optionTexts.forEachIndexed { i, opt ->
                                                if (opt.isNotBlank()) {
                                                    MathText(text = "${letters[i]}. $opt", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 8. Skor (level otomatis diturunkan dari skor)
                            val parsedPoints = (pointsStr.toIntOrNull() ?: 10).coerceIn(5, 100)
                            val autoDifficulty = when {
                                parsedPoints <= 15 -> DifficultyLevel.MUDAH
                                parsedPoints <= 25 -> DifficultyLevel.SEDANG
                                else -> DifficultyLevel.SULIT
                            }
                            OutlinedTextField(
                                value = pointsStr,
                                onValueChange = { pointsStr = it.filter { c -> c.isDigit() }.take(3) },
                                label = { Text("Skor / Poin Soal (5–100)") },
                                supportingText = { Text("Kategori otomatis: ${autoDifficulty.label}") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_question_score_input")
                            )

                            // 9. Pembahasan
                            OutlinedTextField(
                                value = explanation,
                                onValueChange = { explanation = it },
                                label = { Text("Pembahasan (Opsional, dukung \$...\$)") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_question_explanation_input")
                            )
                            if (LatexEngine.containsLatexSyntax(explanation)) {
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Pratinjau Pembahasan LaTeX:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        MathText(text = explanation, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }

                            val indexedNonBlankOptions = (0 until 5).mapNotNull { idx ->
                                val encoded = QuestionOptionCodec.encode(optionTexts[idx], optionImageUris[idx])
                                if (encoded.isNotBlank()) idx to encoded else null
                            }
                            val remappedCorrectIndices = if (questionType == QuestionType.BENAR_SALAH) {
                                selectedCorrect.filter { it in 0..1 }.sorted()
                            } else {
                                indexedNonBlankOptions.mapIndexedNotNull { newIdx, (origIdx, _) ->
                                    if (origIdx in selectedCorrect) newIdx else null
                                }
                            }
                            val isOptionsReady = if (questionType == QuestionType.BENAR_SALAH) {
                                true
                            } else {
                                indexedNonBlankOptions.size >= 2
                            }
                            val isCorrectReady = if (questionType == QuestionType.KOMPLEKS) {
                                remappedCorrectIndices.size in 2..3
                            } else {
                                remappedCorrectIndices.size == 1
                            }

                            Button(
                                onClick = {
                                    val targetSub = selectedSubChapter ?: return@Button
                                    val finalOpts = if (questionType == QuestionType.BENAR_SALAH) {
                                        listOf("Benar", "Salah")
                                    } else {
                                        indexedNonBlankOptions.map { it.second }
                                    }
                                    onAddQuestion(
                                        classLevel,
                                        targetSub.chapterId,
                                        targetSub.id,
                                        questionType,
                                        autoDifficulty,
                                        parsedPoints,
                                        prompt,
                                        finalOpts,
                                        remappedCorrectIndices,
                                        imageUri,
                                        "",
                                        explanation
                                    )
                                    prompt = ""
                                    imageUri = ""
                                    for (i in 0 until 5) {
                                        optionTexts[i] = ""
                                        optionImageUris[i] = ""
                                        expandedOptionImage[i] = false
                                    }
                                    selectedCorrect = if (questionType == QuestionType.KOMPLEKS) setOf(0, 1) else setOf(0)
                                    explanation = ""
                                },
                                enabled = selectedSubChapter != null && prompt.isNotBlank() && isOptionsReady && isCorrectReady,
                                modifier = Modifier.fillMaxWidth().testTag("admin_add_question_button")
                            ) {
                                Text("Tambahkan Soal ke Bank Soal")
                            }
                        }

                        BulkInputMode.COPAS -> {
                            QuestionFormatCopasCard(
                                onCopyExample = {
                                    clipboard.setText(AnnotatedString(ImportParsers.QUESTION_COPY_PASTE_EXAMPLE))
                                    onNotify("Format & contoh copas soal (termasuk LaTeX) disalin!")
                                },
                                onFillExample = { pasteText = ImportParsers.QUESTION_COPY_PASTE_EXAMPLE }
                            )
                            OutlinedTextField(
                                value = pasteText,
                                onValueChange = { pasteText = it },
                                label = { Text("Tempel (Copas) Daftar Soal") },
                                minLines = 5,
                                maxLines = 10,
                                modifier = Modifier.fillMaxWidth().testTag("admin_question_paste_input")
                            )
                            val parsed = remember(pasteText, classLevel, selectedSubChapter) {
                                ImportParsers.parseQuestionsText(
                                    rawText = pasteText,
                                    defaultClassLevel = classLevel,
                                    defaultChapterId = selectedSubChapter?.chapterId,
                                    defaultSubChapterId = selectedSubChapter?.id
                                )
                            }
                            if (pasteText.isNotBlank()) {
                                val subLabel = selectedSubChapter?.title?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "${parsed.items.size} soal valid untuk ${classLevel.label}$subLabel terdeteksi.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.items.firstOrNull()?.let { sample ->
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Pratinjau Soal #1:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            MathText(text = sample.prompt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddQuestionsBatch(parsed.items)
                                    pasteText = ""
                                },
                                enabled = parsed.items.isNotEmpty() && selectedSubChapter != null,
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_question_paste_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Impor ${parsed.items.size} Soal")
                            }
                        }

                        BulkInputMode.UPLOAD -> {
                            QuestionTemplateDownloadCard(
                                onDownloadCsv = { createTemplateLauncher.launch("template_soal_fisika.csv") },
                                onCopyTsv = {
                                    clipboard.setText(AnnotatedString(ImportParsers.QUESTION_TEMPLATE_TSV))
                                    onNotify("Template soal format Excel/Spreadsheet (TSV) disalin!")
                                }
                            )
                            OutlinedButton(
                                onClick = {
                                    openDocLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/csv", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth().testTag("admin_upload_question_file_button")
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (uploadedFileName.isBlank()) "Pilih File CSV / TXT Soal" else "File: $uploadedFileName")
                            }
                            val parsed = remember(uploadedText, classLevel, selectedSubChapter) {
                                ImportParsers.parseQuestionsText(
                                    rawText = uploadedText,
                                    defaultClassLevel = classLevel,
                                    defaultChapterId = selectedSubChapter?.chapterId,
                                    defaultSubChapterId = selectedSubChapter?.id
                                )
                            }
                            if (uploadedText.isNotBlank()) {
                                val subLabel = selectedSubChapter?.title?.let { " • $it" }.orEmpty()
                                Text(
                                    text = "${parsed.items.size} soal siap diimpor untuk ${classLevel.label}$subLabel.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                parsed.items.firstOrNull()?.let { sample ->
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Pratinjau Soal #1 dari File:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            MathText(text = sample.prompt, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                parsed.warnings.take(3).forEach { warn ->
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            Button(
                                onClick = {
                                    onAddQuestionsBatch(parsed.items)
                                    uploadedText = ""
                                    uploadedFileName = ""
                                },
                                enabled = parsed.items.isNotEmpty() && selectedSubChapter != null,
                                modifier = Modifier.fillMaxWidth().testTag("admin_import_question_file_button")
                            ) {
                                Text("Impor ${parsed.items.size} Soal dari File")
                            }
                        }
                    }
                }
            }
        }

        item { Text("Soal Tambahan Admin (${questions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
        items(questions, key = { it.id }) { q ->
            val resolvedSubTitle = subChapterLookup[q.subChapterId]?.title
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val imgNote = buildString {
                            if (q.imageUri.isNotBlank()) append(" • Bergambar")
                            if (QuestionOptionCodec.hasAnyImage(q.options)) append(" • Opsi Bergambar")
                        }
                        Text(
                            text = "Kelas ${q.classLevel} • ${q.questionType} • ${q.points} poin$imgNote",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!resolvedSubTitle.isNullOrBlank()) {
                            Text(
                                text = "Sub Bab: $resolvedSubTitle",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        MathText(
                            text = q.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { editingQuestion = q },
                            modifier = Modifier.testTag("admin_edit_question_${q.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit soal", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteQuestion(q.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus soal", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionFormatCopasCard(
    onCopyExample: () -> Unit,
    onFillExample: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Format Copas Soal (Siap Pakai + LaTeX/KaTeX)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                text = ImportParsers.QUESTION_COPY_PASTE_FORMAT_GUIDE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCopyExample, modifier = Modifier.weight(1f).testTag("copy_question_format_button")) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Salin Contoh", maxLines = 1)
                }
                OutlinedButton(onClick = onFillExample, modifier = Modifier.weight(1f).testTag("fill_question_example_button")) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Isi Contoh", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun QuestionTemplateDownloadCard(
    onDownloadCsv: () -> Unit,
    onCopyTsv: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Format Template Soal (.CSV / Excel / Spreadsheet)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                text = "Kolom wajib berurutan:\nJenis Soal;Soal;Option A;Option B;Option C;Option D;Option E;Skor;Kunci;Gambar;Pembahasan\n\nUnduh file template .csv lalu buka di Excel/Google Sheets, atau salin format Excel (Tab) di bawah ini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = onDownloadCsv, modifier = Modifier.fillMaxWidth().testTag("download_question_template_button")) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Unduh File Template Soal (.csv)")
            }
            OutlinedButton(onClick = onCopyTsv, modifier = Modifier.fillMaxWidth().testTag("copy_question_tsv_template_button")) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Salin Template Soal untuk Excel / Sheets")
            }
        }
    }
}

@Composable
fun InputModeSelectorRow(
    selected: BulkInputMode,
    onSelect: (BulkInputMode) -> Unit,
    tagPrefix: String
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BulkInputMode.entries.forEach { mode ->
            FilterChip(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                label = { Text(mode.label, maxLines = 1) },
                modifier = Modifier.weight(1f).testTag("${tagPrefix}_${mode.name.lowercase()}")
            )
        }
    }
}

@Composable
fun ClassSelectorRow(
    selected: ClassLevel,
    onSelect: (ClassLevel) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ClassLevel.entries.forEach { lvl ->
            FilterChip(
                selected = selected == lvl,
                onClick = { onSelect(lvl) },
                label = { Text(lvl.label) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
