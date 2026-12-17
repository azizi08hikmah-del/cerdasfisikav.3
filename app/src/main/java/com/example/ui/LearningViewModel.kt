package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessPolicy
import com.example.data.AssessmentAttempt
import com.example.data.AssessmentMode
import com.example.data.ClassLevel
import com.example.data.ClassUlanganPolicy
import com.example.data.ClientReportCodec
import com.example.data.ClientStudentReportDoc
import com.example.data.ClientSyncSettings
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.ExamCheatLogDoc
import com.example.data.ExamSecurityPolicy
import com.example.data.LearningRepository
import com.example.data.ParsedMaterialInput
import com.example.data.ParsedQuestionInput
import com.example.data.ParsedStudentInput
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestion
import com.example.data.PhysicsQuestionDoc
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.QuizExamConfig
import com.example.data.StudentAccessMode
import com.example.data.StudentActivityLogDoc
import com.example.data.StudentPresenceDoc
import com.example.data.StudentRecord
import com.example.data.StudentSession
import com.example.data.StudyNote
import com.example.data.SyncMetadataState
import com.example.data.UlanganChapterPackage
import com.example.data.UserProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class QuizCardItem(
    val cardNumber: Int,
    val question: PhysicsQuestion,
    val selectedIndices: Set<Int> = emptySet(),
    val isAnswered: Boolean = false,
    val isCorrect: Boolean = false,
    val earnedPoints: Int = 0,
)

data class CardQuizState(
    val classFilter: ClassLevel? = null,
    val chapterFilterKey: String? = null,
    val subChapterFilterId: String? = null,
    val cards: List<QuizCardItem> = emptyList(),
    val activeCardIndex: Int? = null,
    val showHint: Boolean = false,
    val startTimeMs: Long = System.currentTimeMillis(),
    val isSaved: Boolean = false,
) {
    val answeredCount: Int get() = cards.count { it.isAnswered }
    val correctCount: Int get() = cards.count { it.isCorrect }
    val totalScore: Int get() = cards.sumOf { it.earnedPoints }
    val maxPossibleScore: Int get() = cards.sumOf { it.question.points }
}

data class AssessmentSessionState(
    val mode: AssessmentMode,
    val subjectId: String,
    val moduleId: String,
    val title: String,
    val questions: List<PhysicsQuestion>,
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Set<Int>> = emptyMap(),
    val checkedLatihanIndices: Set<Int> = emptySet(),
    val revealedHints: Set<Int> = emptySet(),
    val flaggedIndices: Set<Int> = emptySet(),
    val passingScore: Int = 75,
    val timeLimitSeconds: Int = 0,
    val elapsedSeconds: Int = 0,
    val isSubmitted: Boolean = false,
    val scorePercent: Int = 0,
    val correctCount: Int = 0,
    val passed: Boolean = false,
    val weakTopics: List<String> = emptyList(),
    val xpEarned: Long = 0L,
    val exitViolationCount: Int = 0,
    val maxExitViolations: Int = ExamSecurityPolicy.MAX_FORCE_EXIT_VIOLATIONS,
    val pendingViolationWarning: String? = null,
    val completionReason: String? = null,
) {
    val currentQuestion: PhysicsQuestion? get() = questions.getOrNull(currentIndex)
    val remainingSeconds: Int get() = (timeLimitSeconds - elapsedSeconds).coerceAtLeast(0)
    val isAntiCheatLocked: Boolean get() = mode == AssessmentMode.ULANGAN && !isSubmitted && questions.isNotEmpty()
}

@OptIn(ExperimentalCoroutinesApi::class)
class LearningViewModel(
    private val repository: LearningRepository,
    private val currentUserId: String,
    private val initialDisplayName: String,
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _adminSessionLocked = MutableStateFlow(false)
    private val _localAdminUnlocked = MutableStateFlow(false)

    val isAdmin: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(
        repository.observeIsAdmin(currentUserId).catch { emit(false) },
        _localAdminUnlocked,
        _adminSessionLocked
    ) { remoteAdmin, localAdmin, locked ->
        (remoteAdmin || localAdmin) && !locked
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.isBootstrapAdmin())

    private val _adminAuthState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    val adminAuthState: StateFlow<Pair<Boolean, String?>> = _adminAuthState.asStateFlow()

    val syncMetadata: StateFlow<SyncMetadataState> = (
        repository.syncCoordinator?.syncMetadata ?: flowOf(SyncMetadataState())
    ).catch { emit(SyncMetadataState()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncMetadataState())

    val isOnline: StateFlow<Boolean> = (
        repository.syncCoordinator?.isOnlineFlow ?: flowOf(false)
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.syncCoordinator?.isOnline() == true)

    val pendingAdminUploadCount: StateFlow<Int> = (
        repository.syncCoordinator?.pendingAdminUploadCount ?: flowOf(0)
    ).catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pendingClientUploadCount: StateFlow<Int> = (
        repository.syncCoordinator?.pendingClientUploadCount ?: flowOf(0)
    ).catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val pendingProfilePhotoCount: StateFlow<Int> = (
        repository.syncCoordinator?.pendingProfilePhotoUploadCount ?: flowOf(0)
    ).catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _syncActionState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    val syncActionState: StateFlow<Pair<Boolean, String?>> = _syncActionState.asStateFlow()

    val studentSession: StateFlow<StudentSession> = repository.observeStudentSession(currentUserId)
        .catch { emit(StudentSession()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StudentSession())

    private val _nisAuthState = MutableStateFlow<Pair<Boolean, String?>>(false to null)
    val nisAuthState: StateFlow<Pair<Boolean, String?>> = _nisAuthState.asStateFlow()

    val quizExamConfig: StateFlow<QuizExamConfig> = repository.observeQuizExamConfig()
        .catch { emit(QuizExamConfig()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), QuizExamConfig())

    val adminMaterials: StateFlow<List<PhysicsMaterialDoc>> = repository.observeAdminMaterials()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminQuestions: StateFlow<List<PhysicsQuestionDoc>> = repository.observeAdminQuestions()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studentsState: StateFlow<UiState<List<StudentRecord>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<StudentRecord>>>(UiState.Success(emptyList()))
            } else {
                repository.observeStudents()
                    .map<List<StudentRecord>, UiState<List<StudentRecord>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Gagal memuat data murid.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val studentPresencesState: StateFlow<UiState<List<StudentPresenceDoc>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<StudentPresenceDoc>>>(UiState.Success(emptyList()))
            } else {
                repository.observeStudentPresences()
                    .map<List<StudentPresenceDoc>, UiState<List<StudentPresenceDoc>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Gagal memuat status siswa.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val studentActivityLogsState: StateFlow<UiState<List<StudentActivityLogDoc>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<StudentActivityLogDoc>>>(UiState.Success(emptyList()))
            } else {
                repository.observeStudentActivityLogs()
                    .map<List<StudentActivityLogDoc>, UiState<List<StudentActivityLogDoc>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Gagal memuat log aktivitas siswa.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val examCheatLogsState: StateFlow<UiState<List<ExamCheatLogDoc>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<ExamCheatLogDoc>>>(UiState.Success(emptyList()))
            } else {
                repository.observeExamCheatLogs()
                    .map<List<ExamCheatLogDoc>, UiState<List<ExamCheatLogDoc>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Gagal memuat log kecurangan ulangan.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val clientReportsState: StateFlow<UiState<List<ClientStudentReportDoc>>> = isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<ClientStudentReportDoc>>>(UiState.Success(emptyList()))
            } else {
                repository.observeClientReports()
                    .map<List<ClientStudentReportDoc>, UiState<List<ClientStudentReportDoc>>> { UiState.Success(it) }
                    .catch { emit(UiState.Error(it.localizedMessage ?: "Gagal memuat data siswa tersinkron.")) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val userProgressState: StateFlow<UiState<UserProgress>> = repository.observeUserProgress(currentUserId)
        .map<UserProgress?, UiState<UserProgress>> { progress ->
            UiState.Success(progress ?: UserProgress(userId = currentUserId, displayName = initialDisplayName))
        }
        .catch { err ->
            emit(UiState.Error(err.localizedMessage ?: "Gagal memuat progres belajar."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val assessmentsState: StateFlow<UiState<List<AssessmentAttempt>>> = repository.observeAssessments(currentUserId)
        .map<List<AssessmentAttempt>, UiState<List<AssessmentAttempt>>> { UiState.Success(it) }
        .catch { err ->
            emit(UiState.Error(err.localizedMessage ?: "Gagal memuat riwayat evaluasi."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val notesState: StateFlow<UiState<List<StudyNote>>> = repository.observeNotes(currentUserId)
        .map<List<StudyNote>, UiState<List<StudyNote>>> { UiState.Success(it) }
        .catch { err ->
            emit(UiState.Error(err.localizedMessage ?: "Gagal memuat catatan belajar."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    val nisUlanganAttempts: StateFlow<Map<String, Int>> = kotlinx.coroutines.flow.combine(
        repository.syncCoordinator?.syncPrefs?.nisUlanganAttempts ?: flowOf(emptyMap()),
        assessmentsState
    ) { localCounts, assessState ->
        val merged = localCounts.toMutableMap()
        val list = (assessState as? UiState.Success)?.data.orEmpty()
        val remoteCounts = mutableMapOf<String, Int>()
        list.filter { it.mode == AssessmentMode.ULANGAN.firestoreValue }.forEach { attempt ->
            val rawId = attempt.moduleId
            val sep = rawId.indexOf("|nis:")
            if (sep > 0) {
                val pkgKey = rawId.substring(0, sep).trim()
                val nis = rawId.substring(sep + 5).trim()
                if (pkgKey.isNotEmpty() && nis.isNotEmpty()) {
                    val mapKey = AccessPolicy.nisAttemptMapKey(nis, pkgKey)
                    remoteCounts[mapKey] = (remoteCounts[mapKey] ?: 0) + 1
                }
            }
        }
        remoteCounts.forEach { (k, remoteVal) ->
            merged[k] = maxOf(merged[k] ?: 0, remoteVal)
        }
        merged.toMap()
    }.catch { emit(emptyMap()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _session = MutableStateFlow<AssessmentSessionState?>(null)
    val session: StateFlow<AssessmentSessionState?> = _session.asStateFlow()

    private val _cardQuiz = MutableStateFlow(CardQuizState())
    val cardQuiz: StateFlow<CardQuizState> = _cardQuiz.asStateFlow()

    private var timerJob: Job? = null

    private var directorySyncedOnce = false
    private var lastAutoOnlineSyncAtMillis = 0L

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
        val sync = repository.syncCoordinator
        if (sync != null && sync.hasFirebaseUser()) {
            viewModelScope.launch { sync.observeLiveCloudConfig().collect {} }
            viewModelScope.launch { sync.observeLiveCloudMaterials().collect {} }
            viewModelScope.launch { sync.observeLiveCloudQuestions().collect {} }
            viewModelScope.launch {
                isAdmin.flatMapLatest { admin ->
                    if (admin) sync.observeLiveCloudStudents() else flowOf(Unit)
                }.collect {}
            }
        }
        if (sync != null) {
            viewModelScope.launch {
                combine(sync.isOnlineFlow, isAdmin) { online, adminActive -> online to adminActive }
                    .collectLatest { (online, adminActive) ->
                        if (!online) return@collectLatest
                        delay(450L)
                        runCatching { sync.flushPendingClientUploads() }
                        if (adminActive) {
                            runCatching { sync.pushPendingAdminChangesIfSignedIn() }
                        } else {
                            val now = System.currentTimeMillis()
                            if (now - lastAutoOnlineSyncAtMillis >= 25_000L) {
                                lastAutoOnlineSyncAtMillis = now
                                val settings = quizExamConfig.value.clientSyncSettings()
                                if (settings.enableOnlineSync) {
                                    runCatching { sync.syncClientAutomatically(settings) }
                                } else {
                                    runCatching { sync.syncMediaForActiveSession() }
                                }
                                runCatching { sync.flushPendingClientUploads() }
                            }
                        }
                    }
            }
        }
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(isAdmin, studentsState) { admin, state -> admin to state }
                .collect { (admin, state) ->
                    if (admin && !directorySyncedOnce && state is UiState.Success && state.data.isNotEmpty()) {
                        directorySyncedOnce = true
                        repository.syncStudentDirectory(state.data)
                    }
                }
        }
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(isAdmin, studentSession) { admin, sess -> admin to sess }
                .collect { (admin, sess) ->
                    if (!admin && sess.isActiveStudent && _cardQuiz.value.classFilter != sess.classLevel) {
                        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
                        buildCardDeck(
                            filter = sess.classLevel,
                            chapterKey = null,
                            subChapterId = null,
                            cardCount = count,
                            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
                        )
                    }
                }
        }
        buildCardDeck(
            filter = null,
            chapterKey = null,
            subChapterId = null,
            cardCount = 30,
            extraQuestions = emptyList()
        )
        if (currentUserId != com.example.sync.OFFLINE_LOCAL_USER_ID && !repository.isBootstrapAdmin()) {
            viewModelScope.launch {
                delay(900L)
                if (!isAdmin.value) {
                    val id = currentLogIdentity()
                    val roleNote = if (id.nis.isNotBlank()) "Siswa Aktif (NIS ${id.nis})" else "Mode Tamu"
                    recordPresenceAndActivity(
                        status = "ONLINE",
                        activeActivityTitle = "",
                        cheatCount = 0,
                        eventType = "LOGIN_GOOGLE",
                        title = "Login Akun Google",
                        description = "Masuk aplikasi sebagai ${id.name} • $roleNote${if (id.email.isNotBlank()) " • ${id.email}" else ""}",
                        identity = id
                    )
                }
            }
        }
    }

    private data class StudentLogIdentity(
        val nis: String,
        val name: String,
        val classLevelCode: String,
        val classRoom: String,
        val email: String,
        val photoUri: String
    )

    private fun currentLogIdentity(
        overrideSession: StudentSession? = null,
        overrideEmail: String? = null,
        overridePhoto: String? = null
    ): StudentLogIdentity {
        val sess = overrideSession ?: studentSession.value
        val prog = (userProgressState.value as? UiState.Success)?.data
        val resolvedName = sess.fullName.ifBlank { prog?.displayName.orEmpty() }.ifBlank { initialDisplayName }.ifBlank { "Siswa Fisika" }
        val resolvedEmail = overrideEmail ?: sess.email.ifBlank { prog?.email.orEmpty() }
        val resolvedPhoto = overridePhoto ?: sess.photoUri.ifBlank { prog?.photoUri.orEmpty() }
        val resolvedClassLevel = if (sess.isActiveStudent) sess.classLevel.code else ""
        return StudentLogIdentity(
            nis = sess.nis,
            name = resolvedName,
            classLevelCode = resolvedClassLevel,
            classRoom = if (sess.isActiveStudent) sess.classRoom else "",
            email = resolvedEmail,
            photoUri = resolvedPhoto
        )
    }

    private suspend fun recordPresenceAndActivity(
        status: String,
        activeActivityTitle: String,
        cheatCount: Int,
        eventType: String,
        title: String,
        description: String,
        recordLog: Boolean = true,
        identity: StudentLogIdentity = currentLogIdentity()
    ) {
        repository.upsertStudentPresence(
            userId = currentUserId,
            displayName = identity.name,
            email = identity.email,
            nis = identity.nis,
            fullName = identity.name,
            classLevelCode = identity.classLevelCode,
            classRoom = identity.classRoom,
            photoUri = identity.photoUri,
            status = status,
            activeActivityTitle = activeActivityTitle,
            cheatCount = cheatCount,
            lastEventType = eventType,
            lastEventDetail = description
        )
        if (recordLog) {
            repository.recordStudentActivityLog(
                userId = currentUserId,
                nis = identity.nis,
                studentName = identity.name,
                classLevelCode = identity.classLevelCode,
                classRoom = identity.classRoom,
                email = identity.email,
                photoUri = identity.photoUri,
                eventType = eventType,
                title = title,
                description = description
            )
        }
    }

    private fun queueClientReportUpdate(lastActivityTitle: String) {
        val sync = repository.syncCoordinator ?: return
        if (isAdmin.value) return
        viewModelScope.launch {
            runCatching {
                sync.rebuildAndQueueClientReport(
                    userId = currentUserId,
                    lastActivityTitle = lastActivityTitle,
                    isAdminSession = false
                )
            }
        }
    }

    fun combinedPhysicsQuestions(): List<PhysicsQuestion> =
        QuestionBank.mergedQuestions(
            extra = adminQuestions.value.map { it.toPhysicsQuestion() },
            hiddenSystemIds = quizExamConfig.value.hiddenSystemQuestionIds()
        )

    // ======================== 30-CARD QUIZ GAME ========================

    fun ensureCardQuizInitialized() {
        val targetFilter = if (!isAdmin.value && studentSession.value.isActiveStudent) {
            studentSession.value.classLevel
        } else {
            _cardQuiz.value.classFilter
        }
        if (_cardQuiz.value.cards.isEmpty() || _cardQuiz.value.classFilter != targetFilter) {
            val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
            buildCardDeck(
                filter = targetFilter,
                chapterKey = if (_cardQuiz.value.classFilter == targetFilter) _cardQuiz.value.chapterFilterKey else null,
                subChapterId = if (_cardQuiz.value.classFilter == targetFilter) _cardQuiz.value.subChapterFilterId else null,
                cardCount = count,
                extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
            )
        }
    }

    fun setCardQuizFilter(filter: ClassLevel?) {
        if (!isAdmin.value && studentSession.value.isActiveStudent && filter != studentSession.value.classLevel) {
            _events.tryEmit("Siswa aktif ${studentSession.value.classLevel.label} hanya dapat mengakses kuis ${studentSession.value.classLevel.label}.")
            return
        }
        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
        buildCardDeck(
            filter = filter,
            chapterKey = null,
            subChapterId = null,
            cardCount = count,
            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
        )
    }

    fun setCardQuizChapterFilter(chapterPackageKey: String?) {
        val activeFilter = if (!isAdmin.value && studentSession.value.isActiveStudent) {
            studentSession.value.classLevel
        } else {
            _cardQuiz.value.classFilter
        }
        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
        buildCardDeck(
            filter = activeFilter,
            chapterKey = chapterPackageKey,
            subChapterId = null,
            cardCount = count,
            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
        )
    }

    fun setCardQuizSubChapterFilter(subChapterId: String?) {
        val activeFilter = if (!isAdmin.value && studentSession.value.isActiveStudent) {
            studentSession.value.classLevel
        } else {
            _cardQuiz.value.classFilter
        }
        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
        buildCardDeck(
            filter = activeFilter,
            chapterKey = _cardQuiz.value.chapterFilterKey,
            subChapterId = subChapterId,
            cardCount = count,
            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
        )
    }

    fun resetCardQuizTopicFilters() {
        val activeFilter = if (!isAdmin.value && studentSession.value.isActiveStudent) {
            studentSession.value.classLevel
        } else {
            _cardQuiz.value.classFilter
        }
        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
        buildCardDeck(
            filter = activeFilter,
            chapterKey = null,
            subChapterId = null,
            cardCount = count,
            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
        )
    }

    fun reshuffleCardQuiz() {
        val activeFilter = if (!isAdmin.value && studentSession.value.isActiveStudent) {
            studentSession.value.classLevel
        } else {
            _cardQuiz.value.classFilter
        }
        val count = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30)
        buildCardDeck(
            filter = activeFilter,
            chapterKey = _cardQuiz.value.chapterFilterKey,
            subChapterId = _cardQuiz.value.subChapterFilterId,
            cardCount = count,
            extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
        )
    }

    private fun resolveChapterPackage(
        classLevel: ClassLevel?,
        chapterKey: String?
    ): UlanganChapterPackage? {
        if (chapterKey.isNullOrBlank()) return null
        val overrides = quizExamConfig.value.chapterTitleOverrides
        val mats = adminMaterials.value
        val levels = classLevel?.let { listOf(it) } ?: ClassLevel.entries
        return levels.flatMap { lvl ->
            CurriculumCatalog.chapterPackagesForClass(lvl, mats, overrides)
        }.firstOrNull { it.packageKey == chapterKey }
    }

    private fun buildCardDeck(
        filter: ClassLevel?,
        chapterKey: String?,
        subChapterId: String?,
        cardCount: Int,
        extraQuestions: List<PhysicsQuestion>
    ) {
        val cfg = quizExamConfig.value
        val chapterPackage = resolveChapterPackage(filter, chapterKey)
        val mergedSubs = CurriculumCatalog.mergeSubChapters(adminMaterials.value, cfg.chapterTitleOverrides)
        val validSubChapterId = subChapterId?.takeIf { id ->
            mergedSubs.any { sub ->
                sub.id == id &&
                    (filter == null || sub.classLevel == filter) &&
                    (chapterPackage == null || sub.id in chapterPackage.subChapterIds)
            }
        }
        val deck = QuestionBank.quizDeck30(
            classLevel = filter,
            chapterPackage = chapterPackage,
            subChapterId = validSubChapterId,
            cardCount = cardCount,
            extra = extraQuestions,
            hiddenSystemIds = cfg.hiddenSystemQuestionIds(),
            shuffleQuestions = cfg.shuffleQuestions,
            shuffleOptions = cfg.shuffleOptions
        )
        _cardQuiz.value = CardQuizState(
            classFilter = filter,
            chapterFilterKey = chapterPackage?.packageKey,
            subChapterFilterId = validSubChapterId,
            cards = deck.mapIndexed { index, q ->
                QuizCardItem(cardNumber = index + 1, question = q)
            },
            activeCardIndex = null,
            showHint = false,
            startTimeMs = System.currentTimeMillis(),
            isSaved = false
        )
    }

    fun openQuizCard(index: Int) {
        if (!AccessPolicy.canAccessQuiz(isAdmin.value, studentSession.value)) {
            _events.tryEmit("Masuk sebagai Siswa Aktif (NIS) untuk memainkan Kuis 30 Kartu.")
            return
        }
        if (index in _cardQuiz.value.cards.indices) {
            _cardQuiz.update { it.copy(activeCardIndex = index, showHint = false) }
        }
    }

    fun dismissQuizCard() {
        _cardQuiz.update { it.copy(activeCardIndex = null, showHint = false) }
    }

    fun toggleCardQuizHint() {
        _cardQuiz.update { it.copy(showHint = !it.showHint) }
    }

    fun selectCardQuizOption(optionIndex: Int) {
        val state = _cardQuiz.value
        val idx = state.activeCardIndex ?: return
        val card = state.cards.getOrNull(idx) ?: return
        if (card.isAnswered) return

        val updatedSelection = when (card.question.questionType) {
            QuestionType.PILIHAN_GANDA, QuestionType.BENAR_SALAH -> setOf(optionIndex)
            QuestionType.KOMPLEKS -> {
                if (optionIndex in card.selectedIndices) {
                    card.selectedIndices - optionIndex
                } else if (card.selectedIndices.size < 3) {
                    card.selectedIndices + optionIndex
                } else {
                    card.selectedIndices
                }
            }
        }
        val updatedCards = state.cards.toMutableList()
        updatedCards[idx] = card.copy(selectedIndices = updatedSelection)
        _cardQuiz.value = state.copy(cards = updatedCards)
    }

    fun submitActiveCardAnswer() {
        val state = _cardQuiz.value
        val idx = state.activeCardIndex ?: return
        val card = state.cards.getOrNull(idx) ?: return
        if (card.isAnswered || card.selectedIndices.isEmpty()) return

        if (card.question.questionType == QuestionType.KOMPLEKS && card.selectedIndices.size < 2) {
            _events.tryEmit("Untuk PG Kompleks, pilih 2 atau 3 jawaban yang benar.")
            return
        }

        val isCorrect = card.question.isCorrectSelection(card.selectedIndices)
        val earned = if (isCorrect) card.question.points else 0
        val updatedCards = state.cards.toMutableList()
        updatedCards[idx] = card.copy(
            isAnswered = true,
            isCorrect = isCorrect,
            earnedPoints = earned
        )
        _cardQuiz.value = state.copy(cards = updatedCards, isSaved = false)
    }

    fun saveCardQuizResult() {
        val state = _cardQuiz.value
        if (state.answeredCount == 0) {
            _events.tryEmit("Buka dan jawab minimal 1 kartu terlebih dahulu.")
            return
        }
        if (state.isSaved) {
            _events.tryEmit("Skor kuis kartu sesi ini sudah tersimpan.")
            return
        }
        val durationSec = ((System.currentTimeMillis() - state.startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        val weakTopics = state.cards
            .filter { it.isAnswered && !it.isCorrect }
            .map { it.question.topicTag }
            .distinct()
        val passed = state.answeredCount > 0 && (state.correctCount * 100 / state.answeredCount) >= 60
        val xp = (state.totalScore / 4).coerceIn(15, 250).toLong()
        val labelParts = buildList {
            add(state.classFilter?.label ?: "Semua Kelas")
            resolveChapterPackage(state.classFilter, state.chapterFilterKey)?.let { add(it.chapterTitle) }
            val subTitle = CurriculumCatalog
                .mergeSubChapters(adminMaterials.value, quizExamConfig.value.chapterTitleOverrides)
                .firstOrNull { it.id == state.subChapterFilterId }
                ?.title
            if (!subTitle.isNullOrBlank()) add(subTitle)
        }
        val labelFilter = labelParts.joinToString(" • ")

        _cardQuiz.update { it.copy(isSaved = true) }
        viewModelScope.launch {
            val res = repository.saveAssessmentAttempt(
                userId = currentUserId,
                mode = AssessmentMode.QUIZ,
                subjectId = "fisika",
                moduleId = state.subChapterFilterId ?: state.chapterFilterKey ?: state.classFilter?.code ?: "all",
                title = "Kuis ${state.cards.size} Kartu ($labelFilter)",
                score = state.totalScore,
                correctCount = state.correctCount,
                totalQuestions = state.cards.size,
                durationSeconds = durationSec,
                passed = passed,
                weakTopics = weakTopics,
                xpEarned = xp
            )
            if (res.isSuccess) {
                _events.emit("Skor Kuis Kartu (${state.totalScore} poin) tersimpan! +$xp XP")
                queueClientReportUpdate("Selesai Kuis Kartu (${state.totalScore} poin)")
                viewModelScope.launch {
                    recordPresenceAndActivity(
                        status = "ONLINE",
                        activeActivityTitle = "",
                        cheatCount = 0,
                        eventType = "KUIS_KARTU",
                        title = "Selesai Kuis Kartu",
                        description = "Menyimpan skor Kuis ${state.cards.size} Kartu ($labelFilter): ${state.totalScore} poin (${state.correctCount}/${state.answeredCount} benar, +$xp XP)."
                    )
                }
            } else {
                _cardQuiz.update { it.copy(isSaved = false) }
                _events.emit("Gagal menyimpan skor: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    // ======================== LATIHAN & ULANGAN ========================

    fun startSession(
        mode: AssessmentMode,
        moduleId: String,
        title: String,
        questions: List<PhysicsQuestion>,
        timeLimitSeconds: Int = 0,
        passingScore: Int = quizExamConfig.value.passingScore.toInt(),
        allowEmpty: Boolean = false
    ) {
        if (questions.isEmpty() && !allowEmpty) {
            _events.tryEmit("Belum ada soal untuk paket ini.")
            return
        }
        timerJob?.cancel()
        _session.value = AssessmentSessionState(
            mode = mode,
            subjectId = "fisika",
            moduleId = moduleId,
            title = title,
            questions = questions,
            passingScore = passingScore,
            timeLimitSeconds = timeLimitSeconds
        )
        if (questions.isEmpty()) return
        viewModelScope.launch {
            if (mode == AssessmentMode.ULANGAN) {
                val mins = (timeLimitSeconds / 60).coerceAtLeast(1)
                recordPresenceAndActivity(
                    status = "ULANGAN_AKTIF",
                    activeActivityTitle = title,
                    cheatCount = 0,
                    eventType = "MULAI_ULANGAN",
                    title = "Mulai Mengerjakan Ulangan",
                    description = "Memulai $title (${questions.size} soal • durasi $mins menit)."
                )
            } else {
                recordPresenceAndActivity(
                    status = "LATIHAN",
                    activeActivityTitle = title,
                    cheatCount = 0,
                    eventType = "MULAI_LATIHAN",
                    title = "Mulai Latihan",
                    description = "Memulai $title (${questions.size} soal)."
                )
            }
        }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _session.value ?: break
                if (current.isSubmitted) break
                val nextElapsed = current.elapsedSeconds + 1
                _session.value = current.copy(elapsedSeconds = nextElapsed)
                if (current.mode == AssessmentMode.ULANGAN && current.timeLimitSeconds > 0 && nextElapsed >= current.timeLimitSeconds) {
                    submitSession(completionReason = "Waktu ulangan habis — jawaban dikumpulkan otomatis.")
                    break
                }
            }
        }
    }

    fun selectOption(optionIndex: Int) {
        val current = _session.value ?: return
        if (current.isSubmitted) return
        val qIdx = current.currentIndex
        val question = current.currentQuestion ?: return
        if (current.mode == AssessmentMode.LATIHAN && qIdx in current.checkedLatihanIndices) return

        val existing = current.selectedAnswers[qIdx].orEmpty()
        val updatedSet = when (question.questionType) {
            QuestionType.PILIHAN_GANDA, QuestionType.BENAR_SALAH -> setOf(optionIndex)
            QuestionType.KOMPLEKS -> {
                if (optionIndex in existing) {
                    existing - optionIndex
                } else if (existing.size < 3) {
                    existing + optionIndex
                } else {
                    existing
                }
            }
        }
        val updatedMap = current.selectedAnswers.toMutableMap().apply {
            this[qIdx] = updatedSet
        }
        _session.value = current.copy(selectedAnswers = updatedMap)
    }

    fun toggleHint() {
        val current = _session.value ?: return
        val qIdx = current.currentIndex
        val updatedHints = if (qIdx in current.revealedHints) {
            current.revealedHints - qIdx
        } else {
            current.revealedHints + qIdx
        }
        _session.value = current.copy(revealedHints = updatedHints)
    }

    fun checkLatihanAnswer() {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        val selected = current.selectedAnswers[current.currentIndex].orEmpty()
        if (selected.isEmpty()) {
            _events.tryEmit("Pilih jawaban terlebih dahulu.")
            return
        }
        if (q.questionType == QuestionType.KOMPLEKS && selected.size < 2) {
            _events.tryEmit("PG Kompleks membutuhkan 2 atau 3 pilihan jawaban.")
            return
        }
        _session.value = current.copy(
            checkedLatihanIndices = current.checkedLatihanIndices + current.currentIndex
        )
    }

    fun toggleFlagCurrent() {
        val current = _session.value ?: return
        val qIdx = current.currentIndex
        val updatedFlags = if (qIdx in current.flaggedIndices) {
            current.flaggedIndices - qIdx
        } else {
            current.flaggedIndices + qIdx
        }
        _session.value = current.copy(flaggedIndices = updatedFlags)
    }

    fun jumpToQuestion(index: Int) {
        val current = _session.value ?: return
        if (index in current.questions.indices) {
            _session.value = current.copy(currentIndex = index)
        }
    }

    fun nextQuestion() {
        val current = _session.value ?: return
        if (current.currentIndex < current.questions.lastIndex) {
            _session.value = current.copy(currentIndex = current.currentIndex + 1)
        }
    }

    fun previousQuestion() {
        val current = _session.value ?: return
        if (current.currentIndex > 0) {
            _session.value = current.copy(currentIndex = current.currentIndex - 1)
        }
    }

    fun registerUlanganForceExitViolation(violationType: String = "PINDAH_APP_TAB") {
        val current = _session.value ?: return
        if (!current.isAntiCheatLocked) return
        val nextCount = current.exitViolationCount + 1
        val isAutoFinished = nextCount >= current.maxExitViolations
        val violationLabel = when (violationType) {
            "SPLIT_SCREEN" -> "Membuka mode Layar Terbagi (Split-Screen)"
            "LEPAS_SEMATAN" -> "Melepas Sematan Layar (Unpin Screen)"
            else -> "Keluar aplikasi atau berpindah tab/aplikasi lain"
        }
        val cheatDescription = if (isAutoFinished) {
            "$violationLabel ($nextCount/${current.maxExitViolations}). Ulangan otomatis dihentikan dan dikumpulkan."
        } else {
            "$violationLabel saat mengerjakan ulangan (pelanggaran $nextCount/${current.maxExitViolations})."
        }
        viewModelScope.launch {
            val id = currentLogIdentity()
            repository.recordExamCheatLog(
                userId = currentUserId,
                nis = id.nis,
                studentName = id.name,
                classLevelCode = id.classLevelCode,
                classRoom = id.classRoom,
                email = id.email,
                examModuleId = current.moduleId,
                examTitle = current.title,
                violationType = violationType,
                violationCount = nextCount,
                maxViolations = current.maxExitViolations,
                autoSubmitted = isAutoFinished,
                description = cheatDescription
            )
            repository.upsertStudentPresence(
                userId = currentUserId,
                displayName = id.name,
                email = id.email,
                nis = id.nis,
                fullName = id.name,
                classLevelCode = id.classLevelCode,
                classRoom = id.classRoom,
                photoUri = id.photoUri,
                status = if (isAutoFinished) "ONLINE" else "ULANGAN_AKTIF",
                activeActivityTitle = if (isAutoFinished) "" else current.title,
                cheatCount = nextCount,
                lastEventType = "PELANGGARAN_ULANGAN",
                lastEventDetail = cheatDescription
            )
        }
        if (isAutoFinished) {
            _session.value = current.copy(
                exitViolationCount = nextCount,
                pendingViolationWarning = null
            )
            submitSession(
                completionReason = "Ulangan otomatis diselesaikan karena terdeteksi keluar atau berpindah aplikasi sebanyak $nextCount kali."
            )
        } else {
            val remainingChances = current.maxExitViolations - nextCount
            _session.value = current.copy(
                exitViolationCount = nextCount,
                pendingViolationWarning = "Pelanggaran keamanan terdeteksi ($nextCount/${current.maxExitViolations}): $violationLabel. Jangan berpindah aplikasi, membuka tab lain, atau menekan Home saat ulangan berlangsung. Sisa toleransi: $remainingChances kali lagi sebelum ulangan otomatis diselesaikan."
            )
        }
    }

    fun dismissViolationWarning() {
        val current = _session.value ?: return
        if (current.pendingViolationWarning != null) {
            _session.value = current.copy(pendingViolationWarning = null)
        }
    }

    fun finishUlanganWithPassword(rawPassword: String): Boolean {
        val current = _session.value ?: return false
        if (current.mode != AssessmentMode.ULANGAN || current.isSubmitted) return false
        if (!quizExamConfig.value.verifyExamExitPassword(rawPassword)) {
            viewModelScope.launch {
                val id = currentLogIdentity()
                repository.recordExamCheatLog(
                    userId = currentUserId,
                    nis = id.nis,
                    studentName = id.name,
                    classLevelCode = id.classLevelCode,
                    classRoom = id.classRoom,
                    email = id.email,
                    examModuleId = current.moduleId,
                    examTitle = current.title,
                    violationType = "PASSWORD_KELUAR_SALAH",
                    violationCount = current.exitViolationCount.coerceAtLeast(1),
                    maxViolations = current.maxExitViolations,
                    autoSubmitted = false,
                    description = "Percobaan memasukkan password keluar ulangan yang salah pada ${current.title}."
                )
            }
            return false
        }
        submitSession(completionReason = "Ulangan diselesaikan & keluar menggunakan password pengawas/admin.")
        return true
    }

    fun submitSession(completionReason: String? = null) {
        val current = _session.value ?: return
        if (current.isSubmitted) return
        timerJob?.cancel()

        val total = current.questions.size.coerceAtLeast(1)
        var correctCount = 0
        val weakTopics = mutableListOf<String>()
        current.questions.forEachIndexed { idx, q ->
            val picked = current.selectedAnswers[idx].orEmpty()
            if (q.isCorrectSelection(picked)) {
                correctCount++
            } else {
                weakTopics.add(q.topicTag)
            }
        }
        val scorePercent = ((correctCount * 100.0) / total).toInt().coerceIn(0, 100)
        val passed = scorePercent >= current.passingScore
        val xp = when (current.mode) {
            AssessmentMode.LATIHAN -> 20L + correctCount * 8L
            AssessmentMode.QUIZ -> 30L + correctCount * 10L
            AssessmentMode.ULANGAN -> 50L + (scorePercent / 2L)
        }

        _session.value = current.copy(
            isSubmitted = true,
            scorePercent = scorePercent,
            correctCount = correctCount,
            passed = passed,
            weakTopics = weakTopics.distinct(),
            xpEarned = xp,
            pendingViolationWarning = null,
            completionReason = completionReason ?: current.completionReason
        )

        viewModelScope.launch {
            if (current.mode == AssessmentMode.ULANGAN && studentSession.value.isActiveStudent) {
                val basePkgKey = current.moduleId.substringBefore("|nis:").trim()
                repository.syncCoordinator?.syncPrefs?.incrementUlanganAttempt(
                    nis = studentSession.value.nis,
                    packageKey = basePkgKey
                )
            }
            val res = repository.saveAssessmentAttempt(
                userId = currentUserId,
                mode = current.mode,
                subjectId = current.subjectId,
                moduleId = current.moduleId,
                title = current.title,
                score = scorePercent,
                correctCount = correctCount,
                totalQuestions = total,
                durationSeconds = current.elapsedSeconds,
                passed = passed,
                weakTopics = weakTopics.distinct(),
                xpEarned = xp
            )
            if (res.isFailure) {
                _events.emit("Gagal menyimpan hasil: ${res.exceptionOrNull()?.localizedMessage}")
            } else {
                val msg = if (!completionReason.isNullOrBlank()) {
                    completionReason
                } else {
                    "Hasil ${current.mode.label} tersimpan (+$xp XP)!"
                }
                _events.emit(msg)
                queueClientReportUpdate("Selesai ${current.mode.label}: ${current.title} (${scorePercent}%)")
            }
            if (current.mode == AssessmentMode.ULANGAN) {
                val isPwdExit = completionReason?.contains("password", ignoreCase = true) == true
                val passLabel = if (passed) "Lulus" else "Belum Lulus"
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = current.exitViolationCount,
                    eventType = if (isPwdExit) "KELUAR_ULANGAN_PASSWORD" else "SELESAI_ULANGAN",
                    title = if (isPwdExit) "Keluar Ulangan dgn Password" else "Selesai Mengerjakan Ulangan",
                    description = "${current.title} • Nilai: $scorePercent ($correctCount/$total benar, $passLabel)${completionReason?.let { " • $it" } ?: ""}"
                )
            } else {
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = "SELESAI_LATIHAN",
                    title = "Selesai Latihan",
                    description = "${current.title} • Nilai: $scorePercent ($correctCount/$total benar, +$xp XP)."
                )
            }
        }
    }

    fun clearSession() {
        val prev = _session.value
        timerJob?.cancel()
        _session.value = null
        if (prev != null && !prev.isSubmitted) {
            viewModelScope.launch {
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = "ONLINE",
                    title = "Kembali ke Beranda",
                    description = "Mengakhiri sesi ${prev.title}.",
                    recordLog = false
                )
            }
        }
    }

    // ======================== MODULE & NOTES ACTIONS ========================

    fun markModuleCompleted(moduleId: String) {
        viewModelScope.launch {
            val res = repository.markModuleCompleted(currentUserId, moduleId)
            if (res.isSuccess) {
                _events.emit("Sub bab selesai dipelajari (+30 XP)!")
                val subTitle = CurriculumCatalog
                    .mergeSubChapters(adminMaterials.value, quizExamConfig.value.chapterTitleOverrides)
                    .firstOrNull { it.id == moduleId }
                    ?.title ?: moduleId
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = "SELESAI_MATERI",
                    title = "Selesai Belajar Materi",
                    description = "Menyelesaikan sub bab \"$subTitle\" (+30 XP)."
                )
                queueClientReportUpdate("Selesai Materi: $subTitle")
            } else {
                _events.emit("Gagal memperbarui progres: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun toggleBookmark(moduleId: String) {
        viewModelScope.launch {
            val res = repository.toggleBookmark(currentUserId, moduleId)
            if (res.isSuccess) {
                queueClientReportUpdate("Memperbarui favorit materi")
            } else {
                _events.emit("Gagal memperbarui favorit: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun saveNote(moduleId: String, moduleTitle: String, content: String) {
        viewModelScope.launch {
            val res = repository.saveStudyNote(currentUserId, moduleId, moduleTitle, content)
            if (res.isSuccess) {
                _events.emit("Catatan belajar tersimpan.")
                queueClientReportUpdate("Menyimpan catatan: $moduleTitle")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan catatan.")
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteStudyNote(currentUserId, noteId)
            if (res.isSuccess) {
                _events.emit("Catatan dihapus.")
                queueClientReportUpdate("Menghapus catatan belajar")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus catatan.")
            }
        }
    }

    // ======================== STUDENT NIS & GUEST ROLE ACTIONS ========================

    fun clearNisAuthError() {
        _nisAuthState.value = false to null
    }

    fun verifyStudentNis(rawNis: String, onSuccess: (StudentSession) -> Unit = {}) {
        viewModelScope.launch {
            _nisAuthState.value = true to null
            val res = repository.verifyAndActivateStudent(currentUserId, rawNis)
            if (res.isSuccess) {
                val sess = res.getOrThrow()
                _nisAuthState.value = false to null
                _events.emit("Berhasil masuk sebagai Siswa Aktif: ${sess.fullName} (${sess.classLevel.label}).")
                viewModelScope.launch {
                    val sync = repository.syncCoordinator
                    if (sync != null && sync.isOnline()) {
                        val settings = quizExamConfig.value.clientSyncSettings()
                        if (settings.enableOnlineSync) {
                            runCatching { sync.syncClientAutomatically(settings) }
                        }
                    }
                    val stats = runCatching {
                        repository.syncCoordinator?.syncMediaForClassLevel(sess.classLevel)
                    }.getOrNull()
                    if (stats != null && stats.downloadedCount > 0) {
                        _events.emit("Unduh media kelas ${sess.classLevel.code}: ${stats.downloadedCount} gambar tersimpan di ROM.")
                    }
                }
                val id = currentLogIdentity(overrideSession = sess)
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = "AKTIVASI_NIS",
                    title = "Aktivasi NIS Siswa",
                    description = "Siswa Aktif terverifikasi: ${sess.fullName} (NIS ${sess.nis}, ${sess.classLevel.label} ${sess.classRoom}).",
                    identity = id
                )
                queueClientReportUpdate("Aktivasi NIS ${sess.nis} (${sess.classLevel.label})")
                onSuccess(sess)
            } else {
                _nisAuthState.value = false to (res.exceptionOrNull()?.localizedMessage ?: "NIS tidak ditemukan di database.")
            }
        }
    }

    fun switchToGuestMode() {
        viewModelScope.launch {
            val prevId = currentLogIdentity()
            val res = repository.switchToGuestMode(currentUserId)
            if (res.isSuccess) {
                buildCardDeck(
                    filter = null,
                    chapterKey = null,
                    subChapterId = null,
                    cardCount = quizExamConfig.value.quizCardCount.toInt().coerceIn(10, 30),
                    extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
                )
                _events.emit("Beralih ke Mode Tamu (akses Bab 1 tiap kelas & latihan).")
                viewModelScope.launch {
                    runCatching { repository.syncCoordinator?.syncMediaForActiveSession() }
                }
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = "MODE_TAMU",
                    title = "Beralih ke Mode Tamu",
                    description = "${prevId.name} beralih dari akun NIS ke Mode Tamu.",
                    identity = prevId.copy(nis = "", classLevelCode = "", classRoom = "")
                )
                queueClientReportUpdate("Beralih ke Mode Tamu")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal beralih ke Mode Tamu.")
            }
        }
    }

    fun updateStudentProfile(email: String, photoUri: String) {
        viewModelScope.launch {
            val prevIdentity = currentLogIdentity()
            val cleanEmail = email.trim().take(120)
            val cleanPhoto = photoUri.trim().take(500)
            val displayName = studentSession.value.fullName.ifBlank {
                (userProgressState.value as? UiState.Success)?.data?.displayName ?: initialDisplayName
            }
            val res = repository.updateStudentProfile(
                userId = currentUserId,
                displayName = displayName,
                nisHash = studentSession.value.nisHash,
                rawEmail = cleanEmail,
                rawPhotoUri = cleanPhoto
            )
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Profil siswa diperbarui & tersinkron Cloud."
                    else "Profil siswa tersimpan di perangkat."
                )
                val photoChanged = cleanPhoto != prevIdentity.photoUri.trim()
                val emailChanged = cleanEmail != prevIdentity.email.trim()
                val (evType, evTitle, evDesc) = when {
                    photoChanged && emailChanged -> Triple(
                        "GANTI_PROFIL",
                        "Ganti Foto Profil & Email",
                        "${prevIdentity.name} memperbarui foto profil dan mengubah email menjadi $cleanEmail."
                    )
                    photoChanged -> Triple(
                        "GANTI_FOTO",
                        "Ganti Foto Profil",
                        if (cleanPhoto.isBlank()) "${prevIdentity.name} menghapus foto profil."
                        else "${prevIdentity.name} memperbarui foto profil."
                    )
                    emailChanged -> Triple(
                        "GANTI_EMAIL",
                        "Ubah Alamat Email",
                        "${prevIdentity.name} mengubah email menjadi ${cleanEmail.ifBlank { "-" }}."
                    )
                    else -> Triple(
                        "GANTI_PROFIL",
                        "Perbarui Profil Siswa",
                        "${prevIdentity.name} menyimpan pembaruan profil."
                    )
                }
                val newId = currentLogIdentity(overrideEmail = cleanEmail, overridePhoto = cleanPhoto)
                recordPresenceAndActivity(
                    status = "ONLINE",
                    activeActivityTitle = "",
                    cheatCount = 0,
                    eventType = evType,
                    title = evTitle,
                    description = evDesc,
                    identity = newId
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui profil siswa.")
            }
        }
    }

    fun logoutStudent(onComplete: () -> Unit) {
        viewModelScope.launch {
            if (!isAdmin.value) {
                val id = currentLogIdentity()
                runCatching {
                    recordPresenceAndActivity(
                        status = "OFFLINE",
                        activeActivityTitle = "",
                        cheatCount = 0,
                        eventType = "LOGOUT",
                        title = "Keluar Akun",
                        description = "${id.name}${if (id.nis.isNotBlank()) " (NIS ${id.nis})" else ""} keluar dari akun.",
                        identity = id
                    )
                }
            }
            runCatching { repository.switchToGuestMode(currentUserId) }
            onComplete()
        }
    }

    // ======================== ADMIN ACTIONS ========================

    fun clearAdminAuthError() {
        _adminAuthState.value = false to null
    }

    fun unlockAdminWithPassword(password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _adminAuthState.value = true to null
            val res = repository.unlockAdminWithPassword(password)
            if (res.isSuccess) {
                _localAdminUnlocked.value = true
                _adminSessionLocked.value = false
                _adminAuthState.value = false to null
                _events.emit("Mode Admin berhasil dibuka.")
                onSuccess()
            } else {
                _adminAuthState.value = false to (res.exceptionOrNull()?.localizedMessage ?: "Password admin salah.")
            }
        }
    }

    fun lockAdminMode() {
        viewModelScope.launch {
            _localAdminUnlocked.value = false
            _adminSessionLocked.value = true
            repository.lockAdminMode()
            _events.emit("Mode Admin dikunci.")
        }
    }

    fun updateAdminPassword(newPassword: String) {
        viewModelScope.launch {
            val res = repository.updateAdminPassword(newPassword)
            if (res.isSuccess) {
                _events.emit("Password admin berhasil diperbarui.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah password admin.")
            }
        }
    }

    fun updateExamExitPassword(newPassword: String?) {
        viewModelScope.launch {
            val isReset = newPassword.isNullOrBlank() || newPassword.trim() == ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD
            val res = repository.saveExamExitPassword(newPassword)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                val base = if (isReset) {
                    "Password keluar ulangan direset ke default (${ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD})"
                } else {
                    "Password keluar ulangan berhasil diperbarui"
                }
                _events.emit(
                    if (syncedOnline) "$base & tersinkron ke Cloud."
                    else "$base & tersimpan lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan password keluar ulangan.")
            }
        }
    }

    // ======================== ONLINE & LOCAL SERVER SYNC ========================

    fun clearSyncActionStatus() {
        _syncActionState.value = false to null
    }

    fun saveLocalServerUrl(url: String) {
        viewModelScope.launch {
            repository.syncCoordinator?.syncPrefs?.saveLocalServerUrl(url)
        }
    }

    fun syncOnlineWithCloud() {
        val sync = repository.syncCoordinator ?: return
        viewModelScope.launch {
            _syncActionState.value = true to "Menyinkronkan ke Cloud Online..."
            val res = sync.syncWithOnlineCloud(isAdmin = isAdmin.value)
            if (res.isSuccess) {
                val summary = res.getOrThrow()
                val msg = buildString {
                    append("Sinkronisasi Cloud berhasil (Revisi ${summary.revision}): ")
                    append("${summary.materialCount} materi, ${summary.questionCount} soal")
                    if (summary.pushedCount > 0) append(", ${summary.pushedCount} perubahan diunggah")
                    append(".")
                }
                _syncActionState.value = false to msg
                _events.emit(msg)
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Gagal sinkronisasi Cloud Online."
                _syncActionState.value = false to err
                _events.emit(err)
            }
        }
    }

    fun publishBundleToAdminDrive(accessToken: String, accountEmail: String) {
        val sync = repository.syncCoordinator ?: return
        viewModelScope.launch {
            _syncActionState.value = true to "Mempublikasikan paket & foto profil ke Google Drive Admin..."
            val res = sync.publishBundleToAdminDrive(accessToken, accountEmail)
            if (res.isSuccess) {
                val pub = res.getOrThrow()
                val photoRes = runCatching { sync.uploadPendingClientPhotosToDrive(accessToken) }.getOrNull()
                val uploadedPhotos = photoRes?.getOrNull() ?: 0
                val photoSuffix = if (uploadedPhotos > 0) {
                    " & $uploadedPhotos foto profil ke folder 'foto profil'."
                } else {
                    "."
                }
                val msg = "Paket sinkron dipublikasikan ke ${com.example.sync.GoogleDriveMediaManager.ROOT_FOLDER_NAME} (${pub.accountEmail})$photoSuffix"
                _syncActionState.value = false to msg
                _events.emit(msg)
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Gagal mempublikasikan paket ke Google Drive Admin."
                _syncActionState.value = false to err
                _events.emit(err)
            }
        }
    }

    fun uploadPendingClientProfilePhotosToDrive(
        accessToken: String,
        silentIfEmpty: Boolean = false
    ) {
        val sync = repository.syncCoordinator ?: return
        viewModelScope.launch {
            if (!silentIfEmpty) {
                _syncActionState.value = true to "Mengunggah foto profil siswa ke Drive Admin (foto profil)..."
            }
            val res = sync.uploadPendingClientPhotosToDrive(accessToken)
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                if (count > 0) {
                    val msg = "$count foto profil siswa berhasil diunggah ke folder '${com.example.sync.GoogleDriveMediaManager.ROOT_FOLDER_NAME}/foto profil'."
                    _syncActionState.value = false to msg
                    _events.emit(msg)
                } else if (!silentIfEmpty) {
                    val msg = "Tidak ada foto profil siswa yang menunggu unggah ke Drive."
                    _syncActionState.value = false to msg
                    _events.emit(msg)
                }
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Gagal mengunggah foto profil siswa ke Drive Admin."
                if (!silentIfEmpty || err.contains("penuh", ignoreCase = true)) {
                    _syncActionState.value = false to err
                    _events.emit(err)
                }
            }
        }
    }

    fun syncFromLocalServer(rawUrl: String) {
        val sync = repository.syncCoordinator ?: return
        viewModelScope.launch {
            _syncActionState.value = true to "Mengambil pembaruan dari Server Lokal..."
            val res = sync.syncFromLocalServer(rawUrl)
            if (res.isSuccess) {
                val bundle = res.getOrThrow()
                val msg = "Sinkron Server Lokal berhasil (Revisi ${bundle.revision}): ${bundle.materials.size} materi, ${bundle.questions.size} soal, ${bundle.students.size} data murid."
                _syncActionState.value = false to msg
                _events.emit(msg)
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Gagal terhubung ke Server Lokal."
                _syncActionState.value = false to err
                _events.emit(err)
            }
        }
    }

    fun pushToLocalServer(rawUrl: String) {
        val sync = repository.syncCoordinator ?: return
        viewModelScope.launch {
            _syncActionState.value = true to "Mengirim pembaruan Admin ke Server Lokal..."
            val res = sync.pushToLocalServer(rawUrl)
            if (res.isSuccess) {
                val bundle = res.getOrThrow()
                val msg = "Perubahan Admin berhasil dikirim ke Server Lokal (Revisi ${bundle.revision})."
                _syncActionState.value = false to msg
                _events.emit(msg)
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Gagal mengirim ke Server Lokal."
                _syncActionState.value = false to err
                _events.emit(err)
            }
        }
    }

    fun syncClientAutomatically() {
        val sync = repository.syncCoordinator ?: return
        if (_syncActionState.value.first) return
        viewModelScope.launch {
            val settings = quizExamConfig.value.clientSyncSettings()
            _syncActionState.value = true to "Menyinkronkan data & mengunduh gambar kelas..."
            runCatching { sync.flushPendingClientUploads() }
            val res = sync.syncClientAutomatically(settings)
            if (res.isSuccess) {
                val outcome = res.getOrThrow()
                _syncActionState.value = false to outcome.message
                _events.emit(outcome.message)
            } else {
                val err = res.exceptionOrNull()?.localizedMessage ?: "Sinkronisasi otomatis gagal."
                _syncActionState.value = false to err
                _events.emit(err)
            }
        }
    }

    fun saveClientSyncSettings(settings: ClientSyncSettings) {
        viewModelScope.launch {
            val res = repository.saveClientSyncSettings(settings)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Pengaturan sinkron client diperbarui & tersinkron ke Cloud."
                    else "Pengaturan sinkron client tersimpan lokal."
                )
            } else {
                _events.emit("Gagal menyimpan pengaturan sinkron: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun saveQuizExamConfig(
        ulanganCount: Int,
        latihanCount: Int = 10,
        quizCardCount: Int,
        durationMinutes: Int,
        passingScore: Int,
        shuffleQuestions: Boolean,
        shuffleOptions: Boolean,
        showUlanganReview: Boolean = false
    ) {
        viewModelScope.launch {
            val res = repository.saveQuizExamConfig(
                ulanganQuestionCount = ulanganCount,
                latihanQuestionCount = latihanCount,
                quizCardCount = quizCardCount,
                examDurationMinutes = durationMinutes,
                passingScore = passingScore,
                shuffleQuestions = shuffleQuestions,
                shuffleOptions = shuffleOptions,
                showUlanganReview = showUlanganReview
            )
            if (res.isSuccess) {
                buildCardDeck(
                    filter = _cardQuiz.value.classFilter,
                    chapterKey = _cardQuiz.value.chapterFilterKey,
                    subChapterId = _cardQuiz.value.subChapterFilterId,
                    cardCount = quizCardCount.coerceIn(10, 30),
                    extraQuestions = adminQuestions.value.map { it.toPhysicsQuestion() }
                )
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Pengaturan soal diperbarui & tersinkron ke Cloud."
                    else "Pengaturan tersimpan lokal (siap disinkronkan via Server Lokal atau Cloud)."
                )
            } else {
                _events.emit("Gagal menyimpan pengaturan: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun saveUlanganPolicies(policies: Map<ClassLevel, ClassUlanganPolicy>) {
        viewModelScope.launch {
            val res = repository.saveUlanganPolicies(policies)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Pengaturan akses Ulangan diperbarui & tersinkron ke Cloud."
                    else "Pengaturan akses Ulangan tersimpan lokal (siap disinkronkan via Server Lokal atau Cloud)."
                )
            } else {
                _events.emit("Gagal menyimpan pengaturan ulangan: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun addStudent(
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ) {
        viewModelScope.launch {
            val res = repository.addStudent(nis, fullName, gender, classLevel, classRoom, email)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Data murid ditambahkan & tersinkron Cloud."
                    else "Data murid disimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menambah murid.")
            }
        }
    }

    fun addStudentsBatch(items: List<ParsedStudentInput>) {
        viewModelScope.launch {
            val res = repository.addStudentsBatch(items)
            if (res.isSuccess) {
                val (count, syncedOnline) = res.getOrNull() ?: (0 to false)
                _events.emit(
                    if (syncedOnline) "$count data murid diimpor & tersinkron Cloud."
                    else "$count data murid disimpan lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengimpor data murid.")
            }
        }
    }

    fun updateStudent(
        studentId: String,
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ) {
        viewModelScope.launch {
            val res = repository.updateStudent(studentId, nis, fullName, gender, classLevel, classRoom, email)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Data murid diperbarui & tersinkron Cloud."
                    else "Data murid diperbarui lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui data murid.")
            }
        }
    }

    fun deleteStudent(studentId: String) {
        viewModelScope.launch {
            val res = repository.deleteStudent(studentId)
            if (res.isSuccess) {
                _events.emit("Data murid dihapus.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus murid.")
            }
        }
    }

    fun deleteStudentsBatch(studentIds: List<String>) {
        viewModelScope.launch {
            val res = repository.deleteStudentsBatch(studentIds)
            if (res.isSuccess) {
                val (count, syncedOnline) = res.getOrNull() ?: (0 to false)
                _events.emit(
                    if (syncedOnline) "$count data murid dihapus massal & tersinkron Cloud."
                    else "$count data murid dihapus massal secara lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus massal data murid.")
            }
        }
    }

    fun addMaterial(
        classLevel: ClassLevel,
        chapterTitle: String,
        subChapterTitle: String,
        summary: String,
        contentBody: String,
        formula: String,
        imageUri: String,
        videoUri: String,
        simulationUrl: String,
        estimatedMinutes: Int
    ) {
        viewModelScope.launch {
            val res = repository.addMaterial(
                classLevel = classLevel,
                chapterTitle = chapterTitle,
                subChapterTitle = subChapterTitle,
                summary = summary,
                contentBody = contentBody,
                formula = formula,
                imageUri = imageUri,
                videoUri = videoUri,
                simulationUrl = simulationUrl,
                estimatedMinutes = estimatedMinutes
            )
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Materi Fisika ditambahkan & tersinkron Cloud."
                    else "Materi tersimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menambah materi.")
            }
        }
    }

    fun addMaterialsBatch(items: List<ParsedMaterialInput>) {
        viewModelScope.launch {
            val res = repository.addMaterialsBatch(items)
            if (res.isSuccess) {
                val (count, syncedOnline) = res.getOrNull() ?: (0 to false)
                _events.emit(
                    if (syncedOnline) "$count materi Fisika diimpor & tersinkron Cloud."
                    else "$count materi Fisika disimpan lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengimpor materi.")
            }
        }
    }

    fun showMessage(message: String) {
        _events.tryEmit(message)
    }

    fun updateBuiltInChapterTitle(
        chapterId: String,
        newTitle: String,
        classLevel: ClassLevel? = null,
        oldChapterTitle: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateBuiltInChapterTitle(chapterId, newTitle)
            if (classLevel != null && !oldChapterTitle.isNullOrBlank()) {
                repository.renameCustomChapter(classLevel, oldChapterTitle, newTitle)
            }
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Judul Bab diperbarui & tersinkron Cloud."
                    else "Judul Bab diperbarui lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah judul Bab.")
            }
        }
    }

    fun renameCustomChapter(
        classLevel: ClassLevel,
        oldChapterTitle: String,
        newChapterTitle: String
    ) {
        viewModelScope.launch {
            val res = repository.renameCustomChapter(classLevel, oldChapterTitle, newChapterTitle)
            if (res.isSuccess) {
                repository.migrateCustomChapterOrderKey(classLevel, oldChapterTitle, newChapterTitle)
                val (count, syncedOnline) = res.getOrNull() ?: (0 to false)
                _events.emit(
                    if (syncedOnline) "Judul Bab pada $count materi diperbarui & tersinkron Cloud."
                    else "Judul Bab pada $count materi diperbarui lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengubah judul Bab.")
            }
        }
    }

    fun saveSubChapterOrder(
        classLevel: ClassLevel,
        chapterOrderKey: String,
        orderedSubChapterIds: List<String>
    ) {
        viewModelScope.launch {
            val res = repository.updateSubChapterOrder(classLevel, chapterOrderKey, orderedSubChapterIds)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Urutan sub bab disimpan & tersinkron ke tampilan siswa."
                    else "Urutan sub bab disimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menyimpan urutan sub bab.")
            }
        }
    }

    fun updateMaterial(
        materialId: String,
        classLevel: ClassLevel,
        chapterTitle: String,
        subChapterTitle: String,
        summary: String,
        contentBody: String,
        formula: String,
        imageUri: String,
        videoUri: String,
        simulationUrl: String,
        estimatedMinutes: Int
    ) {
        viewModelScope.launch {
            val res = repository.updateMaterial(
                materialId = materialId,
                classLevel = classLevel,
                chapterTitle = chapterTitle,
                subChapterTitle = subChapterTitle,
                summary = summary,
                contentBody = contentBody,
                formula = formula,
                imageUri = imageUri,
                videoUri = videoUri,
                simulationUrl = simulationUrl,
                estimatedMinutes = estimatedMinutes
            )
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Materi Fisika diperbarui & tersinkron Cloud."
                    else "Perubahan materi tersimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui materi.")
            }
        }
    }

    fun deleteMaterial(materialId: String) {
        viewModelScope.launch {
            val res = repository.deleteMaterial(materialId)
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Materi dihapus & tersinkron Cloud."
                    else "Materi dihapus lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus materi.")
            }
        }
    }

    fun addQuestion(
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
    ) {
        viewModelScope.launch {
            val res = repository.addQuestion(
                classLevel = classLevel,
                chapterId = chapterId,
                subChapterId = subChapterId,
                questionType = questionType,
                difficultyLevel = difficultyLevel,
                points = points,
                prompt = prompt,
                options = options,
                correctIndices = correctIndices,
                imageUri = imageUri,
                hint = hint,
                explanation = explanation
            )
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Soal Fisika ditambahkan & tersinkron Cloud."
                    else "Soal tersimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menambah soal.")
            }
        }
    }

    fun updateQuestion(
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
    ) {
        viewModelScope.launch {
            val res = repository.updateQuestion(
                questionId = questionId,
                classLevel = classLevel,
                chapterId = chapterId,
                subChapterId = subChapterId,
                questionType = questionType,
                difficultyLevel = difficultyLevel,
                points = points,
                prompt = prompt,
                options = options,
                correctIndices = correctIndices,
                imageUri = imageUri,
                hint = hint,
                explanation = explanation
            )
            if (res.isSuccess) {
                val syncedOnline = res.getOrNull() == true
                _events.emit(
                    if (syncedOnline) "Soal diperbarui & tersinkron Cloud."
                    else "Perubahan soal disimpan lokal (siap disinkronkan ke siswa)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal memperbarui soal.")
            }
        }
    }

    fun addQuestionsBatch(items: List<ParsedQuestionInput>) {
        viewModelScope.launch {
            val res = repository.addQuestionsBatch(items)
            if (res.isSuccess) {
                val (count, syncedOnline) = res.getOrNull() ?: (0 to false)
                _events.emit(
                    if (syncedOnline) "$count soal Fisika diimpor & tersinkron Cloud."
                    else "$count soal Fisika disimpan lokal (siap disinkronkan)."
                )
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal mengimpor soal.")
            }
        }
    }

    fun deleteQuestion(questionId: String) {
        viewModelScope.launch {
            val res = repository.deleteQuestion(questionId)
            if (res.isSuccess) {
                _events.emit("Soal dihapus.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus soal.")
            }
        }
    }

    fun deleteStudentActivityLog(logId: String) {
        viewModelScope.launch {
            val res = repository.deleteStudentActivityLog(logId)
            if (res.isFailure) {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus log aktivitas.")
            }
        }
    }

    fun clearAllStudentActivityLogs() {
        viewModelScope.launch {
            val res = repository.clearAllStudentActivityLogs()
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                _events.emit(if (count > 0) "$count log aktivitas dibersihkan." else "Log aktivitas sudah kosong.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal membersihkan log aktivitas.")
            }
        }
    }

    fun deleteExamCheatLog(logId: String) {
        viewModelScope.launch {
            val res = repository.deleteExamCheatLog(logId)
            if (res.isFailure) {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus log kecurangan.")
            }
        }
    }

    fun clearAllExamCheatLogs() {
        viewModelScope.launch {
            val res = repository.clearAllExamCheatLogs()
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                _events.emit(if (count > 0) "$count log kecurangan dibersihkan." else "Log kecurangan sudah kosong.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal membersihkan log kecurangan.")
            }
        }
    }

    fun deleteClientReport(reportId: String) {
        viewModelScope.launch {
            val res = repository.deleteClientReport(reportId)
            if (res.isSuccess) {
                _events.emit("Data laporan siswa dihapus.")
            } else {
                _events.emit(res.exceptionOrNull()?.localizedMessage ?: "Gagal menghapus laporan siswa.")
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}
