package com.example.ui

import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.MultiWindowModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AssessmentMode
import com.example.data.CurriculumCatalog
import com.example.data.QuestionOptionCodec
import com.example.data.QuestionType
import com.example.ui.components.MathText
import com.example.ui.components.OptionContentView
import com.example.ui.components.ZoomableMediaImage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MarigoldAmber
import com.example.ui.theme.StudyTheme

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssessmentSessionScreen(
    session: AssessmentSessionState,
    onSelectOption: (Int) -> Unit,
    onToggleHint: () -> Unit,
    onCheckLatihan: () -> Unit,
    onToggleFlag: () -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSubmit: () -> Unit,
    onExit: () -> Unit,
    onOpenRecommendedSubChapter: (String) -> Unit,
    onRegisterForceExitViolation: (String) -> Unit = {},
    onDismissViolationWarning: () -> Unit = {},
    onVerifyExitPassword: (String) -> Boolean = { true },
    showUlanganReview: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isExamLockActive = session.isAntiCheatLocked

    var showExitPasswordDialog by remember { mutableStateOf(false) }
    var exitPasswordInput by remember { mutableStateOf("") }
    var exitPasswordError by remember { mutableStateOf<String?>(null) }
    var showExitPasswordChars by remember { mutableStateOf(false) }
    var isInMultiWindow by remember(activity) {
        mutableStateOf(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInMultiWindowMode == true
        )
    }

    val latestViolationCallback by rememberUpdatedState(onRegisterForceExitViolation)
    val latestExamLockActive by rememberUpdatedState(isExamLockActive)
    var lastViolationAtMs by remember { mutableLongStateOf(0L) }
    var observedPinned by remember { mutableStateOf(false) }

    fun triggerDebouncedViolation(violationType: String) {
        if (!latestExamLockActive) return
        val now = System.currentTimeMillis()
        if (now - lastViolationAtMs >= 1500L) {
            lastViolationAtMs = now
            latestViolationCallback(violationType)
        }
    }

    // 1. Hardware Back interception
    BackHandler {
        if (isExamLockActive) {
            exitPasswordError = null
            showExitPasswordDialog = true
        } else {
            onExit()
        }
    }

    // 2. Anti-Screenshot, Anti-Screen-Record & Anti-Recents Snapshot (FLAG_SECURE)
    DisposableEffect(activity, isExamLockActive) {
        val window = activity?.window
        if (isExamLockActive && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching { activity.setRecentsScreenshotEnabled(false) }
            }
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null) {
                runCatching { activity.setRecentsScreenshotEnabled(true) }
            }
        }
    }

    // 3. Screen Pinning (Lock Task) while Ulangan is active
    DisposableEffect(activity, isExamLockActive) {
        val am = activity?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (isExamLockActive && activity != null) {
            val currentMode = am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
            if (currentMode == ActivityManager.LOCK_TASK_MODE_NONE) {
                runCatching { activity.startLockTask() }
            }
        }
        onDispose {
            observedPinned = false
            val currentMode = am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
            if (currentMode == ActivityManager.LOCK_TASK_MODE_PINNED && activity != null) {
                runCatching { activity.stopLockTask() }
            }
        }
    }

    // 4. Multi-window (Split-Screen) blocking
    DisposableEffect(activity, isExamLockActive) {
        if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val listener = Consumer<MultiWindowModeChangedInfo> { info ->
                isInMultiWindow = info.isInMultiWindowMode
                if (info.isInMultiWindowMode && latestExamLockActive) {
                    triggerDebouncedViolation("SPLIT_SCREEN")
                }
            }
            activity.addOnMultiWindowModeChangedListener(listener)
            onDispose {
                activity.removeOnMultiWindowModeChangedListener(listener)
            }
        } else {
            onDispose { }
        }
    }

    // 5. Force-exit / app-switch / unpin lifecycle monitoring
    DisposableEffect(lifecycleOwner, activity, isExamLockActive) {
        if (!isExamLockActive || activity == null) {
            onDispose { }
        } else {
            val powerManager = activity.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val activityManager = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val observer = LifecycleEventObserver { _, event ->
                if (!latestExamLockActive) return@LifecycleEventObserver
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        val lockState = activityManager?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
                        if (lockState == ActivityManager.LOCK_TASK_MODE_PINNED) {
                            observedPinned = true
                        } else if (observedPinned && lockState == ActivityManager.LOCK_TASK_MODE_NONE) {
                            // User forcibly unpinned Screen Pinning during exam
                            observedPinned = false
                            triggerDebouncedViolation("LEPAS_SEMATAN")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInMultiWindowMode) {
                            isInMultiWindow = true
                            triggerDebouncedViolation("SPLIT_SCREEN")
                        } else {
                            isInMultiWindow = false
                        }
                    }
                    Lifecycle.Event.ON_STOP -> {
                        val rotating = activity.isChangingConfigurations
                        val screenOn = powerManager?.isInteractive != false
                        if (!rotating && screenOn) {
                            triggerDebouncedViolation("PINDAH_APP_TAB")
                        }
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    if (session.isSubmitted) {
        AssessmentSummaryView(
            session = session,
            showUlanganReview = showUlanganReview,
            onExit = onExit,
            onOpenRecommendedSubChapter = onOpenRecommendedSubChapter,
            modifier = modifier
        )
        return
    }

    if (session.questions.isEmpty()) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(session.title, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${session.mode.label} • 0 Soal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onExit) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                        }
                    }
                )
            },
            modifier = modifier
        ) { innerPadding ->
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
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Quiz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = "Soal Latihan Kosong",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Belum ada soal latihan yang tersimpan untuk sub bab ini. Admin dapat menambahkan soal melalui Panel Admin → Input Soal.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onExit,
                            modifier = Modifier.fillMaxWidth().testTag("latihan_empty_back_button")
                        ) {
                            Text("Kembali ke Materi")
                        }
                    }
                }
            }
        }
        return
    }

    val semantic = StudyTheme.colors
    var showSubmitConfirm by remember { mutableStateOf(false) }
    val question = session.currentQuestion ?: return
    val idx = session.currentIndex
    val selectedSet = session.selectedAnswers[idx].orEmpty()
    val isLatihanChecked = session.mode == AssessmentMode.LATIHAN && idx in session.checkedLatihanIndices
    val showHint = idx in session.revealedHints
    val isFlagged = idx in session.flaggedIndices
    val isLastQuestion = idx == session.questions.lastIndex

    if (showExitPasswordDialog && isExamLockActive) {
        AlertDialog(
            onDismissRequest = {
                showExitPasswordDialog = false
                exitPasswordInput = ""
                exitPasswordError = null
            },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Keluar dari Ulangan?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Ulangan berada dalam mode aman anti-kecurangan. Masukkan Password Keluar Ulangan dari Pengawas/Admin. Jika keluar dengan password, ulangan otomatis dinyatakan selesai dan nilai langsung disimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exitPasswordInput,
                        onValueChange = {
                            exitPasswordInput = it
                            exitPasswordError = null
                        },
                        label = { Text("Password Keluar Ulangan") },
                        singleLine = true,
                        visualTransformation = if (showExitPasswordChars) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showExitPasswordChars = !showExitPasswordChars }) {
                                Icon(
                                    imageVector = if (showExitPasswordChars) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showExitPasswordChars) "Sembunyikan password" else "Tampilkan password"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ulangan_exit_password_input")
                    )
                    if (!exitPasswordError.isNullOrBlank()) {
                        Text(
                            text = exitPasswordError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onVerifyExitPassword(exitPasswordInput)) {
                            showExitPasswordDialog = false
                            exitPasswordInput = ""
                            exitPasswordError = null
                        } else {
                            exitPasswordError = "Password keluar ulangan salah."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("ulangan_exit_confirm_button")
                ) {
                    Text("Selesaikan & Keluar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExitPasswordDialog = false
                        exitPasswordInput = ""
                        exitPasswordError = null
                    },
                    modifier = Modifier.testTag("ulangan_exit_cancel_button")
                ) {
                    Text("Lanjut Ulangan")
                }
            }
        )
    }

    if (isExamLockActive && !session.pendingViolationWarning.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = {
                Text("Peringatan Pelanggaran (${session.exitViolationCount}/${session.maxExitViolations})")
            },
            text = {
                Text(
                    text = session.pendingViolationWarning,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = onDismissViolationWarning,
                    modifier = Modifier.testTag("ulangan_violation_ack_button")
                ) {
                    Text("Saya Mengerti & Lanjutkan")
                }
            }
        )
    }

    if (isExamLockActive && isInMultiWindow) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Layar Terbagi Dilarang") },
            text = {
                Text(
                    text = "Mode Split-Screen / Layar Terbagi tidak diperbolehkan selama ulangan berlangsung. Kembalikan aplikasi ke layar penuh untuk melanjutkan.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = {
                    showExitPasswordDialog = true
                }) {
                    Text("Keluar dgn Password")
                }
            }
        )
    }

    if (showSubmitConfirm) {
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text(stringResource(R.string.ulangan_confirm_title)) },
            text = { Text(stringResource(R.string.ulangan_confirm_body)) },
            confirmButton = {
                Button(onClick = {
                    showSubmitConfirm = false
                    onSubmit()
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(session.title, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${session.mode.label} • Soal ${idx + 1} dari ${session.questions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (isExamLockActive) {
                                exitPasswordError = null
                                showExitPasswordDialog = true
                            } else {
                                onExit()
                            }
                        },
                        modifier = Modifier.testTag("assessment_exit_button")
                    ) {
                        Icon(
                            imageVector = if (isExamLockActive) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isExamLockActive) "Keluar ulangan dengan password" else "Keluar sesi"
                        )
                    }
                },
                actions = {
                    if (session.mode == AssessmentMode.ULANGAN && session.timeLimitSeconds > 0) {
                        val rem = session.remainingSeconds
                        val mins = rem / 60
                        val secs = rem % 60
                        val badgeBg = if (rem <= 60) semantic.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                        val badgeFg = if (rem <= 60) semantic.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        Surface(
                            color = badgeBg,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = badgeFg, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = badgeFg
                                )
                            }
                        }
                    }
                    if (session.mode == AssessmentMode.ULANGAN) {
                        IconButton(onClick = onToggleFlag) {
                            Icon(
                                imageVector = if (isFlagged) Icons.Rounded.Flag else Icons.Rounded.OutlinedFlag,
                                contentDescription = stringResource(R.string.ulangan_flag),
                                tint = if (isFlagged) MarigoldAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LinearProgressIndicator(
                progress = { (idx + 1).toFloat() / session.questions.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(5.dp)
            )

            if (isExamLockActive) {
                val hasWarnings = session.exitViolationCount > 0
                val secBg = if (hasWarnings) semantic.errorContainer else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                val secFg = if (hasWarnings) semantic.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
                Surface(
                    color = secBg,
                    modifier = Modifier.fillMaxWidth().testTag("ulangan_security_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (hasWarnings) Icons.Rounded.WarningAmber else Icons.Rounded.Security,
                                contentDescription = null,
                                tint = secFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Mode Aman • Anti-Screenshot & Anti-Keluar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = secFg,
                                maxLines = 1
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Keluar: ${session.exitViolationCount}/${session.maxExitViolations}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (hasWarnings) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Navigator in Ulangan
            if (session.mode == AssessmentMode.ULANGAN) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(session.questions) { qIndex, _ ->
                        val answered = session.selectedAnswers[qIndex]?.isNotEmpty() == true
                        val flagged = qIndex in session.flaggedIndices
                        val current = qIndex == idx
                        val (bg, fg) = when {
                            current -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
                            flagged -> semantic.marigoldContainer to semantic.onMarigoldContainer
                            answered -> semantic.successContainer to semantic.onSuccessContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = CircleShape,
                            color = bg,
                            border = if (current) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { onJumpToQuestion(qIndex) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${qIndex + 1}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "${question.classLevel.label} • ${question.topicTag}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = question.questionType.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                item {
                    MathText(
                        text = question.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (question.imageUri.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ZoomableMediaImage(
                            imageUri = question.imageUri,
                            contentDescription = "Gambar soal ${idx + 1}",
                            title = "Gambar Soal #${idx + 1}",
                            tagName = "assessment_question_image"
                        )
                    }
                    if (question.questionType == QuestionType.KOMPLEKS) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Pilih 2 atau 3 jawaban benar (${selectedSet.size} dipilih):",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Options
                val letters = listOf("A", "B", "C", "D", "E")
                itemsIndexed(question.options) { optIndex, optText ->
                    val isSelected = optIndex in selectedSet
                    val isCorrectOption = optIndex in question.correctIndices
                    val (cardBg, textColor, border) = when {
                        isLatihanChecked && isCorrectOption -> Triple(
                            semantic.successContainer,
                            semantic.onSuccessContainer,
                            BorderStroke(1.8.dp, semantic.successAccent)
                        )
                        isLatihanChecked && isSelected && !isCorrectOption -> Triple(
                            semantic.errorContainer,
                            semantic.onErrorContainer,
                            BorderStroke(1.8.dp, semantic.errorAccent)
                        )
                        isSelected -> Triple(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                            BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary)
                        )
                        else -> Triple(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.onSurface,
                            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        )
                    }

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = border,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLatihanChecked) { onSelectOption(optIndex) }
                            .testTag("option_$optIndex")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (question.questionType == QuestionType.KOMPLEKS) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = if (!isLatihanChecked) { _ -> onSelectOption(optIndex) } else null
                                )
                            } else {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = if (!isLatihanChecked) { -> onSelectOption(optIndex) } else null
                                )
                            }
                            val prefix = if (question.questionType == QuestionType.BENAR_SALAH) "" else "${letters.getOrElse(optIndex) { "${optIndex + 1}" }}. "
                            OptionContentView(
                                rawOption = optText,
                                prefix = prefix,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                textColor = textColor,
                                optionLabelForZoom = if (question.questionType == QuestionType.BENAR_SALAH) {
                                    "Opsi ${optIndex + 1}"
                                } else {
                                    "Opsi ${letters.getOrElse(optIndex) { "${optIndex + 1}" }}"
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Latihan Hint
                if (session.mode == AssessmentMode.LATIHAN && question.hint.isNotBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = onToggleHint) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (showHint) "Sembunyikan Petunjuk" else stringResource(R.string.latihan_show_hint))
                            }
                            if (showHint) {
                                Surface(color = semantic.marigoldContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                    MathText(
                                        text = "Petunjuk: ${question.hint}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = semantic.onMarigoldContainer,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Latihan Feedback
                if (isLatihanChecked) {
                    val isRight = question.isCorrectSelection(selectedSet)
                    val resBg = if (isRight) semantic.successContainer else semantic.errorContainer
                    val resFg = if (isRight) semantic.onSuccessContainer else semantic.onErrorContainer
                    val resAccent = if (isRight) semantic.successAccent else semantic.errorAccent
                    item {
                        Surface(
                            color = resBg,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (isRight) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = resAccent
                                    )
                                    Text(
                                        text = if (isRight) "Jawaban Tepat!" else "Jawaban Kurang Tepat",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = resFg
                                    )
                                }
                                if (question.explanation.isNotBlank()) {
                                    MathText(
                                        text = question.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = resFg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Action Bar
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (idx > 0) {
                        OutlinedButton(onClick = onPrevious) {
                            Text(stringResource(R.string.assessment_prev))
                        }
                    }

                    if (session.mode == AssessmentMode.LATIHAN && !isLatihanChecked) {
                        Button(
                            onClick = onCheckLatihan,
                            enabled = selectedSet.isNotEmpty(),
                            modifier = Modifier.weight(1f).testTag("check_answer_button")
                        ) {
                            Text(stringResource(R.string.latihan_check_answer))
                        }
                    } else if (!isLastQuestion) {
                        Button(
                            onClick = onNext,
                            modifier = Modifier.weight(1f).testTag("next_question_button")
                        ) {
                            Text(stringResource(R.string.assessment_next))
                        }
                    } else {
                        Button(
                            onClick = {
                                if (session.mode == AssessmentMode.ULANGAN) showSubmitConfirm = true else onSubmit()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f).testTag("finish_assessment_button")
                        ) {
                            Text(
                                text = if (session.mode == AssessmentMode.ULANGAN) stringResource(R.string.ulangan_submit)
                                else stringResource(R.string.assessment_finish)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssessmentSummaryView(
    session: AssessmentSessionState,
    showUlanganReview: Boolean,
    onExit: () -> Unit,
    onOpenRecommendedSubChapter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = StudyTheme.colors
    val letters = listOf("A", "B", "C", "D", "E")
    val canShowReview = session.mode != AssessmentMode.ULANGAN || showUlanganReview
    val recommendedSubChapters = remember(session, canShowReview) {
        if (!canShowReview) {
            emptyList()
        } else {
            session.questions.filterIndexed { i, q ->
                !q.isCorrectSelection(session.selectedAnswers[i].orEmpty())
            }.mapNotNull { q -> CurriculumCatalog.getSubChapter(q.subChapterId) }
                .distinctBy { it.id }
        }
    }

    val summaryBg = if (session.passed) semantic.successContainer else semantic.errorContainer
    val summaryFg = if (session.passed) semantic.onSuccessContainer else semantic.onErrorContainer
    val summaryAccent = if (session.passed) semantic.successAccent else semantic.errorAccent

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!session.completionReason.isNullOrBlank()) {
                item {
                    Surface(
                        color = semantic.marigoldContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().testTag("summary_completion_reason")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = semantic.onMarigoldContainer
                            )
                            Text(
                                text = session.completionReason,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.onMarigoldContainer
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = CardDefaults.cardColors(containerColor = summaryBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (session.passed) "Lulus! Pemahaman Fisika Baik" else "Perlu Mengulang Sub Bab Terkait",
                            style = MaterialTheme.typography.titleLarge,
                            color = summaryAccent,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${session.scorePercent}%",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.displayLarge,
                            color = summaryFg
                        )
                        Text(
                            text = "${session.correctCount} benar dari ${session.questions.size} soal • KKM ${session.passingScore}% • +${session.xpEarned} XP",
                            style = MaterialTheme.typography.bodyMedium,
                            color = summaryFg,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (!canShowReview) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth().testTag("summary_review_hidden_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Review soal disembunyikan",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Review Soal & Kunci Jawaban Disembunyikan",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Sesuai pengaturan pengawas/admin, daftar soal, kunci jawaban, dan pembahasan tidak ditampilkan setelah ulangan selesai agar jawaban tidak bocor ke peserta lain yang masih mengerjakan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                if (recommendedSubChapters.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Rekomendasi Sub Bab untuk Dipelajari Lagi", style = MaterialTheme.typography.titleMedium)
                            recommendedSubChapters.forEach { sub ->
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenRecommendedSubChapter(sub.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${sub.classLevel.label} • ${sub.chapterTitle}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                            Text(sub.title, style = MaterialTheme.typography.titleSmall)
                                        }
                                        Text("Pelajari →", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text("Pembahasan Lengkap", style = MaterialTheme.typography.titleMedium)
                }

                itemsIndexed(session.questions) { idx, q ->
                    val picked = session.selectedAnswers[idx].orEmpty()
                    val isRight = q.isCorrectSelection(picked)
                    val pickedText = if (picked.isEmpty()) "-" else picked.sorted().joinToString(", ") { i ->
                        val summary = QuestionOptionCodec.decode(q.options.getOrElse(i) { "" }).summaryLabel()
                        if (q.questionType == QuestionType.BENAR_SALAH) summary.ifBlank { "-" }
                        else "${letters.getOrElse(i) { "$i" }}. $summary"
                    }
                    val correctText = q.correctIndices.sorted().joinToString(", ") { i ->
                        val summary = QuestionOptionCodec.decode(q.options.getOrElse(i) { "" }).summaryLabel()
                        if (q.questionType == QuestionType.BENAR_SALAH) summary.ifBlank { "-" }
                        else "${letters.getOrElse(i) { "$i" }}. $summary"
                    }

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Soal #${idx + 1} • ${q.questionType.label}", style = MaterialTheme.typography.labelLarge)
                                Box(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .background(if (isRight) semantic.successContainer else semantic.errorContainer)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isRight) "Benar" else "Salah",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isRight) semantic.onSuccessContainer else semantic.onErrorContainer
                                    )
                                }
                            }
                            MathText(
                                text = q.prompt,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            MathText(
                                text = "Jawabanmu: $pickedText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            MathText(
                                text = "Kunci Jawaban: $correctText",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.successAccent
                            )
                            if (q.explanation.isNotBlank()) {
                                MathText(
                                    text = "Pembahasan: ${q.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth().testTag("summary_done_button")
                ) {
                    Text("Kembali ke Menu Utama")
                }
            }
        }
    }
}

