package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class UserProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Siswa",
    val email: String = "",
    val photoUri: String = "",
    val totalXp: Long = 0L,
    val completedModuleIds: List<String> = emptyList(),
    val bookmarkedModuleIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AssessmentAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = AssessmentMode.LATIHAN.firestoreValue,
    val subjectId: String = "fisika",
    val moduleId: String = "",
    val title: String = "",
    val score: Long = 0L,
    val correctCount: Long = 0L,
    val totalQuestions: Long = 1L,
    val durationSeconds: Long = 0L,
    val passed: Boolean = false,
    val weakTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val moduleId: String = "",
    val moduleTitle: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuizExamConfig(
    @DocumentId val id: String = "quiz_exam",
    val ulanganQuestionCount: Long = 10L,
    val quizCardCount: Long = 30L,
    val examDurationMinutes: Long = 15L,
    val passingScore: Long = 75L,
    val shuffleQuestions: Boolean = true,
    val shuffleOptions: Boolean = false,
    val chapterTitleOverrides: Map<String, String> = emptyMap(),
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedLatihanQuestionCount(): Int =
        chapterTitleOverrides[OVERRIDE_LATIHAN_COUNT_KEY]?.toIntOrNull()?.coerceIn(1, 50) ?: 10

    fun hiddenSystemQuestionIds(): Set<String> =
        chapterTitleOverrides[OVERRIDE_HIDDEN_SYS_Q_KEY]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

    fun hiddenSystemMaterialIds(): Set<String> =
        chapterTitleOverrides[OVERRIDE_HIDDEN_SYS_M_KEY]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            .orEmpty()

    fun policyForClass(level: ClassLevel): ClassUlanganPolicy =
        ClassUlanganPolicyCodec.decode(level, chapterTitleOverrides[policyOverrideKey(level)])

    fun allUlanganPolicies(): Map<ClassLevel, ClassUlanganPolicy> =
        ClassLevel.entries.associateWith { policyForClass(it) }

    fun clientSyncSettings(): ClientSyncSettings =
        ClientSyncSettingsCodec.decode(chapterTitleOverrides[OVERRIDE_SYNC_SETTINGS_KEY])

    fun hasCustomExamExitPassword(): Boolean =
        !chapterTitleOverrides[OVERRIDE_EXAM_EXIT_PASSWORD_HASH_KEY].isNullOrBlank()

    fun resolvedExamExitPasswordHash(): String =
        chapterTitleOverrides[OVERRIDE_EXAM_EXIT_PASSWORD_HASH_KEY]
            ?.takeIf { it.length == 64 }
            ?: ExamSecurityPolicy.hashExitPassword(ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD)

    fun verifyExamExitPassword(rawPassword: String): Boolean {
        val trimmed = rawPassword.trim()
        if (trimmed.isEmpty()) return false
        return ExamSecurityPolicy.hashExitPassword(trimmed) == resolvedExamExitPasswordHash()
    }

    fun showUlanganReviewAfterSubmit(): Boolean =
        chapterTitleOverrides[OVERRIDE_SHOW_ULANGAN_REVIEW_KEY]?.toBooleanStrictOrNull() ?: false

    companion object {
        const val OVERRIDE_LATIHAN_COUNT_KEY = "__latihan_q_count"
        const val OVERRIDE_HIDDEN_SYS_Q_KEY = "__hidden_sys_q"
        const val OVERRIDE_HIDDEN_SYS_M_KEY = "__hidden_sys_m"
        const val OVERRIDE_ULANGAN_POLICY_PREFIX = "__ulangan_policy_"
        const val OVERRIDE_SYNC_SETTINGS_KEY = "__client_sync_settings"
        const val OVERRIDE_EXAM_EXIT_PASSWORD_HASH_KEY = "__exam_exit_pwd_hash"
        const val OVERRIDE_SHOW_ULANGAN_REVIEW_KEY = "__show_ulangan_review"

        fun policyOverrideKey(level: ClassLevel): String = "$OVERRIDE_ULANGAN_POLICY_PREFIX${level.code}"

        fun withUpdatedUlanganPolicies(
            overrides: Map<String, String>,
            policies: Map<ClassLevel, ClassUlanganPolicy>
        ): Map<String, String> {
            val updated = overrides.toMutableMap()
            policies.forEach { (level, policy) ->
                val clean = policy.copy(classLevel = level).normalized()
                val key = policyOverrideKey(level)
                if (clean == ClassUlanganPolicy(classLevel = level)) {
                    updated.remove(key)
                } else {
                    updated[key] = ClassUlanganPolicyCodec.encode(clean)
                }
            }
            return updated
        }

        fun withUpdatedClientSyncSettings(
            overrides: Map<String, String>,
            settings: ClientSyncSettings
        ): Map<String, String> {
            val updated = overrides.toMutableMap()
            val clean = settings.normalized()
            if (clean == ClientSyncSettings()) {
                updated.remove(OVERRIDE_SYNC_SETTINGS_KEY)
            } else {
                updated[OVERRIDE_SYNC_SETTINGS_KEY] = ClientSyncSettingsCodec.encode(clean)
            }
            return updated
        }

        fun withUpdatedExamExitPassword(
            overrides: Map<String, String>,
            newPassword: String?
        ): Map<String, String> {
            val updated = overrides.toMutableMap()
            val trimmed = newPassword?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed == ExamSecurityPolicy.DEFAULT_EXIT_PASSWORD) {
                updated.remove(OVERRIDE_EXAM_EXIT_PASSWORD_HASH_KEY)
            } else {
                updated[OVERRIDE_EXAM_EXIT_PASSWORD_HASH_KEY] = ExamSecurityPolicy.hashExitPassword(trimmed)
            }
            return updated
        }
    }
}

@Keep
@IgnoreExtraProperties
data class StudentRecord(
    @DocumentId val id: String = "",
    val nis: String = "",
    val fullName: String = "",
    val gender: String = "L",
    val classLevel: String = "X",
    val classRoom: String = "",
    val email: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "TAMU",
    val nis: String = "",
    val nisHash: String = "",
    val fullName: String = "",
    val gender: String = "",
    val classLevel: String = "X",
    val classRoom: String = "",
    val email: String = "",
    val photoUri: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toStudentSession(): StudentSession = StudentSession(
        role = StudentAccessMode.fromString(role),
        nis = nis,
        nisHash = nisHash,
        fullName = fullName,
        gender = gender,
        classLevel = ClassLevel.fromCode(classLevel),
        classRoom = classRoom,
        email = email,
        photoUri = photoUri
    )
}

@Keep
@IgnoreExtraProperties
data class PhysicsMaterialDoc(
    @DocumentId val id: String = "",
    val classLevel: String = "X",
    val chapterTitle: String = "",
    val subChapterTitle: String = "",
    val summary: String = "",
    val contentBody: String = "",
    val formula: String = "",
    val imageUri: String = "",
    val videoUri: String = "",
    val simulationUrl: String = "",
    val estimatedMinutes: Long = 8L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toSubChapter(): PhysicsSubChapter = PhysicsSubChapter(
        id = id,
        classLevel = ClassLevel.fromCode(classLevel),
        chapterId = "custom_${classLevel.lowercase()}_${chapterTitle.hashCode()}",
        chapterTitle = chapterTitle,
        title = subChapterTitle,
        summary = summary,
        contentBody = contentBody,
        formula = formula,
        estimatedMinutes = estimatedMinutes.toInt().coerceIn(1, 120),
        widgetType = InteractiveWidgetType.NONE,
        imageUri = imageUri,
        videoUri = videoUri,
        simulationUrl = simulationUrl,
        isCustomAdmin = true
    )
}

@Keep
@IgnoreExtraProperties
data class PhysicsQuestionDoc(
    @DocumentId val id: String = "",
    val classLevel: String = "X",
    val chapterId: String = "",
    val subChapterId: String = "",
    val questionType: String = "PILIHAN_GANDA",
    val difficultyLevel: String = "MUDAH",
    val points: Long = 10L,
    val prompt: String = "",
    val imageUri: String = "",
    val options: List<String> = emptyList(),
    val correctIndices: List<Long> = emptyList(),
    val hint: String = "",
    val explanation: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toPhysicsQuestion(): PhysicsQuestion = PhysicsQuestion(
        id = id,
        classLevel = ClassLevel.fromCode(classLevel),
        chapterId = chapterId,
        subChapterId = subChapterId,
        topicTag = "Fisika Kelas $classLevel",
        questionType = QuestionType.fromString(questionType),
        difficultyLevel = DifficultyLevel.fromString(difficultyLevel),
        points = points.toInt().coerceIn(5, 100),
        prompt = prompt,
        options = options,
        correctIndices = correctIndices.map { it.toInt() }.toSet(),
        hint = hint,
        explanation = explanation,
        imageUri = imageUri
    )
}

@Keep
@IgnoreExtraProperties
data class StudentPresenceDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val nis: String = "",
    val fullName: String = "",
    val classLevel: String = "",
    val classRoom: String = "",
    val photoUri: String = "",
    val status: String = "ONLINE",
    val activeActivityTitle: String = "",
    val cheatCount: Long = 0L,
    val lastEventType: String = "LOGIN_GOOGLE",
    val lastEventDetail: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentActivityLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nis: String = "",
    val studentName: String = "",
    val classLevel: String = "",
    val classRoom: String = "",
    val email: String = "",
    val photoUri: String = "",
    val eventType: String = "",
    val title: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamCheatLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nis: String = "",
    val studentName: String = "",
    val classLevel: String = "",
    val classRoom: String = "",
    val email: String = "",
    val examModuleId: String = "",
    val examTitle: String = "",
    val violationType: String = "",
    val violationCount: Long = 1L,
    val maxViolations: Long = 3L,
    val autoSubmitted: Boolean = false,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ClientStudentReportDoc(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val clientDeviceId: String = "",
    val role: String = "TAMU",
    val nis: String = "",
    val nisHash: String = "",
    val fullName: String = "Siswa",
    val classLevel: String = "X",
    val classRoom: String = "",
    val email: String = "",
    val photoUri: String = "",
    val photoFileName: String = "",
    val photoDriveUrl: String = "",
    val photoDriveStatus: String = "NONE",
    val pendingPhotoBase64: String = "",
    val totalXp: Long = 0L,
    val completedModulesCount: Long = 0L,
    val completedModuleIds: List<String> = emptyList(),
    val notesCount: Long = 0L,
    val assessmentCount: Long = 0L,
    val bestQuizScore: Long = 0L,
    val avgExamScore: Long = 0L,
    val assessmentSummaries: List<String> = emptyList(),
    val lastActivityTitle: String = "",
    val updatedAtMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedDisplayPhoto(): String =
        photoDriveUrl.takeIf { it.isNotBlank() } ?: photoUri

    fun hasPendingDrivePhotoUpload(): Boolean =
        pendingPhotoBase64.isNotBlank() && photoDriveStatus == "PENDING_UPLOAD"
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}
