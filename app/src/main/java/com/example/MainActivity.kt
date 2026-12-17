package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.AccessPolicy
import com.example.data.AppThemePreference
import com.example.data.AssessmentMode
import com.example.data.ClassLevel
import com.example.data.CurriculumCatalog
import com.example.data.LearningRepository
import com.example.data.QuestionBank
import com.example.data.SyncDatabase
import com.example.data.SyncPreferencesRepository
import com.example.data.SyncSourceType
import com.example.data.ThemePreferencesRepository
import com.example.data.UlanganChapterPackage
import com.example.sync.DriveAuthOutcome
import com.example.sync.GoogleDriveMediaManager
import com.example.sync.LocalSyncServer
import com.example.sync.OFFLINE_LOCAL_USER_ID
import com.example.sync.SyncCoordinator
import com.example.ui.AdminScreen
import com.example.ui.AssessmentSessionScreen
import com.example.ui.EvaluasiHubScreen
import com.example.ui.HomeScreen
import com.example.ui.LearningViewModel
import com.example.ui.MateriDetailScreen
import com.example.ui.MateriListScreen
import com.example.ui.ProgresScreen
import com.example.ui.QuizCardGameScreen
import com.example.ui.UiState
import com.example.ui.components.NisActivationDialog
import com.example.ui.theme.CerdasBelajarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val themeRepo = remember(context) { ThemePreferencesRepository(context.applicationContext) }
            val themePreference by themeRepo.themePreference.collectAsStateWithLifecycle(
                initialValue = AppThemePreference.SYSTEM
            )
            val isDarkEffective = when (themePreference) {
                AppThemePreference.LIGHT -> false
                AppThemePreference.DARK -> true
                AppThemePreference.SYSTEM -> isSystemInDarkTheme()
            }
            val onToggleTheme: () -> Unit = {
                val target = if (isDarkEffective) AppThemePreference.LIGHT else AppThemePreference.DARK
                scope.launch { themeRepo.setThemePreference(target) }
            }
            val onSelectTheme: (AppThemePreference) -> Unit = { pref ->
                scope.launch { themeRepo.setThemePreference(pref) }
            }

            CerdasBelajarTheme(themePreference = themePreference) {
                AppNavigation(
                    themePreference = themePreference,
                    onToggleTheme = onToggleTheme,
                    onSelectTheme = onSelectTheme
                )
            }
        }
    }
}

private const val ROUTE_HOME = "home"
private const val ROUTE_MATERI = "materi"
private const val ROUTE_MATERI_DETAIL = "materi_detail/{subChapterId}"
private const val ROUTE_QUIZ = "quiz_kartu"
private const val ROUTE_EVALUASI = "evaluasi"
private const val ROUTE_PROGRES = "progres"
private const val ROUTE_ADMIN = "admin"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@Composable
fun AppNavigation(
    themePreference: AppThemePreference,
    onToggleTheme: () -> Unit,
    onSelectTheme: (AppThemePreference) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appContext = context.applicationContext

    val syncPrefs = remember(appContext) { SyncPreferencesRepository(appContext) }
    val syncDb = remember(appContext) { SyncDatabase.getInstance(appContext) }
    val firestore = remember(appContext) {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val syncCoordinator = remember(appContext, firestore, syncDb, syncPrefs) {
        SyncCoordinator(
            context = appContext,
            db = firestore,
            syncDao = syncDb.syncDao(),
            syncPrefs = syncPrefs,
            auth = Firebase.auth
        )
    }
    val localSyncServer = remember(appContext, syncDb, syncPrefs) {
        LocalSyncServer(
            context = appContext,
            syncDao = syncDb.syncDao(),
            onRemotePushReceived = { bundle ->
                syncPrefs.recordSync(
                    source = SyncSourceType.LOCAL_SERVER,
                    revision = bundle.revision,
                    serverLabel = bundle.serverName
                )
            }
        )
    }

    DisposableEffect(localSyncServer) {
        onDispose { localSyncServer.stop() }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Penyimpanan client terpusat pada ROM HP tanpa login Google; akun Google hanya dipakai Admin di tab Sinkron.
    key(OFFLINE_LOCAL_USER_ID) {
        AuthenticatedLearningApp(
            currentUserId = OFFLINE_LOCAL_USER_ID,
            displayName = "Siswa Fisika",
            adminGoogleEmail = currentUser?.email.orEmpty(),
            syncCoordinator = syncCoordinator,
            localSyncServer = localSyncServer,
            themePreference = themePreference,
            onToggleTheme = onToggleTheme,
            onSelectTheme = onSelectTheme
        )
    }
}

@Composable
private fun AuthenticatedLearningApp(
    currentUserId: String,
    displayName: String,
    adminGoogleEmail: String,
    syncCoordinator: SyncCoordinator,
    localSyncServer: LocalSyncServer,
    themePreference: AppThemePreference,
    onToggleTheme: () -> Unit,
    onSelectTheme: (AppThemePreference) -> Unit
) {
    val viewModel: LearningViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LearningViewModel(
                    repository = LearningRepository(db = db, auth = Firebase.auth, syncCoordinator = syncCoordinator),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminAuthState by viewModel.adminAuthState.collectAsStateWithLifecycle()
    val studentSession by viewModel.studentSession.collectAsStateWithLifecycle()
    val nisAuthState by viewModel.nisAuthState.collectAsStateWithLifecycle()
    val quizExamConfig by viewModel.quizExamConfig.collectAsStateWithLifecycle()
    val adminMaterials by viewModel.adminMaterials.collectAsStateWithLifecycle()
    val adminQuestions by viewModel.adminQuestions.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val studentPresencesState by viewModel.studentPresencesState.collectAsStateWithLifecycle()
    val studentActivityLogsState by viewModel.studentActivityLogsState.collectAsStateWithLifecycle()
    val examCheatLogsState by viewModel.examCheatLogsState.collectAsStateWithLifecycle()
    val clientReportsState by viewModel.clientReportsState.collectAsStateWithLifecycle()
    val progressState by viewModel.userProgressState.collectAsStateWithLifecycle()
    val assessmentsState by viewModel.assessmentsState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val nisUlanganAttempts by viewModel.nisUlanganAttempts.collectAsStateWithLifecycle()
    val activeSession by viewModel.session.collectAsStateWithLifecycle()
    val cardQuizState by viewModel.cardQuiz.collectAsStateWithLifecycle()
    val syncMetadata by viewModel.syncMetadata.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingUploadCount by viewModel.pendingAdminUploadCount.collectAsStateWithLifecycle()
    val pendingClientUploadCount by viewModel.pendingClientUploadCount.collectAsStateWithLifecycle()
    val pendingProfilePhotoCount by viewModel.pendingProfilePhotoCount.collectAsStateWithLifecycle()
    val syncActionState by viewModel.syncActionState.collectAsStateWithLifecycle()
    val localServerStatus by localSyncServer.status.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(isAdmin, isOnline, pendingProfilePhotoCount, adminGoogleEmail) {
        if (isAdmin && isOnline && pendingProfilePhotoCount > 0 && adminGoogleEmail.isNotBlank()) {
            val activity = GoogleDriveMediaManager.findActivity(context) ?: return@LaunchedEffect
            when (val auth = GoogleDriveMediaManager.requestDriveAuthorization(activity)) {
                is DriveAuthOutcome.Authorized -> {
                    viewModel.uploadPendingClientProfilePhotosToDrive(
                        accessToken = auth.accessToken,
                        silentIfEmpty = true
                    )
                }
                else -> Unit
            }
        }
    }

    var materiClassFilter by remember { mutableStateOf<ClassLevel?>(null) }
    var showAdminUnlockDialog by remember { mutableStateOf(false) }
    var showNisDialog by remember { mutableStateOf(false) }

    val session = activeSession
    if (session != null) {
        AssessmentSessionScreen(
            session = session,
            onSelectOption = { viewModel.selectOption(it) },
            onToggleHint = { viewModel.toggleHint() },
            onCheckLatihan = { viewModel.checkLatihanAnswer() },
            onToggleFlag = { viewModel.toggleFlagCurrent() },
            onJumpToQuestion = { viewModel.jumpToQuestion(it) },
            onNext = { viewModel.nextQuestion() },
            onPrevious = { viewModel.previousQuestion() },
            onSubmit = { viewModel.submitSession() },
            onExit = { viewModel.clearSession() },
            onOpenRecommendedSubChapter = { subChapterId ->
                viewModel.clearSession()
                navController.navigate("materi_detail/$subChapterId")
            },
            onRegisterForceExitViolation = { violationType -> viewModel.registerUlanganForceExitViolation(violationType) },
            onDismissViolationWarning = { viewModel.dismissViolationWarning() },
            onVerifyExitPassword = { password -> viewModel.finishUlanganWithPassword(password) },
            showUlanganReview = quizExamConfig.showUlanganReviewAfterSubmit()
        )
        return
    }

    val navTabs = remember(isAdmin) {
        buildList {
            add(NavTab(ROUTE_HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "tab_home"))
            add(NavTab(ROUTE_MATERI, R.string.nav_materi, Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "tab_materi"))
            add(NavTab(ROUTE_QUIZ, R.string.nav_quiz, Icons.Rounded.Style, Icons.Outlined.Style, "tab_quiz"))
            add(NavTab(ROUTE_EVALUASI, R.string.nav_ulangan, Icons.Rounded.Assignment, Icons.Outlined.Assignment, "tab_evaluasi"))
            add(NavTab(ROUTE_PROGRES, R.string.nav_progres, Icons.Rounded.Assessment, Icons.Outlined.Assessment, "tab_progres"))
            if (isAdmin) {
                add(NavTab(ROUTE_ADMIN, R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "tab_admin"))
            }
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevelRoute = navTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showAdminUnlockDialog) {
        AdminUnlockDialog(
            isLoading = adminAuthState.first,
            errorMessage = adminAuthState.second,
            onDismiss = {
                viewModel.clearAdminAuthError()
                showAdminUnlockDialog = false
            },
            onConfirm = { password ->
                viewModel.unlockAdminWithPassword(password) {
                    showAdminUnlockDialog = false
                    navigateTopTab(ROUTE_ADMIN)
                }
            }
        )
    }

    if (showNisDialog) {
        NisActivationDialog(
            isLoading = nisAuthState.first,
            errorMessage = nisAuthState.second,
            onDismiss = {
                viewModel.clearNisAuthError()
                showNisDialog = false
            },
            onConfirm = { nis ->
                viewModel.verifyStudentNis(nis) {
                    showNisDialog = false
                }
            }
        )
    }

    fun launchSubChapterLatihan(subChapterId: String) {
        val allSubs = CurriculumCatalog.mergeSubChapters(adminMaterials, quizExamConfig.chapterTitleOverrides)
        val sub = allSubs.firstOrNull { it.id == subChapterId }
        if (sub != null && !AccessPolicy.canAccessLatihan(sub, allSubs, isAdmin, studentSession)) {
            if (!studentSession.isActiveStudent) {
                viewModel.clearNisAuthError()
                showNisDialog = true
            } else {
                viewModel.showMessage(
                    AccessPolicy.lockReasonForSubChapter(sub, allSubs, isAdmin, studentSession)
                        ?: "Latihan tidak tersedia untuk kelas ini."
                )
            }
            return
        }
        val extraQuestions = adminQuestions.map { it.toPhysicsQuestion() }
        val hiddenSystemIds = quizExamConfig.hiddenSystemQuestionIds()
        val specific = QuestionBank.questionsForSubChapter(
            subChapterId = subChapterId,
            extra = extraQuestions,
            hiddenSystemIds = hiddenSystemIds
        )
        val latihanLimit = quizExamConfig.resolvedLatihanQuestionCount()
        val questions = if (specific.isNotEmpty()) {
            QuestionBank.prepareQuestions(
                questions = specific,
                shuffleQuestions = quizExamConfig.shuffleQuestions,
                shuffleOptions = quizExamConfig.shuffleOptions
            ).take(latihanLimit)
        } else {
            emptyList()
        }
        viewModel.startSession(
            mode = AssessmentMode.LATIHAN,
            moduleId = subChapterId,
            title = "Latihan: ${sub?.title ?: "Fisika"}",
            questions = questions,
            passingScore = quizExamConfig.passingScore.toInt(),
            allowEmpty = true
        )
    }

    fun launchUlangan(
        classLevel: ClassLevel?,
        packageKey: String,
        chapterPackage: UlanganChapterPackage?,
        title: String,
        limit: Int,
        timeLimitSeconds: Int,
        passingScore: Int
    ) {
        val policy = classLevel?.let { quizExamConfig.policyForClass(it) }
        val attemptsUsed = if (studentSession.isActiveStudent) {
            nisUlanganAttempts[AccessPolicy.nisAttemptMapKey(studentSession.nis, packageKey)] ?: 0
        } else 0
        val decision = AccessPolicy.evaluateUlanganAccess(
            targetClassLevel = classLevel,
            isAdmin = isAdmin,
            session = studentSession,
            policy = policy,
            attemptsUsed = attemptsUsed
        )
        if (!decision.isAllowed) {
            if (decision.requiresNisLogin) {
                viewModel.clearNisAuthError()
                showNisDialog = true
            } else {
                viewModel.showMessage(decision.reason ?: "Ulangan belum dapat diakses saat ini.")
            }
            return
        }
        val extraQuestions = adminQuestions.map { it.toPhysicsQuestion() }
        val hiddenSystemIds = quizExamConfig.hiddenSystemQuestionIds()
        val questions = if (chapterPackage != null) {
            QuestionBank.questionsForChapterUlangan(
                chapterPackage = chapterPackage,
                limit = limit,
                extra = extraQuestions,
                hiddenSystemIds = hiddenSystemIds,
                shuffleQuestions = quizExamConfig.shuffleQuestions,
                shuffleOptions = quizExamConfig.shuffleOptions
            )
        } else {
            QuestionBank.questionsForUlangan(
                classLevel = classLevel,
                limit = limit,
                extra = extraQuestions,
                hiddenSystemIds = hiddenSystemIds,
                shuffleQuestions = quizExamConfig.shuffleQuestions,
                shuffleOptions = quizExamConfig.shuffleOptions
            )
        }
        if (questions.isEmpty()) {
            viewModel.showMessage("Belum ada soal untuk paket '$title'.")
            return
        }
        val moduleKey = if (studentSession.isActiveStudent && !isAdmin) {
            AccessPolicy.ulanganAttemptModuleId(packageKey, studentSession.nis)
        } else {
            packageKey
        }
        viewModel.startSession(
            mode = AssessmentMode.ULANGAN,
            moduleId = moduleKey,
            title = title,
            questions = questions,
            timeLimitSeconds = timeLimitSeconds,
            passingScore = passingScore
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && isTopLevelRoute) {
                    NavigationBar {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == ROUTE_MATERI) materiClassFilter = null
                                    navigateTopTab(tab.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && isTopLevelRoute) {
                    NavigationRail {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab.route == ROUTE_MATERI) materiClassFilter = null
                                    navigateTopTab(tab.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            progressState = progressState,
                            assessmentsState = assessmentsState,
                            adminMaterials = adminMaterials,
                            quizExamConfig = quizExamConfig,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            syncMetadata = syncMetadata,
                            isSyncing = syncActionState.first,
                            themePreference = themePreference,
                            onToggleTheme = onToggleTheme,
                            onOpenSyncDialog = {
                                viewModel.syncClientAutomatically()
                            },
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onStudentLogout = {
                                viewModel.logoutStudent {
                                    viewModel.showMessage("Sesi NIS ditutup (kembali ke Mode Tamu di ROM HP).")
                                }
                            },
                            onOpenMateriTab = { classLevel ->
                                materiClassFilter = classLevel
                                navigateTopTab(ROUTE_MATERI)
                            },
                            onOpenQuizTab = { navigateTopTab(ROUTE_QUIZ) },
                            onOpenUlanganTab = { navigateTopTab(ROUTE_EVALUASI) },
                            onOpenAdminTab = { if (isAdmin) navigateTopTab(ROUTE_ADMIN) },
                            onRequestAdminUnlock = {
                                viewModel.clearAdminAuthError()
                                showAdminUnlockDialog = true
                            },
                            onOpenSubChapter = { subId -> navController.navigate("materi_detail/$subId") },
                            onQuickLatihan = { subId -> launchSubChapterLatihan(subId) }
                        )
                    }

                    composable(ROUTE_MATERI) {
                        MateriListScreen(
                            initialFilterClass = materiClassFilter,
                            progressState = progressState,
                            adminMaterials = adminMaterials,
                            chapterTitleOverrides = quizExamConfig.chapterTitleOverrides,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onNotify = { viewModel.showMessage(it) },
                            onOpenSubChapter = { subId -> navController.navigate("materi_detail/$subId") },
                            onStartLatihan = { subId -> launchSubChapterLatihan(subId) },
                            onToggleBookmark = { subId -> viewModel.toggleBookmark(subId) }
                        )
                    }

                    composable(
                        route = ROUTE_MATERI_DETAIL,
                        arguments = listOf(navArgument("subChapterId") { type = NavType.StringType })
                    ) { entry ->
                        val subChapterId = entry.arguments?.getString("subChapterId").orEmpty()
                        MateriDetailScreen(
                            subChapterId = subChapterId,
                            progressState = progressState,
                            notesState = notesState,
                            adminMaterials = adminMaterials,
                            adminQuestions = adminQuestions.map { it.toPhysicsQuestion() },
                            hiddenSystemQuestionIds = quizExamConfig.hiddenSystemQuestionIds(),
                            chapterTitleOverrides = quizExamConfig.chapterTitleOverrides,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onBack = { navController.popBackStack() },
                            onMarkCompleted = { viewModel.markModuleCompleted(it) },
                            onToggleBookmark = { viewModel.toggleBookmark(it) },
                            onSaveNote = { id, title, content -> viewModel.saveNote(id, title, content) },
                            onStartLatihan = { launchSubChapterLatihan(it) }
                        )
                    }

                    composable(ROUTE_QUIZ) {
                        QuizCardGameScreen(
                            state = cardQuizState,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            adminMaterials = adminMaterials,
                            adminQuestions = adminQuestions.map { it.toPhysicsQuestion() },
                            hiddenSystemQuestionIds = quizExamConfig.hiddenSystemQuestionIds(),
                            chapterTitleOverrides = quizExamConfig.chapterTitleOverrides,
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onOpenMateriTab = {
                                materiClassFilter = null
                                navigateTopTab(ROUTE_MATERI)
                            },
                            onEnsureInitialized = { viewModel.ensureCardQuizInitialized() },
                            onSelectClassFilter = { viewModel.setCardQuizFilter(it) },
                            onSelectChapterFilter = { viewModel.setCardQuizChapterFilter(it) },
                            onSelectSubChapterFilter = { viewModel.setCardQuizSubChapterFilter(it) },
                            onResetTopicFilters = { viewModel.resetCardQuizTopicFilters() },
                            onOpenCard = { viewModel.openQuizCard(it) },
                            onDismissCard = { viewModel.dismissQuizCard() },
                            onSelectOption = { viewModel.selectCardQuizOption(it) },
                            onToggleHint = { viewModel.toggleCardQuizHint() },
                            onSubmitCard = { viewModel.submitActiveCardAnswer() },
                            onReshuffle = { viewModel.reshuffleCardQuiz() },
                            onSaveScore = { viewModel.saveCardQuizResult() }
                        )
                    }

                    composable(ROUTE_EVALUASI) {
                        EvaluasiHubScreen(
                            quizExamConfig = quizExamConfig,
                            adminMaterials = adminMaterials,
                            adminQuestions = adminQuestions,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            nisUlanganAttempts = nisUlanganAttempts,
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onNotify = { viewModel.showMessage(it) },
                            onStartUlangan = { lvl, pkgKey, chPkg, title, limit, timeSec, passing ->
                                launchUlangan(lvl, pkgKey, chPkg, title, limit, timeSec, passing)
                            },
                            onStartLatihan = { launchSubChapterLatihan(it) }
                        )
                    }

                    composable(ROUTE_PROGRES) {
                        ProgresScreen(
                            progressState = progressState,
                            assessmentsState = assessmentsState,
                            notesState = notesState,
                            adminMaterials = adminMaterials,
                            chapterTitleOverrides = quizExamConfig.chapterTitleOverrides,
                            isAdmin = isAdmin,
                            studentSession = studentSession,
                            syncMetadata = syncMetadata,
                            isSyncing = syncActionState.first,
                            syncStatusMessage = syncActionState.second,
                            isOnline = isOnline,
                            pendingClientUploadCount = pendingClientUploadCount,
                            themePreference = themePreference,
                            onSelectTheme = onSelectTheme,
                            onOpenSyncDialog = {
                                viewModel.syncClientAutomatically()
                            },
                            onRequestNisLogin = {
                                viewModel.clearNisAuthError()
                                showNisDialog = true
                            },
                            onOpenAdminTab = { if (isAdmin) navigateTopTab(ROUTE_ADMIN) },
                            onRequestAdminUnlock = {
                                viewModel.clearAdminAuthError()
                                showAdminUnlockDialog = true
                            },
                            onLockAdmin = { viewModel.lockAdminMode() },
                            onSaveProfile = { email, photoUri -> viewModel.updateStudentProfile(email, photoUri) },
                            onNotify = { viewModel.showMessage(it) },
                            onDeleteNote = { viewModel.deleteNote(it) },
                            onSignOut = {
                                viewModel.logoutStudent {
                                    viewModel.showMessage("Sesi NIS ditutup (penyimpanan tetap di ROM HP).")
                                }
                            }
                        )
                    }

                    composable(ROUTE_ADMIN) {
                        if (isAdmin) {
                            AdminScreen(
                                config = quizExamConfig,
                                studentsState = studentsState,
                                studentPresencesState = studentPresencesState,
                                studentActivityLogsState = studentActivityLogsState,
                                examCheatLogsState = examCheatLogsState,
                                clientReportsState = clientReportsState,
                                adminMaterials = adminMaterials,
                                adminQuestions = adminQuestions,
                                localServerStatus = localServerStatus,
                                syncMetadata = syncMetadata,
                                pendingUploadCount = pendingUploadCount,
                                pendingProfilePhotoCount = pendingProfilePhotoCount,
                                isSyncing = syncActionState.first,
                                syncStatusMessage = syncActionState.second,
                                adminGoogleEmail = adminGoogleEmail,
                                onAdminGoogleSignIn = {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            val connected = Firebase.auth.currentUser?.email.orEmpty()
                                            viewModel.showMessage(
                                                if (connected.isNotBlank()) "Akun Google Admin terhubung: $connected"
                                                else "Akun Google Admin berhasil terhubung."
                                            )
                                        },
                                        onAuthError = { msg -> viewModel.showMessage(msg) },
                                        scope = scope
                                    )
                                },
                                onAdminGoogleSignOut = {
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    ) {
                                        viewModel.showMessage("Akun Google Admin diputus.")
                                    }
                                },
                                onPublishToAdminDrive = { token, email ->
                                    viewModel.publishBundleToAdminDrive(token, email)
                                },
                                onUploadPendingPhotosToDrive = { token ->
                                    viewModel.uploadPendingClientProfilePhotosToDrive(token, silentIfEmpty = false)
                                },
                                onSaveClientSyncSettings = { settings -> viewModel.saveClientSyncSettings(settings) },
                                onSyncCloud = { viewModel.syncOnlineWithCloud() },
                                onToggleLocalServer = { enable ->
                                    if (enable) {
                                        localSyncServer.start()
                                        viewModel.showMessage("Server Lokal diaktifkan pada port 8765.")
                                    } else {
                                        localSyncServer.stop()
                                        viewModel.showMessage("Server Lokal dihentikan.")
                                    }
                                },
                                onRefreshLanIps = { localSyncServer.refreshLanAddresses() },
                                onPushToLocalServer = { url -> viewModel.pushToLocalServer(url) },
                                onPullFromLocalServer = { url -> viewModel.syncFromLocalServer(url) },
                                onSaveConfig = { u, l, q, d, p, sq, so, rev ->
                                    viewModel.saveQuizExamConfig(u, l, q, d, p, sq, so, rev)
                                },
                                onSaveUlanganPolicies = { policies ->
                                    viewModel.saveUlanganPolicies(policies)
                                },
                                onAddStudent = { nis, name, gender, lvl, room, mail ->
                                    viewModel.addStudent(nis, name, gender, lvl, room, mail)
                                },
                                onUpdateStudent = { id, nis, name, gender, lvl, room, mail ->
                                    viewModel.updateStudent(id, nis, name, gender, lvl, room, mail)
                                },
                                onAddStudentsBatch = { viewModel.addStudentsBatch(it) },
                                onDeleteStudent = { viewModel.deleteStudent(it) },
                                onDeleteStudentsBatch = { viewModel.deleteStudentsBatch(it) },
                                onAddMaterial = { lvl, chap, sub, sum, body, form, img, vid, sim, mins ->
                                    viewModel.addMaterial(lvl, chap, sub, sum, body, form, img, vid, sim, mins)
                                },
                                onUpdateMaterial = { id, lvl, chap, sub, sum, body, form, img, vid, sim, mins ->
                                    viewModel.updateMaterial(id, lvl, chap, sub, sum, body, form, img, vid, sim, mins)
                                },
                                onAddMaterialsBatch = { viewModel.addMaterialsBatch(it) },
                                onDeleteMaterial = { viewModel.deleteMaterial(it) },
                                onUpdateBuiltInChapterTitle = { chapId, newTitle, lvl, oldTitle ->
                                    viewModel.updateBuiltInChapterTitle(chapId, newTitle, lvl, oldTitle)
                                },
                                onRenameCustomChapter = { lvl, oldTitle, newTitle ->
                                    viewModel.renameCustomChapter(lvl, oldTitle, newTitle)
                                },
                                onSaveSubChapterOrder = { lvl, chapterOrderKey, orderedIds ->
                                    viewModel.saveSubChapterOrder(lvl, chapterOrderKey, orderedIds)
                                },
                                onAddQuestion = { lvl, chapId, subId, type, diff, pts, prompt, opts, correct, img, hint, exp ->
                                    viewModel.addQuestion(lvl, chapId, subId, type, diff, pts, prompt, opts, correct, img, hint, exp)
                                },
                                onUpdateQuestion = { id, lvl, chapId, subId, type, diff, pts, prompt, opts, correct, img, hint, exp ->
                                    viewModel.updateQuestion(id, lvl, chapId, subId, type, diff, pts, prompt, opts, correct, img, hint, exp)
                                },
                                onAddQuestionsBatch = { viewModel.addQuestionsBatch(it) },
                                onDeleteQuestion = { viewModel.deleteQuestion(it) },
                                onDeleteActivityLog = { viewModel.deleteStudentActivityLog(it) },
                                onClearActivityLogs = { viewModel.clearAllStudentActivityLogs() },
                                onDeleteCheatLog = { viewModel.deleteExamCheatLog(it) },
                                onClearCheatLogs = { viewModel.clearAllExamCheatLogs() },
                                onDeleteClientReport = { viewModel.deleteClientReport(it) },
                                onUpdateAdminPassword = { viewModel.updateAdminPassword(it) },
                                onUpdateExamExitPassword = { viewModel.updateExamExitPassword(it) },
                                onLockAdmin = {
                                    localSyncServer.stop()
                                    viewModel.lockAdminMode()
                                    navigateTopTab(ROUTE_HOME)
                                },
                                onNotify = { viewModel.showMessage(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUnlockDialog(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
        title = { Text("Masuk Mode Admin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan password admin untuk membuka panel pengelolaan soal, materi, dan data murid dari akun ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password Admin") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Sembunyikan" else "Tampilkan"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_unlock_password_input")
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
                onClick = { onConfirm(password) },
                enabled = !isLoading && password.isNotBlank(),
                modifier = Modifier.testTag("admin_unlock_confirm_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Buka Admin")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Batal")
            }
        }
    )
}
