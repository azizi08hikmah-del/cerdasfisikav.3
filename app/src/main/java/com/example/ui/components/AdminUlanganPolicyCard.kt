package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import com.example.data.QuizExamConfig
import com.example.data.StudentRecord
import com.example.data.UlanganAvailabilityMode
import com.example.data.UlanganTargetMode
import com.example.ui.UiState
import java.util.Calendar
import java.util.TimeZone

private enum class SchedulePickTarget {
    START_DATE, START_TIME, END_DATE, END_TIME
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminUlanganPolicyCard(
    config: QuizExamConfig,
    studentsState: UiState<List<StudentRecord>>,
    onSaveUlanganPolicies: (Map<ClassLevel, ClassUlanganPolicy>) -> Unit,
    onNotify: (String) -> Unit
) {
    val savedPolicies = remember(config.chapterTitleOverrides) { config.allUlanganPolicies() }
    var draftPolicies by remember(savedPolicies) { mutableStateOf(savedPolicies) }
    // null = "Semua Kelas (Kendali Bersama)", non-null = per-kelas X/XI/XII terpisah
    var selectedScope by remember { mutableStateOf<ClassLevel?>(ClassLevel.X) }
    var sharedDraft by remember(savedPolicies) {
        mutableStateOf(savedPolicies[ClassLevel.X]?.copy(classLevel = ClassLevel.X) ?: ClassUlanganPolicy())
    }
    var studentSearchQuery by remember { mutableStateOf("") }
    var activePicker by remember { mutableStateOf<SchedulePickTarget?>(null) }

    val allStudents = remember(studentsState) {
        (studentsState as? UiState.Success)?.data.orEmpty()
    }

    val activePolicy: ClassUlanganPolicy = selectedScope?.let { lvl ->
        draftPolicies[lvl] ?: ClassUlanganPolicy(classLevel = lvl)
    } ?: sharedDraft

    fun updateActivePolicy(transform: (ClassUlanganPolicy) -> ClassUlanganPolicy) {
        val scope = selectedScope
        if (scope == null) {
            sharedDraft = transform(sharedDraft)
        } else {
            val current = draftPolicies[scope] ?: ClassUlanganPolicy(classLevel = scope)
            draftPolicies = draftPolicies.toMutableMap().apply {
                this[scope] = transform(current).copy(classLevel = scope)
            }
        }
    }

    val allClassesIdentical = remember(draftPolicies) {
        val x = draftPolicies[ClassLevel.X] ?: ClassUlanganPolicy(ClassLevel.X)
        val xi = draftPolicies[ClassLevel.XI] ?: ClassUlanganPolicy(ClassLevel.XI)
        val xii = draftPolicies[ClassLevel.XII] ?: ClassUlanganPolicy(ClassLevel.XII)
        x.isSameRuleAs(xi) && x.isSameRuleAs(xii)
    }

    val scopedStudents = remember(allStudents, selectedScope) {
        val base = if (selectedScope == null) {
            allStudents
        } else {
            allStudents.filter { ClassLevel.fromCode(it.classLevel) == selectedScope }
        }
        base.sortedWith(compareBy({ it.classLevel }, { it.classRoom }, { it.fullName }))
    }

    val scopedClassRooms = remember(scopedStudents) {
        scopedStudents.map { it.classRoom.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val filteredStudents = remember(scopedStudents, studentSearchQuery) {
        val q = studentSearchQuery.trim().lowercase()
        if (q.isEmpty()) scopedStudents.take(30)
        else scopedStudents.filter {
            it.nis.lowercase().contains(q) ||
                it.fullName.lowercase().contains(q) ||
                it.classRoom.lowercase().contains(q)
        }.take(30)
    }

    // Material 3 Date & Time Pickers
    when (activePicker) {
        SchedulePickTarget.START_DATE, SchedulePickTarget.END_DATE -> {
            val isStart = activePicker == SchedulePickTarget.START_DATE
            val initialMillis = if (isStart) activePolicy.scheduleStartMillis else activePolicy.scheduleEndMillis
            val utcInitial = remember(initialMillis) { localMillisToUtcPickerDate(initialMillis) }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcInitial)
            DatePickerDialog(
                onDismissRequest = { activePicker = null },
                confirmButton = {
                    Button(
                        onClick = {
                            val pickedUtc = datePickerState.selectedDateMillis
                            if (pickedUtc != null) {
                                updateActivePolicy { cur ->
                                    val baseLocal = if (isStart) cur.scheduleStartMillis else cur.scheduleEndMillis
                                    val defaultHour = if (isStart) 7 else 17
                                    val merged = mergeUtcDateWithLocalTime(pickedUtc, baseLocal, defaultHour, 0)
                                    if (isStart) cur.copy(scheduleStartMillis = merged)
                                    else cur.copy(scheduleEndMillis = merged)
                                }
                            }
                            activePicker = null
                        },
                        modifier = Modifier.testTag("admin_date_picker_confirm")
                    ) {
                        Text("Pilih")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activePicker = null }) { Text("Batal") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }
        SchedulePickTarget.START_TIME, SchedulePickTarget.END_TIME -> {
            val isStart = activePicker == SchedulePickTarget.START_TIME
            val currentMillis = if (isStart) activePolicy.scheduleStartMillis else activePolicy.scheduleEndMillis
            val cal = remember(currentMillis, isStart) {
                Calendar.getInstance().apply {
                    if (currentMillis > 0L) {
                        timeInMillis = currentMillis
                    } else {
                        set(Calendar.HOUR_OF_DAY, if (isStart) 7 else 17)
                        set(Calendar.MINUTE, 0)
                    }
                }
            }
            val timePickerState = rememberTimePickerState(
                initialHour = cal.get(Calendar.HOUR_OF_DAY),
                initialMinute = cal.get(Calendar.MINUTE),
                is24Hour = true
            )
            AlertDialog(
                onDismissRequest = { activePicker = null },
                title = { Text(if (isStart) "Jam Mulai Ulangan" else "Jam Selesai Ulangan") },
                text = { TimePicker(state = timePickerState) },
                confirmButton = {
                    Button(
                        onClick = {
                            updateActivePolicy { cur ->
                                val base = (if (isStart) cur.scheduleStartMillis else cur.scheduleEndMillis)
                                    .takeIf { it > 0L } ?: System.currentTimeMillis()
                                val updatedCal = Calendar.getInstance().apply {
                                    timeInMillis = base
                                    set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                                    set(Calendar.MINUTE, timePickerState.minute)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                if (isStart) cur.copy(scheduleStartMillis = updatedCal.timeInMillis)
                                else cur.copy(scheduleEndMillis = updatedCal.timeInMillis)
                            }
                            activePicker = null
                        },
                        modifier = Modifier.testTag("admin_time_picker_confirm")
                    ) {
                        Text("Simpan Jam")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activePicker = null }) { Text("Batal") }
                }
            )
        }
        null -> Unit
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kontrol Akses & Jadwal Ulangan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Atur status (Terbuka/Terjadwal/Ditutup), batas kesempatan per NIS & Bab, serta target siswa per kelas atau bersama.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Per-class isolation summary badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClassLevel.entries.forEach { lvl ->
                    val pol = draftPolicies[lvl] ?: ClassUlanganPolicy(lvl)
                    val summary = buildString {
                        append(lvl.label)
                        append(": ")
                        append(
                            when (pol.availabilityMode) {
                                UlanganAvailabilityMode.OPEN -> "Bebas"
                                UlanganAvailabilityMode.SCHEDULED -> "Terjadwal"
                                UlanganAvailabilityMode.CLOSED -> "Ditutup"
                            }
                        )
                        if (pol.maxAttempts > 0) append(" • Maks ${pol.maxAttempts}x")
                        when (pol.targetMode) {
                            UlanganTargetMode.ALL_REGISTERED -> Unit
                            UlanganTargetMode.SPECIFIC_CLASSROOMS -> append(" • ${pol.targetClassRooms.size} Kelas")
                            UlanganTargetMode.REMEDIAL_NIS -> append(" • Remidi ${pol.remedialNisList.size} NIS")
                        }
                    }
                    Surface(
                        color = when (pol.availabilityMode) {
                            UlanganAvailabilityMode.OPEN -> MaterialTheme.colorScheme.secondaryContainer
                            UlanganAvailabilityMode.SCHEDULED -> MaterialTheme.colorScheme.tertiaryContainer
                            UlanganAvailabilityMode.CLOSED -> MaterialTheme.colorScheme.errorContainer
                        },
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            HorizontalDivider()

            // Scope Switcher: Semua Kelas vs Kelas X / XI / XII
            Text("Pilih Ruang Lingkup Kelas", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedScope == null,
                    onClick = { selectedScope = null },
                    label = { Text("Semua Kelas (Kendali Bersama)") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("admin_ulangan_scope_all")
                )
                ClassLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = selectedScope == lvl,
                        onClick = { selectedScope = lvl },
                        label = { Text(lvl.label) },
                        leadingIcon = {
                            Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("admin_ulangan_scope_${lvl.code}")
                    )
                }
            }

            if (selectedScope == null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (allClassesIdentical) {
                            "Mode Kendali Bersama aktif: Kelas X, XI, dan XII saat ini memiliki aturan seragam. Perubahan di sini diterapkan ke ketiga kelas sekaligus."
                        } else {
                            "Mode Kendali Bersama aktif: Kelas X, XI, dan XII saat ini memiliki aturan berbeda. Menekan 'Terapkan ke Semua Kelas' akan menyamakan aturan X, XI, dan XII."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                Text(
                    text = "Mengatur khusus ${selectedScope!!.label} — tidak memengaruhi jenjang kelas lainnya.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // 1. Status Akses Ulangan
            Text("1. Status Akses Ulangan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UlanganAvailabilityMode.entries.forEach { mode ->
                    val icon = when (mode) {
                        UlanganAvailabilityMode.OPEN -> Icons.Rounded.LockOpen
                        UlanganAvailabilityMode.SCHEDULED -> Icons.Rounded.Schedule
                        UlanganAvailabilityMode.CLOSED -> Icons.Rounded.Lock
                    }
                    FilterChip(
                        selected = activePolicy.availabilityMode == mode,
                        onClick = { updateActivePolicy { it.copy(availabilityMode = mode) } },
                        label = { Text(mode.label) },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("admin_ulangan_mode_${mode.code}")
                    )
                }
            }
            Text(
                text = activePolicy.availabilityMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Jadwal Pickers
            if (activePolicy.availabilityMode == UlanganAvailabilityMode.SCHEDULED) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Jadwal Buka & Tutup Ulangan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    updateActivePolicy {
                                        it.copy(scheduleStartMillis = now, scheduleEndMillis = now + 2 * 3600_000L)
                                    }
                                },
                                modifier = Modifier.testTag("admin_schedule_preset_2h")
                            ) {
                                Text("Mulai Sekarang (2 Jam)")
                            }
                            OutlinedButton(
                                onClick = {
                                    val startCal = Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 7)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                    }
                                    val endCal = Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 17)
                                        set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0)
                                    }
                                    updateActivePolicy {
                                        it.copy(
                                            scheduleStartMillis = startCal.timeInMillis,
                                            scheduleEndMillis = endCal.timeInMillis
                                        )
                                    }
                                }
                            ) {
                                Text("Hari Ini 07:00–17:00")
                            }
                        }

                        ScheduleRowControl(
                            label = "Waktu Mulai",
                            formattedValue = AccessPolicy.formatDateTimeId(activePolicy.scheduleStartMillis),
                            dateTag = "admin_schedule_start_date_btn",
                            timeTag = "admin_schedule_start_time_btn",
                            onPickDate = { activePicker = SchedulePickTarget.START_DATE },
                            onPickTime = { activePicker = SchedulePickTarget.START_TIME }
                        )

                        ScheduleRowControl(
                            label = "Waktu Selesai",
                            formattedValue = AccessPolicy.formatDateTimeId(activePolicy.scheduleEndMillis),
                            dateTag = "admin_schedule_end_date_btn",
                            timeTag = "admin_schedule_end_time_btn",
                            onPickDate = { activePicker = SchedulePickTarget.END_DATE },
                            onPickTime = { activePicker = SchedulePickTarget.END_TIME }
                        )

                        if (activePolicy.scheduleStartMillis > 0L &&
                            activePolicy.scheduleEndMillis > 0L &&
                            activePolicy.scheduleEndMillis <= activePolicy.scheduleStartMillis
                        ) {
                            Text(
                                text = "Waktu selesai harus lebih akhir daripada waktu mulai.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 2. Batas Kesempatan Berdasarkan NIS & Materi
            Text("2. Batas Kesempatan (per NIS & Materi/Bab)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "Bebas (0)", 1 to "1x", 2 to "2x", 3 to "3x").forEach { (preset, label) ->
                    FilterChip(
                        selected = activePolicy.maxAttempts == preset,
                        onClick = { updateActivePolicy { it.copy(maxAttempts = preset) } },
                        label = { Text(label) },
                        modifier = Modifier.testTag("admin_ulangan_max_attempt_$preset")
                    )
                }
            }
            OutlinedTextField(
                value = if (activePolicy.maxAttempts == 0) "0" else activePolicy.maxAttempts.toString(),
                onValueChange = { raw ->
                    val parsed = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 20) ?: 0
                    updateActivePolicy { it.copy(maxAttempts = parsed) }
                },
                label = { Text("Maksimal Kesempatan per NIS & Bab (0 = Tak Terbatas, maks. 20)") },
                supportingText = {
                    Text(
                        if (activePolicy.maxAttempts == 0) {
                            "Setiap NIS dapat mengulang tanpa batas pada masing-masing bab."
                        } else {
                            "Setiap NIS dibatasi maksimal ${activePolicy.maxAttempts} kali pada tiap Bab & Ulangan Utama."
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_ulangan_max_attempts_input")
            )

            HorizontalDivider()

            // 3. Target Akses Ulangan
            Text("3. Target Akses Ulangan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UlanganTargetMode.entries.forEach { target ->
                    FilterChip(
                        selected = activePolicy.targetMode == target,
                        onClick = { updateActivePolicy { it.copy(targetMode = target) } },
                        label = { Text(target.label) },
                        modifier = Modifier.testTag("admin_ulangan_target_${target.code}")
                    )
                }
            }
            Text(
                text = activePolicy.targetMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (activePolicy.targetMode == UlanganTargetMode.SPECIFIC_CLASSROOMS) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Pilih Rombel / Kelas Tujuan (${activePolicy.targetClassRooms.size} dipilih)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (scopedClassRooms.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                scopedClassRooms.forEach { room ->
                                    val picked = activePolicy.targetClassRooms.any { it.equals(room, ignoreCase = true) }
                                    FilterChip(
                                        selected = picked,
                                        onClick = {
                                            updateActivePolicy { cur ->
                                                val next = if (picked) {
                                                    cur.targetClassRooms.filterNot { it.equals(room, ignoreCase = true) }
                                                } else {
                                                    cur.targetClassRooms + room
                                                }
                                                cur.copy(targetClassRooms = next)
                                            }
                                        },
                                        label = { Text(room) },
                                        leadingIcon = if (picked) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                        } else null
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Belum ada data rombel di daftar murid untuk pilihan ini. Ketik nama kelas di bawah.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        var roomInputText by remember(selectedScope, activePolicy.targetClassRooms) {
                            mutableStateOf(activePolicy.targetClassRooms.joinToString(", "))
                        }
                        OutlinedTextField(
                            value = roomInputText,
                            onValueChange = { raw ->
                                roomInputText = raw
                                val parsed = raw.split(',', ';', '\n')
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                                updateActivePolicy { it.copy(targetClassRooms = parsed) }
                            },
                            label = { Text("Daftar Kelas (pisah koma, misal: X IPA 1, X IPA 2)") },
                            modifier = Modifier.fillMaxWidth().testTag("admin_ulangan_target_rooms_input")
                        )
                    }
                }
            }

            if (activePolicy.targetMode == UlanganTargetMode.REMEDIAL_NIS) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Daftar NIS Peserta Remidi (${activePolicy.remedialNisList.size} siswa)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        var nisInputText by remember(selectedScope, activePolicy.remedialNisList) {
                            mutableStateOf(activePolicy.remedialNisList.joinToString(", "))
                        }
                        OutlinedTextField(
                            value = nisInputText,
                            onValueChange = { raw ->
                                nisInputText = raw
                                val parsed = raw.split(',', ';', '\n', ' ')
                                    .map { AccessPolicy.sanitizeNisInput(it.trim()) }
                                    .filter { it.isNotEmpty() }
                                    .distinct()
                                updateActivePolicy { it.copy(remedialNisList = parsed) }
                            },
                            label = { Text("Ketik / Tempel NIS Remidi (maks. 6 digit, pisah koma/baris baru)") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().testTag("admin_ulangan_remedial_nis_input")
                        )

                        if (scopedStudents.isNotEmpty()) {
                            OutlinedTextField(
                                value = studentSearchQuery,
                                onValueChange = { studentSearchQuery = it },
                                label = { Text("Cari & centang murid dari daftar terdaftar...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_ulangan_remedial_search_input")
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    filteredStudents.forEach { st ->
                                        val isPicked = activePolicy.remedialNisList.any { it.equals(st.nis.trim(), ignoreCase = true) }
                                        FilterChip(
                                            selected = isPicked,
                                            onClick = {
                                                updateActivePolicy { cur ->
                                                    val next = if (isPicked) {
                                                        cur.remedialNisList.filterNot { it.equals(st.nis.trim(), ignoreCase = true) }
                                                    } else {
                                                        cur.remedialNisList + st.nis.trim()
                                                    }
                                                    nisInputText = next.joinToString(", ")
                                                    cur.copy(remedialNisList = next)
                                                }
                                            },
                                            label = { Text("${st.nis} • ${st.fullName} (${st.classRoom})") },
                                            leadingIcon = if (isPicked) {
                                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val toValidate = activePolicy
                    if (toValidate.availabilityMode == UlanganAvailabilityMode.SCHEDULED &&
                        toValidate.scheduleStartMillis > 0L &&
                        toValidate.scheduleEndMillis > 0L &&
                        toValidate.scheduleEndMillis <= toValidate.scheduleStartMillis
                    ) {
                        onNotify("Waktu selesai jadwal harus setelah waktu mulai.")
                        return@Button
                    }
                    if (toValidate.targetMode == UlanganTargetMode.SPECIFIC_CLASSROOMS && toValidate.targetClassRooms.isEmpty()) {
                        onNotify("Isi minimal 1 nama kelas untuk target 'Kelas Tertentu'.")
                        return@Button
                    }
                    if (toValidate.targetMode == UlanganTargetMode.REMEDIAL_NIS && toValidate.remedialNisList.isEmpty()) {
                        onNotify("Isi minimal 1 NIS siswa untuk target 'Remidi Berdasarkan NIS'.")
                        return@Button
                    }

                    val finalMap = if (selectedScope == null) {
                        ClassLevel.entries.associateWith { lvl -> sharedDraft.copy(classLevel = lvl).normalized() }
                    } else {
                        draftPolicies.mapValues { (lvl, pol) -> pol.copy(classLevel = lvl).normalized() }
                    }
                    draftPolicies = finalMap
                    onSaveUlanganPolicies(finalMap)
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_ulangan_policy_button")
            ) {
                Text(
                    text = if (selectedScope == null) {
                        "Terapkan ke Semua Kelas (X, XI & XII)"
                    } else {
                        "Simpan Pengaturan Akses ${selectedScope!!.label}"
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleRowControl(
    label: String,
    formattedValue: String,
    dateTag: String,
    timeTag: String,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label: $formattedValue", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = onPickDate, modifier = Modifier.testTag(dateTag)) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Atur Tanggal")
            }
            OutlinedButton(onClick = onPickTime, modifier = Modifier.testTag(timeTag)) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Atur Jam")
            }
        }
    }
}

private fun localMillisToUtcPickerDate(localMillis: Long): Long {
    val calLocal = Calendar.getInstance().apply {
        if (localMillis > 0L) timeInMillis = localMillis
    }
    val calUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(
            calLocal.get(Calendar.YEAR),
            calLocal.get(Calendar.MONTH),
            calLocal.get(Calendar.DAY_OF_MONTH),
            0,
            0,
            0
        )
    }
    return calUtc.timeInMillis
}

private fun mergeUtcDateWithLocalTime(
    utcDateMillis: Long,
    existingLocalMillis: Long,
    defaultHour: Int,
    defaultMinute: Int
): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcDateMillis
    }
    val timeCal = Calendar.getInstance().apply {
        if (existingLocalMillis > 0L) {
            timeInMillis = existingLocalMillis
        } else {
            set(Calendar.HOUR_OF_DAY, defaultHour)
            set(Calendar.MINUTE, defaultMinute)
        }
    }
    return Calendar.getInstance().apply {
        clear()
        set(
            utcCal.get(Calendar.YEAR),
            utcCal.get(Calendar.MONTH),
            utcCal.get(Calendar.DAY_OF_MONTH),
            timeCal.get(Calendar.HOUR_OF_DAY),
            timeCal.get(Calendar.MINUTE),
            0
        )
    }.timeInMillis
}
