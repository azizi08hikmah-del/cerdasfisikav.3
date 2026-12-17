package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccessPolicy
import com.example.data.AppThemePreference
import com.example.data.StudentSession
import com.example.ui.theme.StudyTheme

@Composable
fun ThemeToggleIconButton(
    themePreference: AppThemePreference,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = when (themePreference) {
        AppThemePreference.LIGHT -> false
        AppThemePreference.DARK -> true
        AppThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    IconButton(
        onClick = onToggleTheme,
        modifier = modifier
            .size(48.dp)
            .testTag("theme_toggle_button")
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDark) "Ubah ke tema terang" else "Ubah ke tema gelap",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
fun ThemeSelectorCard(
    themePreference: AppThemePreference,
    onSelectTheme: (AppThemePreference) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SettingsBrightness,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Tampilan Tema Aplikasi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Pilih tampilan terang, gelap, atau ikuti pengaturan perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppThemePreference.entries.forEach { option ->
                    val icon = when (option) {
                        AppThemePreference.LIGHT -> Icons.Rounded.LightMode
                        AppThemePreference.DARK -> Icons.Rounded.DarkMode
                        AppThemePreference.SYSTEM -> Icons.Rounded.SettingsBrightness
                    }
                    val shortLabel = when (option) {
                        AppThemePreference.SYSTEM -> "Sistem"
                        else -> option.label
                    }
                    FilterChip(
                        selected = themePreference == option,
                        onClick = { onSelectTheme(option) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                text = shortLabel,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_option_${option.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun StudentAccessStatusBanner(
    isAdmin: Boolean,
    studentSession: StudentSession,
    onRequestNisLogin: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = StudyTheme.colors
    val (bgColor, accentColor, contentColor) = when {
        isAdmin -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        studentSession.isActiveStudent -> Triple(
            semantic.successContainer,
            semantic.successAccent,
            semantic.onSuccessContainer
        )
        else -> Triple(
            semantic.marigoldContainer,
            semantic.marigoldAccent,
            semantic.onMarigoldContainer
        )
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        isAdmin || studentSession.isActiveStudent -> Icons.Rounded.VerifiedUser
                        else -> Icons.Rounded.PersonOutline
                    },
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    when {
                        isAdmin -> {
                            Text(
                                text = "Mode Admin / Guru",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            Text(
                                text = "Semua materi X–XII, Kuis Kartu, dan Ulangan terbuka.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.9f)
                            )
                        }
                        studentSession.isActiveStudent -> {
                            val kelasDisplay = studentSession.classRoom.ifBlank { studentSession.classLevel.label }
                            val jkDisplay = studentSession.gender.trim().ifBlank { "-" }
                            Text(
                                text = "Siswa Aktif",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            Text(
                                text = studentSession.fullName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            Text(
                                text = "NIS ${studentSession.nis} • $kelasDisplay • $jkDisplay",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = contentColor.copy(alpha = 0.92f)
                            )
                            Text(
                                text = "Akses penuh materi ${studentSession.classLevel.label}, Latihan, Kuis & Ulangan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.88f)
                            )
                        }
                        else -> {
                            Text(
                                text = "Mode Tamu (Akses Terbatas)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            Text(
                                text = "Hanya bisa buka materi Bab 1 tiap kelas & latihannya. Masuk NIS untuk Kuis & Ulangan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }
            if (!isAdmin) {
                if (studentSession.isActiveStudent) {
                    OutlinedIconButton(
                        onClick = onLogout,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("student_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Keluar akun",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onRequestNisLogin,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("open_nis_login_button")
                    ) {
                        Text("Masuk NIS", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
fun NisActivationDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var nisInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        icon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
        title = { Text("Masuk Sebagai Siswa Aktif") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan NIS yang telah didaftarkan Admin/Guru untuk membuka seluruh materi sesuai tingkat kelasmu, Kuis 30 Kartu, dan Ulangan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = nisInput,
                    onValueChange = { raw ->
                        nisInput = AccessPolicy.sanitizeNisInput(raw)
                    },
                    label = { Text("Nomor Induk Siswa (Maks. 6 Digit)") },
                    placeholder = { Text("Contoh: 202601") },
                    supportingText = {
                        Text("Hanya angka, maks. ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit (${nisInput.length}/${AccessPolicy.MAX_STUDENT_NIS_DIGITS})")
                    },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!isLoading && AccessPolicy.isValidStudentNis(nisInput)) onConfirm(nisInput)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("nis_login_input")
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nisInput) },
                enabled = !isLoading && AccessPolicy.isValidStudentNis(nisInput),
                modifier = Modifier.testTag("nis_login_confirm_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Verifikasi NIS")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Tetap Tamu")
            }
        }
    )
}
