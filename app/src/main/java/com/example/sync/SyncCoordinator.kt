package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.File
import com.example.data.AccessPolicy
import com.example.data.AssessmentMode
import com.example.data.ClassLevel
import com.example.data.ClassUlanganPolicy
import com.example.data.ClientReportCodec
import com.example.data.ClientStudentReportDoc
import com.example.data.ClientSyncSettings
import com.example.data.CurriculumCatalog
import com.example.data.DifficultyLevel
import com.example.data.ExamSecurityPolicy
import com.example.data.OfflineAssessmentEntity
import com.example.data.OfflineNoteEntity
import com.example.data.OfflineStudentSessionEntity
import com.example.data.OfflineUserProgressEntity
import com.example.data.ParsedMaterialInput
import com.example.data.ParsedQuestionInput
import com.example.data.ParsedStudentInput
import com.example.data.PendingClientTelemetryEntity
import com.example.data.PhysicsMaterialDoc
import com.example.data.PhysicsQuestionDoc
import com.example.data.QuestionBank
import com.example.data.QuestionType
import com.example.data.QuizExamConfig
import com.example.data.StudentAccessMode
import com.example.data.StudentRecord
import com.example.data.StudentSession
import com.example.data.SyncBundle
import com.example.data.SyncBundleCodec
import com.example.data.SyncDao
import com.example.data.SyncMetadataState
import com.example.data.SyncPreferencesRepository
import com.example.data.SyncRecordStatus
import com.example.data.SyncSourceType
import com.example.data.SyncedClientReportEntity
import com.example.data.SyncedConfigEntity
import com.example.data.SyncedMaterialEntity
import com.example.data.SyncedQuestionEntity
import com.example.data.SyncedStudentEntity
import com.example.data.TelemetryKind
import com.example.data.decodeStringList
import com.example.data.decodeStringMap
import com.example.data.encodeLongList
import com.example.data.encodeStringList
import com.example.data.encodeStringMap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

const val OFFLINE_LOCAL_USER_ID = "offline_local_student"

data class CloudSyncSummary(
    val pushedCount: Int,
    val materialCount: Int,
    val questionCount: Int,
    val studentCount: Int,
    val revision: Long
)

data class AutoSyncOutcome(
    val source: SyncSourceType,
    val revision: Long,
    val materialCount: Int,
    val questionCount: Int,
    val studentCount: Int,
    val serverLabel: String,
    val message: String
)

class SyncCoordinator(
    private val context: Context,
    private val db: FirebaseFirestore,
    val syncDao: SyncDao,
    val syncPrefs: SyncPreferencesRepository,
    private val auth: FirebaseAuth
) {
    private val _isOnlineFlow = MutableStateFlow(LocalSyncClient.isNetworkOnline(context))
    val isOnlineFlow: StateFlow<Boolean> = _isOnlineFlow.asStateFlow()

    init {
        registerConnectivityMonitor()
    }

    private fun registerConnectivityMonitor() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        _isOnlineFlow.value = true
                    }

                    override fun onLost(network: Network) {
                        _isOnlineFlow.value = LocalSyncClient.isNetworkOnline(context)
                    }

                    override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                        val connected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        _isOnlineFlow.value = connected
                    }
                }
            )
        }
    }

    val syncedConfig: Flow<QuizExamConfig> = syncDao.observeConfig().map {
        it?.toQuizExamConfig() ?: QuizExamConfig()
    }

    val syncedMaterials: Flow<List<PhysicsMaterialDoc>> = syncDao.observeActiveMaterials().map { list ->
        list.map { it.toPhysicsMaterialDoc() }
    }

    val syncedQuestions: Flow<List<PhysicsQuestionDoc>> = syncDao.observeActiveQuestions().map { list ->
        list.map { it.toPhysicsQuestionDoc() }
    }

    val syncedStudents: Flow<List<StudentRecord>> = syncDao.observeActiveStudents().map { list ->
        list.map { it.toStudentRecord() }
    }

    val syncedClientReports: Flow<List<ClientStudentReportDoc>> = syncDao.observeAllClientReports().map { list ->
        list.map { it.toClientStudentReportDoc() }
    }

    val pendingAdminUploadCount: Flow<Int> = syncDao.observePendingAdminUploadCount()
    val pendingClientUploadCount: Flow<Int> = combine(
        syncDao.observePendingClientReportCount(),
        syncDao.observePendingTelemetryCount()
    ) { reportCount, telemetryCount -> reportCount + telemetryCount }

    val pendingProfilePhotoUploadCount: Flow<Int> = syncedClientReports.map { reports ->
        reports.count { it.hasPendingDrivePhotoUpload() }
    }

    val syncMetadata: Flow<SyncMetadataState> = syncPrefs.syncMetadata

    fun isOnline(): Boolean {
        val online = LocalSyncClient.isNetworkOnline(context)
        if (_isOnlineFlow.value != online) {
            _isOnlineFlow.value = online
        }
        return online
    }

    fun hasFirebaseUser(): Boolean = auth.currentUser != null

    fun nisHashOf(rawNis: String): String {
        val input = "nis:${rawNis.trim().uppercase()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Mirrors live server-acknowledged Firestore snapshots into Room.
     * Ignores cached offline Firestore snapshots so a fresh Local Server offline sync is never clobbered.
     */
    fun observeLiveCloudConfig(): Flow<Unit> = db.collection("app_config").document("quiz_exam")
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            if (!snap.metadata.isFromCache && snap.exists()) {
                val cfg = snap.toObject(QuizExamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: QuizExamConfig()
                val current = syncDao.getConfigOnce()
                if (current == null || current.syncStatus == SyncRecordStatus.SYNCED) {
                    syncDao.upsertConfig(
                        SyncedConfigEntity(
                            id = "quiz_exam",
                            ulanganQuestionCount = cfg.ulanganQuestionCount,
                            quizCardCount = cfg.quizCardCount,
                            examDurationMinutes = cfg.examDurationMinutes,
                            passingScore = cfg.passingScore,
                            shuffleQuestions = cfg.shuffleQuestions,
                            shuffleOptions = cfg.shuffleOptions,
                            chapterOverridesJson = encodeStringMap(cfg.chapterTitleOverrides),
                            updatedBy = cfg.updatedBy,
                            revision = (current?.revision ?: 0L).coerceAtLeast(1L),
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    )
                }
            }
        }
        .catch { e ->
            if (e is CancellationException) throw e
            Log.w("SyncCoordinator", "Cloud config mirror skipped: ${e.message}")
        }

    fun observeLiveCloudMaterials(): Flow<Unit> = db.collection("materials")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            if (!snap.metadata.isFromCache) {
                val docs = snap.toObjects(PhysicsMaterialDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val pendingIds = syncDao.getPendingMaterials().map { it.id }.toSet()
                syncDao.clearSyncedMaterials()
                syncDao.upsertMaterials(
                    docs.filter { it.id !in pendingIds }.map { doc ->
                        SyncedMaterialEntity(
                            id = doc.id,
                            classLevel = doc.classLevel,
                            chapterTitle = doc.chapterTitle,
                            subChapterTitle = doc.subChapterTitle,
                            summary = doc.summary,
                            contentBody = doc.contentBody,
                            formula = doc.formula,
                            imageUri = doc.imageUri,
                            videoUri = doc.videoUri,
                            simulationUrl = doc.simulationUrl,
                            estimatedMinutes = doc.estimatedMinutes,
                            createdBy = doc.createdBy,
                            createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    }
                )
            }
        }
        .catch { e ->
            if (e is CancellationException) throw e
            Log.w("SyncCoordinator", "Cloud materials mirror skipped: ${e.message}")
        }

    fun observeLiveCloudQuestions(): Flow<Unit> = db.collection("questions")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            if (!snap.metadata.isFromCache) {
                val docs = snap.toObjects(PhysicsQuestionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val pendingIds = syncDao.getPendingQuestions().map { it.id }.toSet()
                syncDao.clearSyncedQuestions()
                syncDao.upsertQuestions(
                    docs.filter { it.id !in pendingIds }.map { doc ->
                        SyncedQuestionEntity(
                            id = doc.id,
                            classLevel = doc.classLevel,
                            chapterId = doc.chapterId,
                            subChapterId = doc.subChapterId,
                            questionType = doc.questionType,
                            difficultyLevel = doc.difficultyLevel,
                            points = doc.points,
                            prompt = doc.prompt,
                            imageUri = doc.imageUri,
                            optionsJson = encodeStringList(doc.options),
                            correctIndicesJson = encodeLongList(doc.correctIndices),
                            hint = doc.hint,
                            explanation = doc.explanation,
                            createdBy = doc.createdBy,
                            createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    }
                )
            }
        }
        .catch { e ->
            if (e is CancellationException) throw e
            Log.w("SyncCoordinator", "Cloud questions mirror skipped: ${e.message}")
        }

    fun observeLiveCloudStudents(): Flow<Unit> = db.collection("students")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots(MetadataChanges.INCLUDE)
        .map { snap ->
            if (!snap.metadata.isFromCache) {
                val docs = snap.toObjects(StudentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val pendingHashes = syncDao.getPendingStudents().map { it.nisHash }.toSet()
                syncDao.clearSyncedStudents()
                syncDao.upsertStudents(
                    docs.mapNotNull { doc ->
                        val nis = doc.nis.trim()
                        if (nis.isBlank()) return@mapNotNull null
                        val hash = nisHashOf(nis)
                        if (hash in pendingHashes) return@mapNotNull null
                        SyncedStudentEntity(
                            nisHash = hash,
                            docId = doc.id.ifBlank { hash },
                            nis = nis,
                            fullName = doc.fullName,
                            gender = doc.gender,
                            classLevel = doc.classLevel,
                            classRoom = doc.classRoom,
                            email = doc.email,
                            createdBy = doc.createdBy,
                            createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    }
                )
            }
        }
        .catch { e ->
            if (e is CancellationException) throw e
            Log.w("SyncCoordinator", "Cloud students mirror skipped: ${e.message}")
        }

    suspend fun buildCurrentBundle(): SyncBundle {
        val cfg = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val mats = syncDao.getActiveMaterialsOnce()
        val qs = syncDao.getActiveQuestionsOnce()
        val studs = syncDao.getActiveStudentsOnce()
        return SyncBundle(
            revision = cfg.revision,
            generatedAtMillis = System.currentTimeMillis(),
            serverName = "Server Lokal ${Build.MODEL}",
            config = cfg,
            materials = mats,
            questions = qs,
            students = studs
        )
    }

    suspend fun bumpLocalRevision(source: SyncSourceType = SyncSourceType.ADMIN_LOCAL): Long {
        val existing = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = existing.revision + 1L
        syncDao.upsertConfig(existing.copy(revision = nextRev, updatedAtMillis = System.currentTimeMillis()))
        syncPrefs.recordSync(source, nextRev, "Perubahan Admin Lokal")
        return nextRev
    }

    /**
     * Online Cloud Sync:
     * 1. If Admin, uploads any pending offline edits (config, materials, questions, students) to Firestore.
     * 2. Pulls latest live data from Firestore (`Source.SERVER`) and saves to Room cache.
     */
    suspend fun syncWithOnlineCloud(isAdmin: Boolean): Result<CloudSyncSummary> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Masuk dengan Google terlebih dahulu untuk sinkronisasi Cloud Online."))
        if (!isOnline()) {
            return Result.failure(IllegalStateException("Perangkat sedang offline. Hubungkan ke internet atau gunakan Server Lokal Offline."))
        }
        return try {
            var pushedCount = 0
            if (isAdmin) {
                pushedCount = pushPendingAdminChangesToCloud(user.uid)
            }

            val cfgSnap = db.collection("app_config").document("quiz_exam").get(Source.SERVER).await()
            val cloudCfg = if (cfgSnap.exists()) {
                cfgSnap.toObject(QuizExamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: QuizExamConfig()
            } else {
                QuizExamConfig()
            }
            val currentRevision = (syncDao.getConfigOnce()?.revision ?: 0L).coerceAtLeast(1L)
            val syncedConfig = SyncedConfigEntity(
                id = "quiz_exam",
                ulanganQuestionCount = cloudCfg.ulanganQuestionCount,
                quizCardCount = cloudCfg.quizCardCount,
                examDurationMinutes = cloudCfg.examDurationMinutes,
                passingScore = cloudCfg.passingScore,
                shuffleQuestions = cloudCfg.shuffleQuestions,
                shuffleOptions = cloudCfg.shuffleOptions,
                chapterOverridesJson = encodeStringMap(cloudCfg.chapterTitleOverrides),
                updatedBy = cloudCfg.updatedBy,
                revision = currentRevision + 1L,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncRecordStatus.SYNCED
            )

            val matSnap = db.collection("materials")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.SERVER)
                .await()
            val matEntities = matSnap.toObjects(PhysicsMaterialDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { doc ->
                    SyncedMaterialEntity(
                        id = doc.id,
                        classLevel = doc.classLevel,
                        chapterTitle = doc.chapterTitle,
                        subChapterTitle = doc.subChapterTitle,
                        summary = doc.summary,
                        contentBody = doc.contentBody,
                        formula = doc.formula,
                        imageUri = doc.imageUri,
                        videoUri = doc.videoUri,
                        simulationUrl = doc.simulationUrl,
                        estimatedMinutes = doc.estimatedMinutes,
                        createdBy = doc.createdBy,
                        createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        syncStatus = SyncRecordStatus.SYNCED
                    )
                }

            val qSnap = db.collection("questions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get(Source.SERVER)
                .await()
            val qEntities = qSnap.toObjects(PhysicsQuestionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { doc ->
                    SyncedQuestionEntity(
                        id = doc.id,
                        classLevel = doc.classLevel,
                        chapterId = doc.chapterId,
                        subChapterId = doc.subChapterId,
                        questionType = doc.questionType,
                        difficultyLevel = doc.difficultyLevel,
                        points = doc.points,
                        prompt = doc.prompt,
                        imageUri = doc.imageUri,
                        optionsJson = encodeStringList(doc.options),
                        correctIndicesJson = encodeLongList(doc.correctIndices),
                        hint = doc.hint,
                        explanation = doc.explanation,
                        createdBy = doc.createdBy,
                        createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        syncStatus = SyncRecordStatus.SYNCED
                    )
                }

            val studentEntities: List<SyncedStudentEntity>? = if (isAdmin) {
                val sSnap = db.collection("students")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .get(Source.SERVER)
                    .await()
                sSnap.toObjects(StudentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .mapNotNull { doc ->
                        val nis = doc.nis.trim()
                        if (nis.isBlank()) return@mapNotNull null
                        SyncedStudentEntity(
                            nisHash = nisHashOf(nis),
                            docId = doc.id.ifBlank { nisHashOf(nis) },
                            nis = nis,
                            fullName = doc.fullName,
                            gender = doc.gender,
                            classLevel = doc.classLevel,
                            classRoom = doc.classRoom,
                            email = doc.email,
                            createdBy = doc.createdBy,
                            createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    }
            } else {
                null
            }

            syncDao.applyRemoteSnapshot(
                config = syncedConfig,
                materials = matEntities,
                questions = qEntities,
                students = studentEntities,
                keepPendingAdminChanges = false
            )
            if (!isAdmin) {
                val activeSess = syncDao.getStudentSessionOnce(OFFLINE_LOCAL_USER_ID)
                if (activeSess?.role == StudentAccessMode.SISWA_AKTIF.firestoreValue) {
                    ClassScopedMediaCache.syncClassMediaOnly(
                        context = context,
                        targetClassLevel = ClassLevel.fromCode(activeSess.classLevel),
                        materials = matEntities,
                        questions = qEntities,
                        cleanOtherClasses = true
                    )
                }
            }
            syncPrefs.recordSync(
                source = SyncSourceType.ONLINE_CLOUD,
                revision = syncedConfig.revision,
                serverLabel = "Cloud Firebase"
            )

            Result.success(
                CloudSyncSummary(
                    pushedCount = pushedCount,
                    materialCount = matEntities.size,
                    questionCount = qEntities.size,
                    studentCount = studentEntities?.size ?: syncDao.getActiveStudentsOnce().size,
                    revision = syncedConfig.revision
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun pushPendingAdminChangesToCloud(uid: String): Int {
        var pushed = 0
        val cfg = syncDao.getConfigOnce()
        if (cfg != null && cfg.syncStatus != SyncRecordStatus.SYNCED) {
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to cfg.ulanganQuestionCount,
                    "quizCardCount" to cfg.quizCardCount,
                    "examDurationMinutes" to cfg.examDurationMinutes,
                    "passingScore" to cfg.passingScore,
                    "shuffleQuestions" to cfg.shuffleQuestions,
                    "shuffleOptions" to cfg.shuffleOptions,
                    "chapterTitleOverrides" to decodeStringMap(cfg.chapterOverridesJson),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncDao.upsertConfig(cfg.copy(syncStatus = SyncRecordStatus.SYNCED))
            pushed++
        }

        val pendingMats = syncDao.getPendingMaterials()
        for (m in pendingMats) {
            val docRef = db.collection("materials").document(m.id)
            if (m.syncStatus == SyncRecordStatus.PENDING_DELETE) {
                runCatching { docRef.delete().await() }
                syncDao.deleteMaterialById(m.id)
            } else {
                val updateFields = mapOf(
                    "classLevel" to m.classLevel,
                    "chapterTitle" to m.chapterTitle,
                    "subChapterTitle" to m.subChapterTitle,
                    "summary" to m.summary,
                    "contentBody" to m.contentBody,
                    "formula" to m.formula,
                    "imageUri" to m.imageUri,
                    "videoUri" to m.videoUri,
                    "simulationUrl" to m.simulationUrl,
                    "estimatedMinutes" to m.estimatedMinutes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching { docRef.update(updateFields).await() }.getOrElse {
                    docRef.set(
                        updateFields + mapOf(
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                syncDao.upsertMaterial(m.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            pushed++
        }

        val pendingQs = syncDao.getPendingQuestions()
        for (q in pendingQs) {
            val docRef = db.collection("questions").document(q.id)
            if (q.syncStatus == SyncRecordStatus.PENDING_DELETE) {
                runCatching { docRef.delete().await() }
                syncDao.deleteQuestionById(q.id)
            } else {
                val options = com.example.data.decodeStringList(q.optionsJson)
                val correct = com.example.data.decodeLongList(q.correctIndicesJson)
                val updateFields = mapOf(
                    "classLevel" to q.classLevel,
                    "chapterId" to q.chapterId,
                    "subChapterId" to q.subChapterId,
                    "questionType" to q.questionType,
                    "difficultyLevel" to q.difficultyLevel,
                    "points" to q.points,
                    "prompt" to q.prompt,
                    "imageUri" to q.imageUri,
                    "options" to options,
                    "correctIndices" to correct,
                    "hint" to q.hint,
                    "explanation" to q.explanation,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching { docRef.update(updateFields).await() }.getOrElse {
                    docRef.set(
                        updateFields + mapOf(
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                syncDao.upsertQuestion(q.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            pushed++
        }

        val pendingStuds = syncDao.getPendingStudents()
        for (s in pendingStuds) {
            val studentRef = db.collection("students").document(s.docId)
            val dirRef = db.collection("student_directory").document(s.nisHash)
            if (s.syncStatus == SyncRecordStatus.PENDING_DELETE) {
                val batch = db.batch()
                batch.delete(studentRef)
                batch.delete(dirRef)
                batch.commit().await()
                syncDao.deleteStudentByNisHash(s.nisHash)
            } else {
                val updateFields = mapOf(
                    "nis" to s.nis,
                    "fullName" to s.fullName,
                    "gender" to s.gender,
                    "classLevel" to s.classLevel,
                    "classRoom" to s.classRoom,
                    "email" to s.email,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val dirFields = mapOf(
                    "nis" to s.nis,
                    "fullName" to s.fullName,
                    "gender" to s.gender,
                    "classLevel" to s.classLevel,
                    "classRoom" to s.classRoom,
                    "email" to s.email,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching {
                    val batch = db.batch()
                    batch.update(studentRef, updateFields)
                    batch.set(dirRef, dirFields)
                    batch.commit().await()
                }.getOrElse {
                    val batch = db.batch()
                    batch.set(
                        studentRef,
                        updateFields + mapOf(
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(dirRef, dirFields)
                    batch.commit().await()
                }
                syncDao.upsertStudent(s.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            pushed++
        }
        return pushed
    }

    /**
     * Mempublikasikan paket sinkronisasi Admin (`cerdasfisika_sync_bundle.json`) ke folder
     * `cerdasfisika app` di Google Drive akun Admin (default: studio08digital@gmail.com)
     * agar semua HP client dapat sinkron lewat internet tanpa login Google.
     */
    suspend fun publishBundleToAdminDrive(
        accessToken: String,
        accountEmail: String
    ): Result<DriveBundlePublishResult> {
        if (!isOnline()) {
            return Result.failure(IllegalStateException("Perangkat sedang offline. Hubungkan internet untuk unggah ke Google Drive Admin."))
        }
        val currentCfg = (syncDao.getConfigOnce() ?: SyncedConfigEntity()).toQuizExamConfig()
        val existingFileId = syncPrefs.syncMetadata.first().driveBundleFileId.takeIf { it.isNotBlank() }
        val initialBundle = buildCurrentBundle()
        val jsonPayload = SyncBundleCodec.encode(initialBundle)

        val publishRes = GoogleDriveMediaManager.publishSyncBundleToDrive(
            accessToken = accessToken,
            bundleJson = jsonPayload,
            existingFileId = existingFileId,
            accountEmail = accountEmail
        )
        if (publishRes.isFailure) return publishRes
        val published = publishRes.getOrThrow()

        // Simpan link Drive bundle ke ClientSyncSettings lalu perbarui file sekali lagi jika URL berubah
        val currentSettings = currentCfg.clientSyncSettings()
        if (currentSettings.driveBundleUrl != published.downloadUrl) {
            val updatedSettings = currentSettings.copy(driveBundleUrl = published.downloadUrl).normalized()
            saveClientSyncSettingsDual(updatedSettings)
            val refreshedBundle = buildCurrentBundle()
            GoogleDriveMediaManager.publishSyncBundleToDrive(
                accessToken = accessToken,
                bundleJson = SyncBundleCodec.encode(refreshedBundle),
                existingFileId = published.fileId,
                accountEmail = accountEmail
            )
        }
        syncPrefs.saveDriveBundleInfo(published.downloadUrl, published.fileId)
        syncPrefs.recordSync(
            source = SyncSourceType.ONLINE_CLOUD,
            revision = (syncDao.getConfigOnce()?.revision ?: initialBundle.revision),
            serverLabel = "Drive Admin (${published.accountEmail})"
        )
        return Result.success(published)
    }

    /**
     * Mengunduh paket sinkronisasi dari link Google Drive Admin tanpa memerlukan akun Google di HP client,
     * lalu mengunduh gambar materi & soal ke ROM HANYA sesuai tingkat kelas siswa aktif.
     */
    suspend fun syncFromDriveBundleUrl(rawUrl: String): Result<Pair<SyncBundle, ClassMediaSyncStats?>> {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) {
            return Result.failure(IllegalArgumentException("Link sinkronisasi Google Drive Admin belum diatur."))
        }
        if (!isOnline()) {
            return Result.failure(IllegalStateException("Tidak ada koneksi internet untuk mengunduh data dari Google Drive Admin."))
        }
        val jsonRes = GoogleDriveMediaManager.downloadPublicDriveBundleJson(trimmedUrl)
        if (jsonRes.isFailure) {
            return Result.failure(jsonRes.exceptionOrNull() ?: IllegalStateException("Gagal mengunduh paket Google Drive."))
        }
        val bundle = runCatching { SyncBundleCodec.decode(jsonRes.getOrThrow()) }.getOrElse { err ->
            return Result.failure(IllegalStateException("Format paket Drive tidak valid: ${err.localizedMessage}"))
        }

        val driveId = GoogleDriveMediaManager.extractGoogleDriveFileId(trimmedUrl).orEmpty()
        syncPrefs.saveDriveBundleInfo(trimmedUrl, driveId)
        syncDao.applyRemoteSnapshot(
            config = bundle.config.copy(syncStatus = SyncRecordStatus.SYNCED),
            materials = bundle.materials.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            questions = bundle.questions.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            students = bundle.students.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            keepPendingAdminChanges = false
        )

        val activeSess = syncDao.getStudentSessionOnce(OFFLINE_LOCAL_USER_ID)
        val mediaStats = syncMediaForActiveSession(
            activeSess = activeSess,
            materials = bundle.materials,
            questions = bundle.questions
        )

        syncPrefs.recordSync(
            source = SyncSourceType.ONLINE_CLOUD,
            revision = bundle.revision,
            serverLabel = "Google Drive Admin"
        )
        return Result.success(bundle to mediaStats)
    }

    /**
     * Mengunduh gambar khusus [classLevel] ke ROM HP dan menghapus cache kelas lain agar hemat penyimpanan.
     */
    suspend fun syncMediaForClassLevel(classLevel: ClassLevel): ClassMediaSyncStats? {
        if (!isOnline()) return null
        val materials = syncDao.getActiveMaterialsOnce()
        val questions = syncDao.getActiveQuestionsOnce()
        return ClassScopedMediaCache.syncClassMediaOnly(
            context = context,
            targetClassLevel = classLevel,
            materials = materials,
            questions = questions,
            cleanOtherClasses = true
        )
    }

    suspend fun syncMediaForActiveSession(
        activeSess: OfflineStudentSessionEntity? = null,
        materials: List<SyncedMaterialEntity>? = null,
        questions: List<SyncedQuestionEntity>? = null
    ): ClassMediaSyncStats? {
        if (!isOnline()) return null
        val sess = activeSess ?: syncDao.getStudentSessionOnce(OFFLINE_LOCAL_USER_ID)
        val mats = materials ?: syncDao.getActiveMaterialsOnce()
        val qs = questions ?: syncDao.getActiveQuestionsOnce()
        return if (sess?.role == StudentAccessMode.SISWA_AKTIF.firestoreValue) {
            ClassScopedMediaCache.syncClassMediaOnly(
                context = context,
                targetClassLevel = ClassLevel.fromCode(sess.classLevel),
                materials = mats,
                questions = qs,
                cleanOtherClasses = true
            )
        } else {
            ClassScopedMediaCache.syncGuestStarterMedia(
                context = context,
                materials = mats,
                questions = qs
            )
        }
    }

    /**
     * Membaca `app_config/quiz_exam` dari Firestore secara langsung (tanpa wajib login Google di HP client)
     * agar client baru langsung mengetahui `driveBundleUrl` & kebijakan ulangan terbaru.
     */
    suspend fun refreshPublicConfigFromFirestore(): QuizExamConfig? {
        if (!isOnline()) return null
        return runCatching {
            withTimeoutOrNull(4000L) {
                val cfgSnap = db.collection("app_config").document("quiz_exam").get(Source.SERVER).await()
                if (!cfgSnap.exists()) return@withTimeoutOrNull null
                val cloudCfg = cfgSnap.toObject(QuizExamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: QuizExamConfig()
                val current = syncDao.getConfigOnce()
                if (current == null || current.syncStatus == SyncRecordStatus.SYNCED) {
                    syncDao.upsertConfig(
                        SyncedConfigEntity(
                            id = "quiz_exam",
                            ulanganQuestionCount = cloudCfg.ulanganQuestionCount,
                            quizCardCount = cloudCfg.quizCardCount,
                            examDurationMinutes = cloudCfg.examDurationMinutes,
                            passingScore = cloudCfg.passingScore,
                            shuffleQuestions = cloudCfg.shuffleQuestions,
                            shuffleOptions = cloudCfg.shuffleOptions,
                            chapterOverridesJson = encodeStringMap(cloudCfg.chapterTitleOverrides),
                            updatedBy = cloudCfg.updatedBy,
                            revision = (current?.revision ?: 0L).coerceAtLeast(1L) + 1L,
                            updatedAtMillis = System.currentTimeMillis(),
                            syncStatus = SyncRecordStatus.SYNCED
                        )
                    )
                }
                val driveUrl = cloudCfg.clientSyncSettings().driveBundleUrl
                if (driveUrl.isNotBlank()) {
                    syncPrefs.saveDriveBundleInfo(
                        url = driveUrl,
                        fileId = GoogleDriveMediaManager.extractGoogleDriveFileId(driveUrl).orEmpty()
                    )
                }
                cloudCfg
            }
        }.getOrNull()
    }

    /**
     * Mengunduh konfigurasi, materi, dan bank soal publik dari Cloud Firestore tanpa login Google di client,
     * lalu langsung mengunduh file gambar Google Drive sesuai tingkat kelas siswa.
     */
    suspend fun syncPublicCurriculumFromFirestore(): Result<AutoSyncOutcome> {
        if (!isOnline()) {
            return Result.failure(IllegalStateException("Perangkat sedang offline."))
        }
        return try {
            val cloudCfg = refreshPublicConfigFromFirestore() ?: (syncDao.getConfigOnce()?.toQuizExamConfig() ?: QuizExamConfig())
            val matSnap = withTimeoutOrNull(6000L) {
                db.collection("materials")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .get(Source.SERVER)
                    .await()
            } ?: return Result.failure(IllegalStateException("Waktu koneksi materi habis."))
            val qSnap = withTimeoutOrNull(6000L) {
                db.collection("questions")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .get(Source.SERVER)
                    .await()
            } ?: return Result.failure(IllegalStateException("Waktu koneksi soal habis."))

            val matEntities = matSnap.toObjects(PhysicsMaterialDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { doc ->
                    SyncedMaterialEntity(
                        id = doc.id,
                        classLevel = doc.classLevel,
                        chapterTitle = doc.chapterTitle,
                        subChapterTitle = doc.subChapterTitle,
                        summary = doc.summary,
                        contentBody = doc.contentBody,
                        formula = doc.formula,
                        imageUri = doc.imageUri,
                        videoUri = doc.videoUri,
                        simulationUrl = doc.simulationUrl,
                        estimatedMinutes = doc.estimatedMinutes,
                        createdBy = doc.createdBy,
                        createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        syncStatus = SyncRecordStatus.SYNCED
                    )
                }
            val qEntities = qSnap.toObjects(PhysicsQuestionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .map { doc ->
                    SyncedQuestionEntity(
                        id = doc.id,
                        classLevel = doc.classLevel,
                        chapterId = doc.chapterId,
                        subChapterId = doc.subChapterId,
                        questionType = doc.questionType,
                        difficultyLevel = doc.difficultyLevel,
                        points = doc.points,
                        prompt = doc.prompt,
                        imageUri = doc.imageUri,
                        optionsJson = encodeStringList(doc.options),
                        correctIndicesJson = encodeLongList(doc.correctIndices),
                        hint = doc.hint,
                        explanation = doc.explanation,
                        createdBy = doc.createdBy,
                        createdAtMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                        syncStatus = SyncRecordStatus.SYNCED
                    )
                }

            val currentCfg = syncDao.getConfigOnce() ?: SyncedConfigEntity()
            val nextRev = (currentCfg.revision + 1L).coerceAtLeast(1L)
            val syncedCfg = SyncedConfigEntity(
                id = "quiz_exam",
                ulanganQuestionCount = cloudCfg.ulanganQuestionCount,
                quizCardCount = cloudCfg.quizCardCount,
                examDurationMinutes = cloudCfg.examDurationMinutes,
                passingScore = cloudCfg.passingScore,
                shuffleQuestions = cloudCfg.shuffleQuestions,
                shuffleOptions = cloudCfg.shuffleOptions,
                chapterOverridesJson = encodeStringMap(cloudCfg.chapterTitleOverrides),
                updatedBy = cloudCfg.updatedBy,
                revision = nextRev,
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncRecordStatus.SYNCED
            )
            val hasPendingAdmin = syncDao.getPendingMaterials().isNotEmpty() ||
                syncDao.getPendingQuestions().isNotEmpty() ||
                (currentCfg.syncStatus != SyncRecordStatus.SYNCED)
            syncDao.applyRemoteSnapshot(
                config = syncedCfg,
                materials = matEntities,
                questions = qEntities,
                students = null,
                keepPendingAdminChanges = hasPendingAdmin
            )

            val mediaStats = syncMediaForActiveSession(
                materials = matEntities,
                questions = qEntities
            )
            val studentCount = syncDao.getActiveStudentsOnce().size
            syncPrefs.recordSync(
                source = SyncSourceType.ONLINE_CLOUD,
                revision = nextRev,
                serverLabel = "Cloud & Drive Media"
            )
            val mediaSuffix = mediaStats?.let {
                " Media ${it.classLevel.code}: ${it.downloadedCount} baru, ${it.alreadyCachedCount} tersimpan."
            }.orEmpty()
            Result.success(
                AutoSyncOutcome(
                    source = SyncSourceType.ONLINE_CLOUD,
                    revision = nextRev,
                    materialCount = matEntities.size,
                    questionCount = qEntities.size,
                    studentCount = studentCount,
                    serverLabel = "Cloud & Drive Media",
                    message = "Sinkronisasi online otomatis berhasil: ${matEntities.size} materi, ${qEntities.size} soal.$mediaSuffix"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pulls latest bundle over LAN HTTP from an offline Local Sync Server (Admin device or School Server).
     * When running as an active student client, media files downloaded are scoped strictly to that student's class level.
     */
    suspend fun syncFromLocalServer(
        rawUrl: String,
        targetClassLevel: ClassLevel? = null,
        pruneOtherClassesMedia: Boolean? = null
    ): Result<SyncBundle> {
        val normalized = LocalSyncClient.normalizeServerUrl(rawUrl)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan alamat IP / URL Server Lokal terlebih dahulu."))
        }
        syncPrefs.saveLocalServerUrl(normalized)
        val res = LocalSyncClient.fetchBundle(normalized)
        if (res.isFailure) return res
        val rawBundle = res.getOrThrow()

        val activeSess = syncDao.getStudentSessionOnce(OFFLINE_LOCAL_USER_ID)
        val scopedClassLevel = targetClassLevel ?: activeSess
            ?.takeIf { it.role == StudentAccessMode.SISWA_AKTIF.firestoreValue }
            ?.let { ClassLevel.fromCode(it.classLevel) }
        val shouldPrune = pruneOtherClassesMedia ?: (scopedClassLevel != null)

        val bundle = downloadAndRewriteLocalMedia(
            baseUrl = normalized,
            bundle = rawBundle,
            targetClassLevel = scopedClassLevel,
            pruneOtherClassesMedia = shouldPrune
        )
        syncDao.applyRemoteSnapshot(
            config = bundle.config.copy(syncStatus = SyncRecordStatus.SYNCED),
            materials = bundle.materials.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            questions = bundle.questions.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            students = bundle.students.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) },
            keepPendingAdminChanges = false
        )
        if (scopedClassLevel != null && isOnline()) {
            ClassScopedMediaCache.syncClassMediaOnly(
                context = context,
                targetClassLevel = scopedClassLevel,
                materials = bundle.materials,
                questions = bundle.questions,
                cleanOtherClasses = true
            )
        }
        val remoteDriveUrl = bundle.config.toQuizExamConfig().clientSyncSettings().driveBundleUrl
        if (remoteDriveUrl.isNotBlank()) {
            syncPrefs.saveDriveBundleInfo(
                url = remoteDriveUrl,
                fileId = GoogleDriveMediaManager.extractGoogleDriveFileId(remoteDriveUrl).orEmpty()
            )
        }
        syncPrefs.recordSync(
            source = SyncSourceType.LOCAL_SERVER,
            revision = bundle.revision,
            serverLabel = bundle.serverName
        )
        return Result.success(bundle)
    }

    private suspend fun downloadAndRewriteLocalMedia(
        baseUrl: String,
        bundle: SyncBundle,
        targetClassLevel: ClassLevel? = null,
        pruneOtherClassesMedia: Boolean = false
    ): SyncBundle {
        val mediaDir = File(context.filesDir, "media_uploads").apply { mkdirs() }
        val fileNames: Set<String> = if (targetClassLevel != null) {
            ClassScopedMediaCache.collectLocalMediaNamesForClass(
                targetClassLevel = targetClassLevel,
                materials = bundle.materials,
                questions = bundle.questions
            )
        } else {
            val allNames = linkedSetOf<String>()
            bundle.materials.forEach { m ->
                GoogleDriveMediaManager.extractLocalMediaFileName(m.imageUri)?.let { allNames.add(it) }
                GoogleDriveMediaManager.extractLocalMediaFileName(m.videoUri)?.let { allNames.add(it) }
            }
            bundle.questions.forEach { q ->
                GoogleDriveMediaManager.extractLocalMediaFileName(q.imageUri)?.let { allNames.add(it) }
                com.example.data.decodeStringList(q.optionsJson).forEach { opt ->
                    com.example.data.QuestionOptionCodec.extractImageUri(opt)?.let { optImg ->
                        GoogleDriveMediaManager.extractLocalMediaFileName(optImg)?.let { allNames.add(it) }
                    }
                }
            }
            allNames
        }

        if (pruneOtherClassesMedia) {
            mediaDir.listFiles()?.forEach { file ->
                if (file.isFile && file.name !in fileNames) {
                    runCatching { file.delete() }
                }
            }
        }
        if (fileNames.isEmpty()) return bundle

        val rewrittenMap = mutableMapOf<String, String>()
        fileNames.forEach { name ->
            val destFile = File(mediaDir, name)
            if (!destFile.exists() || destFile.length() == 0L) {
                LocalSyncClient.downloadMediaFile(baseUrl, name, destFile)
            }
            if (destFile.exists() && destFile.length() > 0L) {
                rewrittenMap[name] = Uri.fromFile(destFile).toString()
            }
        }

        fun rewrite(uri: String): String {
            val name = GoogleDriveMediaManager.extractLocalMediaFileName(uri) ?: return uri
            return rewrittenMap[name] ?: uri
        }

        return bundle.copy(
            materials = bundle.materials.map { m ->
                m.copy(
                    imageUri = rewrite(m.imageUri),
                    videoUri = rewrite(m.videoUri)
                )
            },
            questions = bundle.questions.map { q ->
                val rawOpts = com.example.data.decodeStringList(q.optionsJson)
                val updatedOpts = rawOpts.map { opt ->
                    com.example.data.QuestionOptionCodec.rewriteImageUri(opt, ::rewrite)
                }
                q.copy(
                    imageUri = rewrite(q.imageUri),
                    optionsJson = encodeStringList(updatedOpts)
                )
            }
        )
    }

    /**
     * Pushes current Room bundle from Admin to an external LAN Local Sync Server.
     */
    suspend fun pushToLocalServer(rawUrl: String): Result<SyncBundle> {
        val normalized = LocalSyncClient.normalizeServerUrl(rawUrl)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Masukkan alamat Server Lokal tujuan terlebih dahulu."))
        }
        syncPrefs.saveLocalServerUrl(normalized)
        val bundle = buildCurrentBundle()
        val pushRes = LocalSyncClient.pushBundle(normalized, bundle)
        if (pushRes.isFailure) {
            return Result.failure(pushRes.exceptionOrNull() ?: IllegalStateException("Gagal mengirim ke server lokal."))
        }
        syncPrefs.recordSync(
            source = SyncSourceType.LOCAL_SERVER,
            revision = bundle.revision,
            serverLabel = normalized
        )
        return Result.success(bundle)
    }

    /**
     * Automatic client sync governed by Admin settings without requiring student Google Sign-In:
     * 1) Online via Admin Google Drive bundle URL (or Firebase if Admin signed in),
     * 2) Automatic fallback to Offline Local Server via LAN/Wi-Fi.
     * Downloads images strictly scoped to the active student's class level (X / XI / XII).
     */
    suspend fun syncClientAutomatically(settings: ClientSyncSettings): Result<AutoSyncOutcome> {
        val clean = settings.normalized()
        if (!clean.enableOnlineSync && !clean.enableOfflineLocalSync) {
            return Result.failure(
                IllegalStateException("Sinkronisasi otomatis sedang dinonaktifkan oleh Admin.")
            )
        }

        val savedMeta = syncPrefs.syncMetadata.first()
        var onlineFailure: String? = null

        // 1. Online First (Google Drive Admin Bundle & Firestore Public Curriculum — NO Google Login needed on client)
        if (clean.enableOnlineSync) {
            if (isOnline()) {
                val liveCfg = refreshPublicConfigFromFirestore()
                val liveSettings = liveCfg?.clientSyncSettings() ?: clean
                val effectiveDriveUrl = liveSettings.driveBundleUrl
                    .ifBlank { clean.driveBundleUrl }
                    .ifBlank { savedMeta.driveBundleUrl }

                if (effectiveDriveUrl.isNotBlank()) {
                    val driveRes = syncFromDriveBundleUrl(effectiveDriveUrl)
                    if (driveRes.isSuccess) {
                        val (bundle, stats) = driveRes.getOrThrow()
                        val mediaSuffix = stats?.let {
                            " Media kelas ${it.classLevel.code}: ${it.downloadedCount} baru, ${it.alreadyCachedCount} tersimpan."
                        }.orEmpty()
                        val msg = "Sinkronisasi Drive Admin berhasil (Revisi ${bundle.revision}): ${bundle.materials.size} materi, ${bundle.questions.size} soal.$mediaSuffix"
                        return Result.success(
                            AutoSyncOutcome(
                                source = SyncSourceType.ONLINE_CLOUD,
                                revision = bundle.revision,
                                materialCount = bundle.materials.size,
                                questionCount = bundle.questions.size,
                                studentCount = bundle.students.size,
                                serverLabel = "Google Drive Admin",
                                message = msg
                            )
                        )
                    } else {
                        onlineFailure = driveRes.exceptionOrNull()?.localizedMessage ?: "Paket Google Drive Admin belum dapat dijangkau."
                    }
                }

                // Fallback ke Cloud Firestore + unduh gambar Drive langsung tanpa mewajibkan login Google di client
                val publicCloudRes = syncPublicCurriculumFromFirestore()
                if (publicCloudRes.isSuccess) {
                    return publicCloudRes
                } else if (onlineFailure.isNullOrBlank()) {
                    onlineFailure = publicCloudRes.exceptionOrNull()?.localizedMessage ?: "Cloud Online belum dapat dijangkau."
                }
            } else {
                onlineFailure = "Tidak ada koneksi internet"
            }
        }

        // 2. Fallback to Offline Local Server
        if (clean.enableOfflineLocalSync) {
            val fastCandidates = linkedSetOf<String>()
            LocalSyncClient.normalizeServerUrl(clean.defaultLocalServerUrl)
                .takeIf { it.isNotBlank() }
                ?.let { fastCandidates.add(it) }
            LocalSyncClient.normalizeServerUrl(savedMeta.localServerUrl)
                .takeIf { it.isNotBlank() }
                ?.let { fastCandidates.add(it) }
            LocalSyncClient.guessWifiGatewayUrls(context)
                .map { LocalSyncClient.normalizeServerUrl(it) }
                .filter { it.isNotBlank() }
                .forEach { fastCandidates.add(it) }

            for (candidateUrl in fastCandidates) {
                val health = LocalSyncClient.checkHealthQuick(candidateUrl)
                if (health.isSuccess) {
                    val pullRes = syncFromLocalServer(candidateUrl)
                    if (pullRes.isSuccess) {
                        val b = pullRes.getOrThrow()
                        val msg = "Sinkronisasi Offline (${b.serverName}) berhasil (Revisi ${b.revision}): ${b.materials.size} materi, ${b.questions.size} soal."
                        return Result.success(
                            AutoSyncOutcome(
                                source = SyncSourceType.LOCAL_SERVER,
                                revision = b.revision,
                                materialCount = b.materials.size,
                                questionCount = b.questions.size,
                                studentCount = b.students.size,
                                serverLabel = b.serverName,
                                message = msg
                            )
                        )
                    }
                }
            }

            // Discover local NSD servers on the Wi-Fi / Hotspot network if quick candidates did not respond
            val nsdUrls = withTimeoutOrNull(1800L) {
                LocalSyncServer.discoverLocalServers(context).first { it.isNotEmpty() }
            }.orEmpty()
                .map { LocalSyncClient.normalizeServerUrl(it.url) }
                .filter { it.isNotBlank() && it !in fastCandidates }

            for (nsdUrl in nsdUrls) {
                val health = LocalSyncClient.checkHealthQuick(nsdUrl)
                if (health.isSuccess) {
                    val pullRes = syncFromLocalServer(nsdUrl)
                    if (pullRes.isSuccess) {
                        val b = pullRes.getOrThrow()
                        val msg = "Sinkronisasi Offline (${b.serverName}) berhasil (Revisi ${b.revision}): ${b.materials.size} materi, ${b.questions.size} soal."
                        return Result.success(
                            AutoSyncOutcome(
                                source = SyncSourceType.LOCAL_SERVER,
                                revision = b.revision,
                                materialCount = b.materials.size,
                                questionCount = b.questions.size,
                                studentCount = b.students.size,
                                serverLabel = b.serverName,
                                message = msg
                            )
                        )
                    }
                }
            }
        }

        val errMsg = buildString {
            append("Sinkronisasi otomatis gagal.")
            if (!onlineFailure.isNullOrBlank()) {
                append(" Online: $onlineFailure.")
            }
            if (clean.enableOfflineLocalSync) {
                append(" Offline: Server Lokal Admin tidak ditemukan di Wi-Fi/Hotspot ini.")
            }
        }
        return Result.failure(IllegalStateException(errMsg))
    }

    // ======================== OFFLINE-FIRST ADMIN WRITE HELPERS ========================

    suspend fun saveAdminConfigDual(
        ulanganQuestionCount: Int,
        latihanQuestionCount: Int = 10,
        quizCardCount: Int,
        examDurationMinutes: Int,
        passingScore: Int,
        shuffleQuestions: Boolean,
        shuffleOptions: Boolean,
        showUlanganReview: Boolean = false
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce()
        val nextRev = (prev?.revision ?: 0L) + 1L
        val updatedOverrides = decodeStringMap(prev?.chapterOverridesJson ?: "{}").toMutableMap()
        updatedOverrides[QuizExamConfig.OVERRIDE_LATIHAN_COUNT_KEY] = latihanQuestionCount.coerceIn(1, 50).toString()
        updatedOverrides[QuizExamConfig.OVERRIDE_SHOW_ULANGAN_REVIEW_KEY] = showUlanganReview.toString()
        val entity = SyncedConfigEntity(
            id = "quiz_exam",
            ulanganQuestionCount = ulanganQuestionCount.coerceIn(1, 50).toLong(),
            quizCardCount = quizCardCount.coerceIn(10, 30).toLong(),
            examDurationMinutes = examDurationMinutes.coerceIn(5, 120).toLong(),
            passingScore = passingScore.coerceIn(50, 100).toLong(),
            shuffleQuestions = shuffleQuestions,
            shuffleOptions = shuffleOptions,
            chapterOverridesJson = encodeStringMap(updatedOverrides),
            updatedBy = uid,
            revision = nextRev,
            updatedAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertConfig(entity)

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    db.collection("app_config").document("quiz_exam").set(
                        mapOf(
                            "ulanganQuestionCount" to entity.ulanganQuestionCount,
                            "quizCardCount" to entity.quizCardCount,
                            "examDurationMinutes" to entity.examDurationMinutes,
                            "passingScore" to entity.passingScore,
                            "shuffleQuestions" to entity.shuffleQuestions,
                            "shuffleOptions" to entity.shuffleOptions,
                            "chapterTitleOverrides" to updatedOverrides,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertConfig(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        syncPrefs.recordSync(
            source = if (syncedOnline) SyncSourceType.ONLINE_CLOUD else SyncSourceType.ADMIN_LOCAL,
            revision = nextRev,
            serverLabel = if (syncedOnline) "Cloud Firebase" else "Menunggu Sinkron"
        )
        return Result.success(syncedOnline)
    }

    suspend fun updateBuiltInChapterTitleDual(
        chapterId: String,
        newTitle: String
    ): Result<Boolean> {
        val safeId = chapterId.trim().take(80)
        val safeTitle = newTitle.trim().take(100)
        if (safeId.isEmpty() || safeTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul Bab wajib diisi."))
        }
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = prev.revision + 1L
        val updatedMap = decodeStringMap(prev.chapterOverridesJson).toMutableMap()
        updatedMap[safeId] = safeTitle
        val entity = prev.copy(
            chapterOverridesJson = encodeStringMap(updatedMap),
            updatedBy = uid,
            revision = nextRev,
            updatedAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertConfig(entity)

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    db.collection("app_config").document("quiz_exam").set(
                        mapOf(
                            "ulanganQuestionCount" to entity.ulanganQuestionCount,
                            "quizCardCount" to entity.quizCardCount,
                            "examDurationMinutes" to entity.examDurationMinutes,
                            "passingScore" to entity.passingScore,
                            "shuffleQuestions" to entity.shuffleQuestions,
                            "shuffleOptions" to entity.shuffleOptions,
                            "chapterTitleOverrides" to updatedMap,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertConfig(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        syncPrefs.recordSync(
            source = if (syncedOnline) SyncSourceType.ONLINE_CLOUD else SyncSourceType.ADMIN_LOCAL,
            revision = nextRev,
            serverLabel = if (syncedOnline) "Cloud Firebase" else "Menunggu Sinkron"
        )
        return Result.success(syncedOnline)
    }

    suspend fun updateSubChapterOrderDual(
        classLevel: ClassLevel,
        chapterOrderKey: String,
        orderedSubChapterIds: List<String>
    ): Result<Boolean> {
        val cleanKey = chapterOrderKey.trim()
        val cleanIds = orderedSubChapterIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanKey.isEmpty() || cleanIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Urutan sub bab tidak valid."))
        }
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = prev.revision + 1L
        val currentMap = decodeStringMap(prev.chapterOverridesJson)
        val updatedMap = CurriculumCatalog.applySubChapterOrderUpdate(
            overrides = currentMap,
            level = classLevel,
            chapterOrderKey = cleanKey,
            orderedIds = cleanIds
        )
        return persistChapterOverridesMapDual(prev, updatedMap, uid, nextRev)
    }

    suspend fun migrateCustomChapterOrderKeyDual(
        classLevel: ClassLevel,
        oldTitle: String,
        newTitle: String
    ): Result<Boolean> {
        val prev = syncDao.getConfigOnce() ?: return Result.success(false)
        val currentMap = decodeStringMap(prev.chapterOverridesJson)
        val updatedMap = CurriculumCatalog.migrateCustomChapterOrderKey(
            overrides = currentMap,
            level = classLevel,
            oldTitle = oldTitle,
            newTitle = newTitle
        )
        if (updatedMap == currentMap) return Result.success(false)
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val nextRev = prev.revision + 1L
        return persistChapterOverridesMapDual(prev, updatedMap, uid, nextRev)
    }

    suspend fun saveUlanganPoliciesDual(
        policies: Map<ClassLevel, ClassUlanganPolicy>
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = prev.revision + 1L
        val currentMap = decodeStringMap(prev.chapterOverridesJson)
        val updatedMap = QuizExamConfig.withUpdatedUlanganPolicies(currentMap, policies)
        return persistChapterOverridesMapDual(prev, updatedMap, uid, nextRev)
    }

    suspend fun saveClientSyncSettingsDual(
        settings: ClientSyncSettings
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = prev.revision + 1L
        val currentMap = decodeStringMap(prev.chapterOverridesJson)
        val updatedMap = QuizExamConfig.withUpdatedClientSyncSettings(currentMap, settings)
        return persistChapterOverridesMapDual(prev, updatedMap, uid, nextRev)
    }

    suspend fun saveExamExitPasswordDual(
        newPassword: String?
    ): Result<Boolean> {
        val trimmed = newPassword?.trim()
        if (trimmed != null && trimmed.isNotEmpty() && trimmed.length !in ExamSecurityPolicy.MIN_EXIT_PASSWORD_LENGTH..ExamSecurityPolicy.MAX_EXIT_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "Password keluar ulangan harus ${ExamSecurityPolicy.MIN_EXIT_PASSWORD_LENGTH}–${ExamSecurityPolicy.MAX_EXIT_PASSWORD_LENGTH} karakter."
                )
            )
        }
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
        val nextRev = prev.revision + 1L
        val currentMap = decodeStringMap(prev.chapterOverridesJson)
        val updatedMap = QuizExamConfig.withUpdatedExamExitPassword(currentMap, trimmed)
        return persistChapterOverridesMapDual(prev, updatedMap, uid, nextRev)
    }

    private suspend fun persistChapterOverridesMapDual(
        prev: SyncedConfigEntity,
        updatedMap: Map<String, String>,
        uid: String,
        nextRev: Long
    ): Result<Boolean> {
        val entity = prev.copy(
            chapterOverridesJson = encodeStringMap(updatedMap),
            updatedBy = uid,
            revision = nextRev,
            updatedAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertConfig(entity)

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    db.collection("app_config").document("quiz_exam").set(
                        mapOf(
                            "ulanganQuestionCount" to entity.ulanganQuestionCount,
                            "quizCardCount" to entity.quizCardCount,
                            "examDurationMinutes" to entity.examDurationMinutes,
                            "passingScore" to entity.passingScore,
                            "shuffleQuestions" to entity.shuffleQuestions,
                            "shuffleOptions" to entity.shuffleOptions,
                            "chapterTitleOverrides" to updatedMap,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertConfig(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        syncPrefs.recordSync(
            source = if (syncedOnline) SyncSourceType.ONLINE_CLOUD else SyncSourceType.ADMIN_LOCAL,
            revision = nextRev,
            serverLabel = if (syncedOnline) "Cloud Firebase" else "Menunggu Sinkron"
        )
        return Result.success(syncedOnline)
    }

    suspend fun addAdminMaterialDual(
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
    ): Result<Boolean> {
        val safeChap = chapterTitle.trim().take(100)
        val safeSub = subChapterTitle.trim().take(120)
        if (safeChap.isEmpty() || safeSub.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul Bab dan Sub Bab wajib diisi."))
        }
        val docRef = db.collection("materials").document()
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val entity = SyncedMaterialEntity(
            id = docRef.id,
            classLevel = classLevel.code,
            chapterTitle = safeChap,
            subChapterTitle = safeSub,
            summary = summary.trim().take(1000),
            contentBody = contentBody.trim().take(4000),
            formula = formula.trim().take(300),
            imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(imageUri).take(500),
            videoUri = videoUri.trim().take(500),
            simulationUrl = simulationUrl.trim().take(500),
            estimatedMinutes = estimatedMinutes.coerceIn(1, 120).toLong(),
            createdBy = uid,
            createdAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertMaterial(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    docRef.set(
                        mapOf(
                            "classLevel" to entity.classLevel,
                            "chapterTitle" to entity.chapterTitle,
                            "subChapterTitle" to entity.subChapterTitle,
                            "summary" to entity.summary,
                            "contentBody" to entity.contentBody,
                            "formula" to entity.formula,
                            "imageUri" to entity.imageUri,
                            "videoUri" to entity.videoUri,
                            "simulationUrl" to entity.simulationUrl,
                            "estimatedMinutes" to entity.estimatedMinutes,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertMaterial(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun addAdminMaterialsBatchDual(items: List<ParsedMaterialInput>): Result<Pair<Int, Boolean>> {
        val valid = items.filter { it.chapterTitle.isNotBlank() && it.subChapterTitle.isNotBlank() }
        if (valid.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tidak ada materi valid untuk diimpor (Judul Bab & Sub Bab wajib)."))
        }
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val now = System.currentTimeMillis()
        val entities = valid.mapIndexed { idx, m ->
            val docRef = db.collection("materials").document()
            SyncedMaterialEntity(
                id = docRef.id,
                classLevel = m.classLevel.code,
                chapterTitle = m.chapterTitle.trim().take(100),
                subChapterTitle = m.subChapterTitle.trim().take(120),
                summary = m.summary.trim().take(1000),
                contentBody = m.contentBody.trim().take(4000),
                formula = m.formula.trim().take(300),
                imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(m.imageUri).take(500),
                videoUri = m.videoUri.trim().take(500),
                simulationUrl = m.simulationUrl.trim().take(500),
                estimatedMinutes = m.estimatedMinutes.coerceIn(1, 120).toLong(),
                createdBy = uid,
                createdAtMillis = now + idx,
                syncStatus = SyncRecordStatus.PENDING_CREATE
            )
        }
        syncDao.upsertMaterials(entities)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(6000L) {
                runCatching {
                    entities.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { entity ->
                            batch.set(
                                db.collection("materials").document(entity.id),
                                mapOf(
                                    "classLevel" to entity.classLevel,
                                    "chapterTitle" to entity.chapterTitle,
                                    "subChapterTitle" to entity.subChapterTitle,
                                    "summary" to entity.summary,
                                    "contentBody" to entity.contentBody,
                                    "formula" to entity.formula,
                                    "imageUri" to entity.imageUri,
                                    "videoUri" to entity.videoUri,
                                    "simulationUrl" to entity.simulationUrl,
                                    "estimatedMinutes" to entity.estimatedMinutes,
                                    "createdBy" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertMaterials(entities.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) })
            }
            remoteOk
        } else {
            false
        }
        return Result.success(entities.size to syncedOnline)
    }

    suspend fun updateAdminMaterialDual(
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
    ): Result<Boolean> {
        val safeId = materialId.trim()
        val safeChap = chapterTitle.trim().take(100)
        val safeSub = subChapterTitle.trim().take(120)
        if (safeId.isEmpty() || safeChap.isEmpty() || safeSub.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul Bab dan Sub Bab wajib diisi."))
        }
        val existing = syncDao.getActiveMaterialsOnce().firstOrNull { it.id == safeId }
        val uid = auth.currentUser?.uid ?: existing?.createdBy ?: "offline_admin"
        val entity = SyncedMaterialEntity(
            id = safeId,
            classLevel = classLevel.code,
            chapterTitle = safeChap,
            subChapterTitle = safeSub,
            summary = summary.trim().take(1000),
            contentBody = contentBody.trim().take(4000),
            formula = formula.trim().take(300),
            imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(imageUri).take(500),
            videoUri = videoUri.trim().take(500),
            simulationUrl = simulationUrl.trim().take(500),
            estimatedMinutes = estimatedMinutes.coerceIn(1, 120).toLong(),
            createdBy = existing?.createdBy?.ifBlank { uid } ?: uid,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertMaterial(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    val docRef = db.collection("materials").document(safeId)
                    val updateFields = mapOf(
                        "classLevel" to entity.classLevel,
                        "chapterTitle" to entity.chapterTitle,
                        "subChapterTitle" to entity.subChapterTitle,
                        "summary" to entity.summary,
                        "contentBody" to entity.contentBody,
                        "formula" to entity.formula,
                        "imageUri" to entity.imageUri,
                        "videoUri" to entity.videoUri,
                        "simulationUrl" to entity.simulationUrl,
                        "estimatedMinutes" to entity.estimatedMinutes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    runCatching { docRef.update(updateFields).await() }.getOrElse {
                        docRef.set(
                            updateFields + mapOf(
                                "createdBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertMaterial(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun renameAdminChapterDual(
        classLevel: ClassLevel,
        oldChapterTitle: String,
        newChapterTitle: String
    ): Result<Pair<Int, Boolean>> {
        val safeOld = oldChapterTitle.trim()
        val safeNew = newChapterTitle.trim().take(100)
        if (safeOld.isEmpty() || safeNew.isEmpty()) {
            return Result.failure(IllegalArgumentException("Judul Bab wajib diisi."))
        }
        val targets = syncDao.getActiveMaterialsOnce().filter {
            it.classLevel == classLevel.code && it.chapterTitle.trim().equals(safeOld, ignoreCase = true)
        }
        if (targets.isEmpty()) {
            return Result.success(0 to true)
        }
        val updatedEntities = targets.map {
            it.copy(chapterTitle = safeNew, syncStatus = SyncRecordStatus.PENDING_CREATE)
        }
        syncDao.upsertMaterials(updatedEntities)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(4500L) {
                runCatching {
                    updatedEntities.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { entity ->
                            batch.update(
                                db.collection("materials").document(entity.id),
                                mapOf(
                                    "chapterTitle" to entity.chapterTitle,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertMaterials(updatedEntities.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) })
            }
            remoteOk
        } else {
            false
        }
        return Result.success(updatedEntities.size to syncedOnline)
    }

    suspend fun deleteAdminMaterialDual(materialId: String): Result<Boolean> {
        if (materialId.isBlank()) return Result.failure(IllegalArgumentException("ID materi tidak valid."))
        val existing = syncDao.getActiveMaterialsOnce().firstOrNull { it.id == materialId }
        if (existing != null) {
            syncDao.upsertMaterial(existing.copy(syncStatus = SyncRecordStatus.PENDING_DELETE))
            bumpLocalRevision()
        }
        var hiddenConfigSynced = true
        if (CurriculumCatalog.isSystemSubChapterId(materialId)) {
            val uid = auth.currentUser?.uid ?: "offline_admin"
            val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
            val updatedMap = decodeStringMap(prev.chapterOverridesJson).toMutableMap()
            val hidden = CurriculumCatalog.hiddenSystemMaterialIdsFromOverrides(updatedMap).toMutableSet()
            hidden.add(materialId)
            updatedMap[QuizExamConfig.OVERRIDE_HIDDEN_SYS_M_KEY] = hidden.sorted().joinToString(",")
            hiddenConfigSynced = persistChapterOverridesMapDual(prev, updatedMap, uid, prev.revision + 1L)
                .getOrDefault(false)
        }
        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching { db.collection("materials").document(materialId).delete().await() }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.deleteMaterialById(materialId)
            }
            remoteOk && hiddenConfigSynced
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun addAdminQuestionDual(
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
    ): Result<Boolean> {
        val safePrompt = prompt.trim().take(600)
        val safeOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        val safeCorrect = correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
        if (safePrompt.isEmpty()) return Result.failure(IllegalArgumentException("Teks pertanyaan wajib diisi."))
        if (safeOptions.size !in 2..5) return Result.failure(IllegalArgumentException("Pilihan jawaban harus 2 sampai 5 opsi."))
        if (safeCorrect.isEmpty()) return Result.failure(IllegalArgumentException("Pilih minimal 1 jawaban benar."))
        if (questionType == QuestionType.KOMPLEKS && safeCorrect.size !in 2..3) {
            return Result.failure(IllegalArgumentException("PG Kompleks harus memiliki 2 atau 3 jawaban benar."))
        }

        val docRef = db.collection("questions").document()
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val entity = SyncedQuestionEntity(
            id = docRef.id,
            classLevel = classLevel.code,
            chapterId = chapterId.trim().take(80).ifBlank { "umum" },
            subChapterId = subChapterId.trim().take(80).ifBlank { "umum" },
            questionType = questionType.firestoreValue,
            difficultyLevel = difficultyLevel.firestoreValue,
            points = points.coerceIn(5, 100).toLong(),
            prompt = safePrompt,
            imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(imageUri).take(500),
            optionsJson = encodeStringList(safeOptions),
            correctIndicesJson = encodeLongList(safeCorrect.map { it.toLong() }),
            hint = hint.trim().take(400),
            explanation = explanation.trim().take(800),
            createdBy = uid,
            createdAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertQuestion(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    docRef.set(
                        mapOf(
                            "classLevel" to entity.classLevel,
                            "chapterId" to entity.chapterId,
                            "subChapterId" to entity.subChapterId,
                            "questionType" to entity.questionType,
                            "difficultyLevel" to entity.difficultyLevel,
                            "points" to entity.points,
                            "prompt" to entity.prompt,
                            "imageUri" to entity.imageUri,
                            "options" to safeOptions,
                            "correctIndices" to safeCorrect.map { it.toLong() },
                            "hint" to entity.hint,
                            "explanation" to entity.explanation,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertQuestion(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun updateAdminQuestionDual(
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
    ): Result<Boolean> {
        if (questionId.isBlank()) return Result.failure(IllegalArgumentException("ID soal tidak valid."))
        val safePrompt = prompt.trim().take(600)
        val safeOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
        val safeCorrect = correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
        if (safePrompt.isEmpty()) return Result.failure(IllegalArgumentException("Teks pertanyaan wajib diisi."))
        if (safeOptions.size !in 2..5) return Result.failure(IllegalArgumentException("Pilihan jawaban harus 2 sampai 5 opsi."))
        if (safeCorrect.isEmpty()) return Result.failure(IllegalArgumentException("Pilih minimal 1 jawaban benar."))
        if (questionType == QuestionType.KOMPLEKS && safeCorrect.size !in 2..3) {
            return Result.failure(IllegalArgumentException("PG Kompleks harus memiliki 2 atau 3 jawaban benar."))
        }

        val existing = syncDao.getActiveQuestionsOnce().firstOrNull { it.id == questionId }
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val entity = SyncedQuestionEntity(
            id = questionId,
            classLevel = classLevel.code,
            chapterId = chapterId.trim().take(80).ifBlank { "umum" },
            subChapterId = subChapterId.trim().take(80).ifBlank { "umum" },
            questionType = questionType.firestoreValue,
            difficultyLevel = difficultyLevel.firestoreValue,
            points = points.coerceIn(5, 100).toLong(),
            prompt = safePrompt,
            imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(imageUri).take(500),
            optionsJson = encodeStringList(safeOptions),
            correctIndicesJson = encodeLongList(safeCorrect.map { it.toLong() }),
            hint = hint.trim().take(400),
            explanation = explanation.trim().take(800),
            createdBy = existing?.createdBy?.ifBlank { uid } ?: uid,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertQuestion(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    val docRef = db.collection("questions").document(questionId)
                    val updateFields = mapOf(
                        "classLevel" to entity.classLevel,
                        "chapterId" to entity.chapterId,
                        "subChapterId" to entity.subChapterId,
                        "questionType" to entity.questionType,
                        "difficultyLevel" to entity.difficultyLevel,
                        "points" to entity.points,
                        "prompt" to entity.prompt,
                        "imageUri" to entity.imageUri,
                        "options" to safeOptions,
                        "correctIndices" to safeCorrect.map { it.toLong() },
                        "hint" to entity.hint,
                        "explanation" to entity.explanation,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    runCatching { docRef.update(updateFields).await() }.getOrElse {
                        docRef.set(
                            updateFields + mapOf(
                                "createdBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertQuestion(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun addAdminQuestionsBatchDual(items: List<ParsedQuestionInput>): Result<Pair<Int, Boolean>> {
        if (items.isEmpty()) return Result.failure(IllegalArgumentException("Tidak ada soal valid untuk diimpor."))
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val now = System.currentTimeMillis()
        val entities = items.mapIndexed { idx, q ->
            val safeOptions = q.options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
            val safeCorrect = q.correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
            if (q.prompt.isBlank() || safeOptions.size !in 2..5 || safeCorrect.isEmpty()) {
                return Result.failure(IllegalArgumentException("Terdapat baris soal yang tidak valid."))
            }
            if (q.questionType == QuestionType.KOMPLEKS && safeCorrect.size !in 2..3) {
                return Result.failure(IllegalArgumentException("PG Kompleks harus memiliki 2–3 jawaban benar."))
            }
            val docRef = db.collection("questions").document()
            SyncedQuestionEntity(
                id = docRef.id,
                classLevel = q.classLevel.code,
                chapterId = q.chapterId.trim().take(80).ifBlank { "umum" },
                subChapterId = q.subChapterId.trim().take(80).ifBlank { "umum" },
                questionType = q.questionType.firestoreValue,
                difficultyLevel = q.difficultyLevel.firestoreValue,
                points = q.points.coerceIn(5, 100).toLong(),
                prompt = q.prompt.trim().take(600),
                imageUri = GoogleDriveMediaManager.normalizeShareableMediaUrl(q.imageUri).take(500),
                optionsJson = encodeStringList(safeOptions),
                correctIndicesJson = encodeLongList(safeCorrect.map { it.toLong() }),
                hint = q.hint.trim().take(400),
                explanation = q.explanation.trim().take(800),
                createdBy = uid,
                createdAtMillis = now + idx,
                syncStatus = SyncRecordStatus.PENDING_CREATE
            )
        }
        syncDao.upsertQuestions(entities)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(6000L) {
                runCatching {
                    entities.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { entity ->
                            val opts = com.example.data.decodeStringList(entity.optionsJson)
                            val corrs = com.example.data.decodeLongList(entity.correctIndicesJson)
                            batch.set(
                                db.collection("questions").document(entity.id),
                                mapOf(
                                    "classLevel" to entity.classLevel,
                                    "chapterId" to entity.chapterId,
                                    "subChapterId" to entity.subChapterId,
                                    "questionType" to entity.questionType,
                                    "difficultyLevel" to entity.difficultyLevel,
                                    "points" to entity.points,
                                    "prompt" to entity.prompt,
                                    "imageUri" to entity.imageUri,
                                    "options" to opts,
                                    "correctIndices" to corrs,
                                    "hint" to entity.hint,
                                    "explanation" to entity.explanation,
                                    "createdBy" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertQuestions(entities.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) })
            }
            remoteOk
        } else {
            false
        }
        return Result.success(entities.size to syncedOnline)
    }

    suspend fun deleteAdminQuestionDual(questionId: String): Result<Boolean> {
        if (questionId.isBlank()) return Result.failure(IllegalArgumentException("ID soal tidak valid."))
        val existing = syncDao.getActiveQuestionsOnce().firstOrNull { it.id == questionId }
        if (existing != null) {
            syncDao.upsertQuestion(existing.copy(syncStatus = SyncRecordStatus.PENDING_DELETE))
            bumpLocalRevision()
        }
        var hiddenConfigSynced = true
        if (QuestionBank.isSystemQuestionId(questionId)) {
            val uid = auth.currentUser?.uid ?: "offline_admin"
            val prev = syncDao.getConfigOnce() ?: SyncedConfigEntity()
            val updatedMap = decodeStringMap(prev.chapterOverridesJson).toMutableMap()
            val hidden = QuestionBank.hiddenSystemIdsFromOverrides(updatedMap).toMutableSet()
            hidden.add(questionId)
            updatedMap[QuizExamConfig.OVERRIDE_HIDDEN_SYS_Q_KEY] = hidden.sorted().joinToString(",")
            hiddenConfigSynced = persistChapterOverridesMapDual(prev, updatedMap, uid, prev.revision + 1L)
                .getOrDefault(false)
        }
        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching { db.collection("questions").document(questionId).delete().await() }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.deleteQuestionById(questionId)
            }
            remoteOk && hiddenConfigSynced
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun addAdminStudentDual(
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ): Result<Boolean> {
        val rawNis = nis.trim()
        val safeName = fullName.trim().take(80)
        val safeGender = if (gender.trim().uppercase().startsWith("P")) "P" else "L"
        val safeRoom = classRoom.trim().take(30)
        if (rawNis.isEmpty() || safeName.isEmpty() || safeRoom.isEmpty()) {
            return Result.failure(IllegalArgumentException("NIS, Nama Lengkap, dan Kelas wajib diisi."))
        }
        if (!AccessPolicy.isValidStudentNis(rawNis)) {
            return Result.failure(IllegalArgumentException("NIS harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit."))
        }
        val safeNis = rawNis
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val nisHash = nisHashOf(safeNis)
        syncDao.findStudentByNisHash(nisHash)?.let { existing ->
            return updateAdminStudentDual(
                studentIdOrHash = existing.docId.ifBlank { existing.nisHash },
                nis = safeNis,
                fullName = safeName,
                gender = safeGender,
                classLevel = classLevel,
                classRoom = safeRoom,
                email = email
            )
        }
        val docRef = db.collection("students").document()
        val entity = SyncedStudentEntity(
            nisHash = nisHash,
            docId = docRef.id,
            nis = safeNis,
            fullName = safeName,
            gender = safeGender,
            classLevel = classLevel.code,
            classRoom = safeRoom,
            email = email.trim().take(120),
            createdBy = uid,
            createdAtMillis = System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertStudent(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    val batch = db.batch()
                    batch.set(
                        docRef,
                        mapOf(
                            "nis" to safeNis,
                            "fullName" to safeName,
                            "gender" to safeGender,
                            "classLevel" to classLevel.code,
                            "classRoom" to safeRoom,
                            "email" to entity.email,
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        db.collection("student_directory").document(nisHash),
                        mapOf(
                            "nis" to safeNis,
                            "fullName" to safeName,
                            "gender" to safeGender,
                            "classLevel" to classLevel.code,
                            "classRoom" to safeRoom,
                            "email" to entity.email,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertStudent(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun addAdminStudentsBatchDual(items: List<ParsedStudentInput>): Result<Pair<Int, Boolean>> {
        val valid = items.filter {
            AccessPolicy.isValidStudentNis(it.nis) && it.fullName.isNotBlank() && it.classRoom.isNotBlank()
        }
        if (valid.isEmpty()) return Result.failure(IllegalArgumentException("Tidak ada data murid valid (NIS angka maks. ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit) untuk diimpor."))
        val uid = auth.currentUser?.uid ?: "offline_admin"
        val now = System.currentTimeMillis()
        val entities = valid.mapIndexed { idx, s ->
            val safeNis = s.nis.trim()
            val docRef = db.collection("students").document()
            SyncedStudentEntity(
                nisHash = nisHashOf(safeNis),
                docId = docRef.id,
                nis = safeNis,
                fullName = s.fullName.trim().take(80),
                gender = if (s.gender.trim().uppercase().startsWith("P")) "P" else "L",
                classLevel = s.classLevel.code,
                classRoom = s.classRoom.trim().take(30),
                email = s.email.trim().take(120),
                createdBy = uid,
                createdAtMillis = now + idx,
                syncStatus = SyncRecordStatus.PENDING_CREATE
            )
        }
        syncDao.upsertStudents(entities)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(6000L) {
                runCatching {
                    entities.chunked(200).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { entity ->
                            batch.set(
                                db.collection("students").document(entity.docId),
                                mapOf(
                                    "nis" to entity.nis,
                                    "fullName" to entity.fullName,
                                    "gender" to entity.gender,
                                    "classLevel" to entity.classLevel,
                                    "classRoom" to entity.classRoom,
                                    "email" to entity.email,
                                    "createdBy" to uid,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            batch.set(
                                db.collection("student_directory").document(entity.nisHash),
                                mapOf(
                                    "nis" to entity.nis,
                                    "fullName" to entity.fullName,
                                    "gender" to entity.gender,
                                    "classLevel" to entity.classLevel,
                                    "classRoom" to entity.classRoom,
                                    "email" to entity.email,
                                    "updatedBy" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertStudents(entities.map { it.copy(syncStatus = SyncRecordStatus.SYNCED) })
            }
            remoteOk
        } else {
            false
        }
        return Result.success(entities.size to syncedOnline)
    }

    suspend fun updateAdminStudentDual(
        studentIdOrHash: String,
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ): Result<Boolean> {
        val safeId = studentIdOrHash.trim()
        val rawNis = nis.trim()
        val safeName = fullName.trim().take(80)
        val safeGender = if (gender.trim().uppercase().startsWith("P")) "P" else "L"
        val safeRoom = classRoom.trim().take(30)
        val safeEmail = email.trim().take(120)
        if (safeId.isEmpty() || rawNis.isEmpty() || safeName.isEmpty() || safeRoom.isEmpty()) {
            return Result.failure(IllegalArgumentException("NIS, Nama Lengkap, dan Kelas wajib diisi."))
        }
        if (!AccessPolicy.isValidStudentNis(rawNis)) {
            return Result.failure(IllegalArgumentException("NIS harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit."))
        }
        val safeNis = rawNis
        val existing = syncDao.findStudentByDocId(safeId) ?: syncDao.findStudentByNisHash(safeId)
        val oldNisHash = existing?.nisHash
        val newNisHash = nisHashOf(safeNis)
        val docId = existing?.docId?.ifBlank { safeId } ?: safeId
        val uid = auth.currentUser?.uid ?: existing?.createdBy?.ifBlank { "offline_admin" } ?: "offline_admin"

        if (oldNisHash != null && oldNisHash != newNisHash) {
            syncDao.deleteStudentByNisHash(oldNisHash)
        }
        val entity = SyncedStudentEntity(
            nisHash = newNisHash,
            docId = docId,
            nis = safeNis,
            fullName = safeName,
            gender = safeGender,
            classLevel = classLevel.code,
            classRoom = safeRoom,
            email = safeEmail,
            createdBy = existing?.createdBy?.ifBlank { uid } ?: uid,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            syncStatus = SyncRecordStatus.PENDING_CREATE
        )
        syncDao.upsertStudent(entity)
        bumpLocalRevision()

        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(4000L) {
                runCatching {
                    val studentRef = db.collection("students").document(docId)
                    val newDirRef = db.collection("student_directory").document(newNisHash)
                    val updateFields = mapOf(
                        "nis" to safeNis,
                        "fullName" to safeName,
                        "gender" to safeGender,
                        "classLevel" to classLevel.code,
                        "classRoom" to safeRoom,
                        "email" to safeEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    val dirFields = mapOf(
                        "nis" to safeNis,
                        "fullName" to safeName,
                        "gender" to safeGender,
                        "classLevel" to classLevel.code,
                        "classRoom" to safeRoom,
                        "email" to safeEmail,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    runCatching {
                        val batch = db.batch()
                        batch.update(studentRef, updateFields)
                        if (oldNisHash != null && oldNisHash != newNisHash) {
                            batch.delete(db.collection("student_directory").document(oldNisHash))
                        }
                        batch.set(newDirRef, dirFields)
                        batch.commit().await()
                    }.getOrElse {
                        val batch = db.batch()
                        batch.set(
                            studentRef,
                            updateFields + mapOf(
                                "createdBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (oldNisHash != null && oldNisHash != newNisHash) {
                            batch.delete(db.collection("student_directory").document(oldNisHash))
                        }
                        batch.set(newDirRef, dirFields)
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk) {
                syncDao.upsertStudent(entity.copy(syncStatus = SyncRecordStatus.SYNCED))
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun deleteAdminStudentDual(studentIdOrHash: String): Result<Boolean> {
        if (studentIdOrHash.isBlank()) return Result.failure(IllegalArgumentException("ID murid tidak valid."))
        val target = syncDao.findStudentByDocId(studentIdOrHash) ?: syncDao.findStudentByNisHash(studentIdOrHash)
        if (target != null) {
            syncDao.upsertStudent(target.copy(syncStatus = SyncRecordStatus.PENDING_DELETE))
            bumpLocalRevision()
        }
        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(3500L) {
                runCatching {
                    val batch = db.batch()
                    val docId = target?.docId ?: studentIdOrHash
                    batch.delete(db.collection("students").document(docId))
                    if (target != null) {
                        batch.delete(db.collection("student_directory").document(target.nisHash))
                    }
                    batch.commit().await()
                }.isSuccess
            } == true
            if (remoteOk && target != null) {
                syncDao.deleteStudentByNisHash(target.nisHash)
            }
            remoteOk
        } else {
            false
        }
        return Result.success(syncedOnline)
    }

    suspend fun deleteAdminStudentsBatchDual(studentIdsOrHashes: List<String>): Result<Pair<Int, Boolean>> {
        val cleanIds = studentIdsOrHashes.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pilih minimal 1 data murid untuk dihapus."))
        }
        val resolvedPairs = cleanIds.map { id ->
            val target = syncDao.findStudentByDocId(id) ?: syncDao.findStudentByNisHash(id)
            id to target
        }
        val foundTargets = resolvedPairs.mapNotNull { it.second }.distinctBy { it.nisHash }
        if (foundTargets.isNotEmpty()) {
            syncDao.upsertStudents(foundTargets.map { it.copy(syncStatus = SyncRecordStatus.PENDING_DELETE) })
            bumpLocalRevision()
        }
        val syncedOnline = if (auth.currentUser != null && isOnline()) {
            val remoteOk = withTimeoutOrNull(6000L) {
                runCatching {
                    resolvedPairs.chunked(200).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { (rawId, target) ->
                            val docId = target?.docId?.ifBlank { rawId } ?: rawId
                            batch.delete(db.collection("students").document(docId))
                            if (target != null) {
                                batch.delete(db.collection("student_directory").document(target.nisHash))
                            }
                        }
                        batch.commit().await()
                    }
                }.isSuccess
            } == true
            if (remoteOk && foundTargets.isNotEmpty()) {
                foundTargets.forEach { target ->
                    syncDao.deleteStudentByNisHash(target.nisHash)
                }
            }
            remoteOk
        } else {
            false
        }
        return Result.success(cleanIds.size to syncedOnline)
    }

    // ======================== OFFLINE STUDENT SESSION & LEARNING STORAGE ========================

    suspend fun verifyNisOfflineFromRoom(userId: String, rawNis: String): Result<StudentSession> {
        val cleanNis = rawNis.trim()
        if (cleanNis.isEmpty()) return Result.failure(IllegalArgumentException("NIS wajib diisi."))
        if (!AccessPolicy.isValidStudentNis(cleanNis)) {
            return Result.failure(IllegalArgumentException("NIS harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit."))
        }
        val nisHash = nisHashOf(cleanNis)
        val found = syncDao.findStudentByNisHash(nisHash)
            ?: return Result.failure(
                IllegalArgumentException("NIS '$cleanNis' belum ada di data lokal. Sinkronkan ke Server Lokal Admin atau Cloud Online terlebih dahulu.")
            )
        val level = ClassLevel.fromCode(found.classLevel)
        val gender = found.gender.trim().ifBlank { "L" }
        val resolvedNis = found.nis.ifBlank { cleanNis }
        val prevSession = syncDao.getStudentSessionOnce(userId)
        val prevProg = syncDao.getUserProgressOnce(userId)
        val resolvedEmail = found.email.trim().ifBlank {
            prevSession?.takeIf { it.nis.equals(resolvedNis, ignoreCase = true) }?.email.orEmpty()
                .ifBlank { prevProg?.email.orEmpty() }
                .ifBlank {
                    auth.currentUser?.takeIf { it.uid == userId }?.email.orEmpty()
                }
        }.take(120)
        val resolvedPhoto = prevSession?.takeIf { it.nis.equals(resolvedNis, ignoreCase = true) }?.photoUri.orEmpty()
            .ifBlank { prevProg?.photoUri.orEmpty() }
            .take(500)

        syncDao.upsertStudentSession(
            OfflineStudentSessionEntity(
                userId = userId,
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = resolvedNis,
                nisHash = nisHash,
                fullName = found.fullName,
                gender = gender,
                classLevel = level.code,
                classRoom = found.classRoom,
                email = resolvedEmail,
                photoUri = resolvedPhoto
            )
        )
        syncDao.upsertUserProgress(
            (prevProg ?: OfflineUserProgressEntity(userId = userId, displayName = found.fullName))
                .copy(
                    displayName = found.fullName,
                    email = resolvedEmail.ifBlank { prevProg?.email.orEmpty() },
                    photoUri = resolvedPhoto.ifBlank { prevProg?.photoUri.orEmpty() },
                    updatedAtMillis = System.currentTimeMillis()
                )
        )
        return Result.success(
            StudentSession(
                role = StudentAccessMode.SISWA_AKTIF,
                nis = resolvedNis,
                nisHash = nisHash,
                fullName = found.fullName,
                gender = gender,
                classLevel = level,
                classRoom = found.classRoom,
                email = resolvedEmail,
                photoUri = resolvedPhoto
            )
        )
    }

    suspend fun cacheVerifiedStudent(session: StudentSession, userId: String) {
        if (!session.isActiveStudent) return
        val gender = session.gender.trim().ifBlank { "L" }
        val existingStudent = syncDao.findStudentByNisHash(session.nisHash)
        val existingSession = syncDao.getStudentSessionOnce(userId)
        val existingProgress = syncDao.getUserProgressOnce(userId)

        val resolvedEmail = session.email.trim().ifBlank {
            existingStudent?.email.orEmpty().ifBlank {
                existingSession?.takeIf { it.nisHash == session.nisHash }?.email.orEmpty()
                    .ifBlank { existingProgress?.email.orEmpty() }
            }
        }.take(120)
        val resolvedPhoto = session.photoUri.trim().ifBlank {
            existingSession?.takeIf { it.nisHash == session.nisHash }?.photoUri.orEmpty()
                .ifBlank { existingProgress?.photoUri.orEmpty() }
        }.take(500)

        syncDao.upsertStudent(
            SyncedStudentEntity(
                nisHash = session.nisHash,
                docId = existingStudent?.docId?.ifBlank { session.nisHash } ?: session.nisHash,
                nis = session.nis,
                fullName = session.fullName,
                gender = gender,
                classLevel = session.classLevel.code,
                classRoom = session.classRoom,
                email = resolvedEmail,
                createdBy = existingStudent?.createdBy.orEmpty(),
                createdAtMillis = existingStudent?.createdAtMillis ?: System.currentTimeMillis(),
                syncStatus = existingStudent?.syncStatus ?: SyncRecordStatus.SYNCED
            )
        )
        syncDao.upsertStudentSession(
            OfflineStudentSessionEntity(
                userId = userId,
                role = StudentAccessMode.SISWA_AKTIF.firestoreValue,
                nis = session.nis,
                nisHash = session.nisHash,
                fullName = session.fullName,
                gender = gender,
                classLevel = session.classLevel.code,
                classRoom = session.classRoom,
                email = resolvedEmail,
                photoUri = resolvedPhoto
            )
        )
        syncDao.upsertUserProgress(
            (existingProgress ?: OfflineUserProgressEntity(userId = userId, displayName = session.fullName))
                .copy(
                    displayName = session.fullName,
                    email = resolvedEmail.ifBlank { existingProgress?.email.orEmpty() },
                    photoUri = resolvedPhoto.ifBlank { existingProgress?.photoUri.orEmpty() },
                    updatedAtMillis = System.currentTimeMillis()
                )
        )
    }

    suspend fun backfillAuthenticatedEmail(
        userId: String,
        displayName: String,
        rawEmail: String
    ) {
        val cleanEmail = rawEmail.trim().take(120)
        if (cleanEmail.isBlank()) return
        val now = System.currentTimeMillis()

        val prevProg = syncDao.getUserProgressOnce(userId)
        if (prevProg == null) {
            syncDao.upsertUserProgress(
                OfflineUserProgressEntity(
                    userId = userId,
                    displayName = displayName.trim().ifBlank { "Siswa Fisika" }.take(80),
                    email = cleanEmail,
                    updatedAtMillis = now
                )
            )
        } else if (prevProg.email.isBlank()) {
            syncDao.upsertUserProgress(
                prevProg.copy(email = cleanEmail, updatedAtMillis = now)
            )
        }

        val prevSess = syncDao.getStudentSessionOnce(userId)
        if (prevSess != null && prevSess.email.isBlank()) {
            syncDao.upsertStudentSession(
                prevSess.copy(email = cleanEmail, updatedAtMillis = now)
            )
        }
    }

    suspend fun saveStudentProfileOffline(
        userId: String,
        displayName: String,
        nisHash: String,
        email: String,
        photoUri: String
    ) {
        val cleanEmail = email.trim().take(120)
        val cleanPhoto = photoUri.trim().take(500)
        val now = System.currentTimeMillis()

        val prevProg = syncDao.getUserProgressOnce(userId)
        syncDao.upsertUserProgress(
            (prevProg ?: OfflineUserProgressEntity(
                userId = userId,
                displayName = displayName.trim().ifBlank { "Siswa Fisika" }.take(80)
            )).copy(
                email = cleanEmail,
                photoUri = cleanPhoto,
                updatedAtMillis = now
            )
        )

        val prevSess = syncDao.getStudentSessionOnce(userId)
        if (prevSess != null) {
            syncDao.upsertStudentSession(
                prevSess.copy(
                    email = cleanEmail,
                    photoUri = cleanPhoto,
                    updatedAtMillis = now
                )
            )
        }

        if (nisHash.isNotBlank() && cleanEmail.isNotBlank()) {
            syncDao.findStudentByNisHash(nisHash)?.let { student ->
                syncDao.upsertStudent(student.copy(email = cleanEmail))
            }
        }
    }

    suspend fun switchOfflineStudentToGuest(userId: String) {
        val prevSess = syncDao.getStudentSessionOnce(userId)
        val prevProg = syncDao.getUserProgressOnce(userId)
        syncDao.upsertStudentSession(
            OfflineStudentSessionEntity(
                userId = userId,
                role = StudentAccessMode.TAMU.firestoreValue,
                nis = "",
                nisHash = "",
                fullName = "",
                gender = "",
                classLevel = ClassLevel.X.code,
                classRoom = "",
                email = prevProg?.email ?: prevSess?.email.orEmpty(),
                photoUri = prevProg?.photoUri ?: prevSess?.photoUri.orEmpty()
            )
        )
    }

    suspend fun recordOfflineModuleCompleted(userId: String, displayName: String, moduleId: String, xpReward: Long = 30L) {
        val current = syncDao.getUserProgressOnce(userId) ?: OfflineUserProgressEntity(
            userId = userId,
            displayName = displayName
        )
        val completed = com.example.data.decodeStringList(current.completedModuleIdsJson).toMutableList()
        if (!completed.contains(moduleId) && completed.size < 100) {
            completed.add(moduleId)
            syncDao.upsertUserProgress(
                current.copy(
                    totalXp = (current.totalXp + xpReward).coerceAtMost(1_000_000L),
                    completedModuleIdsJson = encodeStringList(completed),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleOfflineBookmark(userId: String, displayName: String, moduleId: String) {
        val current = syncDao.getUserProgressOnce(userId) ?: OfflineUserProgressEntity(
            userId = userId,
            displayName = displayName
        )
        val bookmarks = com.example.data.decodeStringList(current.bookmarkedModuleIdsJson).toMutableList()
        if (bookmarks.contains(moduleId)) {
            bookmarks.remove(moduleId)
        } else if (bookmarks.size < 100) {
            bookmarks.add(moduleId)
        }
        syncDao.upsertUserProgress(
            current.copy(
                bookmarkedModuleIdsJson = encodeStringList(bookmarks),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveOfflineAssessment(
        userId: String,
        displayName: String,
        mode: String,
        subjectId: String,
        moduleId: String,
        title: String,
        score: Long,
        correctCount: Long,
        totalQuestions: Long,
        durationSeconds: Long,
        passed: Boolean,
        weakTopics: List<String>,
        xpEarned: Long
    ) {
        syncDao.upsertAssessment(
            OfflineAssessmentEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                mode = mode,
                subjectId = subjectId,
                moduleId = moduleId,
                title = title,
                score = score,
                correctCount = correctCount,
                totalQuestions = totalQuestions,
                durationSeconds = durationSeconds,
                passed = passed,
                weakTopicsJson = encodeStringList(weakTopics),
                createdAtMillis = System.currentTimeMillis(),
                syncStatus = SyncRecordStatus.PENDING_CREATE
            )
        )
        if (xpEarned > 0L) {
            val current = syncDao.getUserProgressOnce(userId) ?: OfflineUserProgressEntity(
                userId = userId,
                displayName = displayName
            )
            syncDao.upsertUserProgress(
                current.copy(
                    totalXp = (current.totalXp + xpEarned).coerceAtMost(1_000_000L),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun saveOfflineNote(userId: String, moduleId: String, moduleTitle: String, content: String) {
        syncDao.upsertNote(
            OfflineNoteEntity(
                id = "${userId}_$moduleId",
                userId = userId,
                moduleId = moduleId,
                moduleTitle = moduleTitle,
                content = content.trim().take(1000),
                updatedAtMillis = System.currentTimeMillis(),
                syncStatus = SyncRecordStatus.PENDING_CREATE
            )
        )
    }

    suspend fun deleteOfflineNote(userId: String, moduleId: String) {
        syncDao.deleteNoteById("${userId}_$moduleId")
    }

    // ======================== CLIENT REPORT & AUTO-UPLOAD PIPELINE ========================

    suspend fun getClientDeviceId(): String = syncPrefs.getOrCreateClientDeviceId()

    suspend fun pushPendingAdminChangesIfSignedIn(): Int {
        val uid = auth.currentUser?.uid ?: return 0
        if (!isOnline()) return 0
        return runCatching { pushPendingAdminChangesToCloud(uid) }.getOrDefault(0)
    }

    suspend fun verifyNisOnlineWithoutGoogle(userId: String, rawNis: String): Result<StudentSession> {
        val cleanNis = rawNis.trim()
        if (cleanNis.isEmpty()) {
            return Result.failure(IllegalArgumentException("NIS wajib diisi."))
        }
        if (!AccessPolicy.isValidStudentNis(cleanNis)) {
            return Result.failure(IllegalArgumentException("NIS harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit."))
        }
        val nisHash = nisHashOf(cleanNis)
        if (isOnline()) {
            val dirSnap = runCatching {
                withTimeoutOrNull(4500L) {
                    db.collection("student_directory").document(nisHash).get(Source.SERVER).await()
                }
            }.getOrNull()
            if (dirSnap != null && dirSnap.exists()) {
                val registeredNis = dirSnap.getString("nis")?.trim().orEmpty().ifBlank { cleanNis }
                val fullName = dirSnap.getString("fullName")?.trim().orEmpty().ifBlank { "Siswa Aktif" }.take(80)
                val gender = dirSnap.getString("gender")?.trim().orEmpty().ifBlank { "L" }.take(10)
                val classLevel = ClassLevel.fromCode(dirSnap.getString("classLevel").orEmpty())
                val classRoom = dirSnap.getString("classRoom")?.trim().orEmpty().take(30)
                val prevSess = syncDao.getStudentSessionOnce(userId)
                val prevProg = syncDao.getUserProgressOnce(userId)
                val resolvedEmail = dirSnap.getString("email")?.trim().orEmpty()
                    .ifBlank { prevSess?.takeIf { it.nisHash == nisHash }?.email.orEmpty() }
                    .ifBlank { prevProg?.email.orEmpty() }
                    .take(120)
                val resolvedPhoto = prevSess?.takeIf { it.nisHash == nisHash }?.photoUri.orEmpty()
                    .ifBlank { prevProg?.photoUri.orEmpty() }
                    .take(500)
                val session = StudentSession(
                    role = StudentAccessMode.SISWA_AKTIF,
                    nis = registeredNis,
                    nisHash = nisHash,
                    fullName = fullName,
                    gender = gender,
                    classLevel = classLevel,
                    classRoom = classRoom,
                    email = resolvedEmail,
                    photoUri = resolvedPhoto
                )
                cacheVerifiedStudent(session, userId)
                return Result.success(session)
            }
        }
        return verifyNisOfflineFromRoom(userId, cleanNis)
    }

    suspend fun saveLocalClientProfilePhoto(
        userId: String,
        nis: String,
        fullName: String,
        sourcePhotoUri: String
    ): PreparedProfilePhoto? {
        if (sourcePhotoUri.isBlank()) return null
        return GoogleDriveMediaManager.prepareProfilePhotoPayload(
            context = context,
            sourceUriString = sourcePhotoUri,
            nis = nis,
            fullName = fullName
        )
    }

    /**
     * Membangun laporan konsolidasi progres/nilai/catatan/foto profil siswa ke Room
     * (`synced_client_reports`) agar otomatis terunggah ke Admin saat online (atau via Server Lokal LAN).
     */
    suspend fun rebuildAndQueueClientReport(
        userId: String,
        lastActivityTitle: String = "",
        preparedPhoto: PreparedProfilePhoto? = null,
        isAdminSession: Boolean = false
    ) {
        if (isAdminSession) return
        val deviceId = getClientDeviceId()
        val sess = syncDao.getStudentSessionOnce(userId)
        val prog = syncDao.getUserProgressOnce(userId)
        val assessments = syncDao.getAssessmentsOnce(userId)
        val notes = syncDao.getNotesOnce(userId)

        val isActive = sess?.role == StudentAccessMode.SISWA_AKTIF.firestoreValue &&
            sess.nis.isNotBlank() &&
            sess.nisHash.length == 64

        val reportId = if (isActive) sess!!.nisHash else deviceId
        val existingByReport = syncDao.getClientReportOnce(reportId)
        val existingGuest = if (isActive && existingByReport == null) {
            syncDao.getClientReportOnce(deviceId)
        } else {
            null
        }
        val existing = existingByReport ?: existingGuest

        val nis = if (isActive) sess!!.nis else ""
        val nisHash = if (isActive) sess!!.nisHash else ""
        val fullName = sess?.fullName?.takeIf { it.isNotBlank() }
            ?: prog?.displayName?.takeIf { it.isNotBlank() && !it.equals("Siswa Offline", ignoreCase = true) }
            ?: existing?.fullName?.takeIf { it.isNotBlank() }
            ?: "Siswa Tamu"
        val classLevel = sess?.classLevel?.ifBlank { "X" } ?: existing?.classLevel ?: "X"
        val classRoom = sess?.classRoom.orEmpty().ifBlank { existing?.classRoom.orEmpty() }
        val email = sess?.email?.ifBlank { prog?.email.orEmpty() }.orEmpty().ifBlank { existing?.email.orEmpty() }

        val targetPhotoFileName = GoogleDriveMediaManager.buildStudentProfilePhotoFileName(
            nis = nis,
            fullName = fullName,
            extension = "jpg"
        )

        var resolvedLocalPhotoUri = preparedPhoto?.localFileUri
            ?: sess?.photoUri?.ifBlank { prog?.photoUri.orEmpty() }.orEmpty()
                .ifBlank { existing?.photoUri.orEmpty() }
        var resolvedBase64 = preparedPhoto?.jpegBase64 ?: existing?.pendingPhotoBase64.orEmpty()
        var resolvedDriveUrl = if (preparedPhoto != null) "" else existing?.photoDriveUrl.orEmpty()
        var resolvedPhotoStatus = when {
            preparedPhoto != null -> "PENDING_UPLOAD"
            resolvedBase64.isNotBlank() -> "PENDING_UPLOAD"
            resolvedDriveUrl.isNotBlank() -> "UPLOADED"
            else -> existing?.photoDriveStatus ?: "NONE"
        }

        // Jika siswa sebelumnya memilih foto sebagai Tamu lalu login NIS, siapkan ulang nama `<nis>_<nama siswa>.jpg`
        if (preparedPhoto == null &&
            resolvedLocalPhotoUri.isNotBlank() &&
            !resolvedLocalPhotoUri.startsWith("http", ignoreCase = true) &&
            (existing?.photoFileName != targetPhotoFileName || (resolvedBase64.isBlank() && resolvedDriveUrl.isBlank()))
        ) {
            val rePrepared = GoogleDriveMediaManager.prepareProfilePhotoPayload(
                context = context,
                sourceUriString = resolvedLocalPhotoUri,
                nis = nis,
                fullName = fullName
            )
            if (rePrepared != null) {
                resolvedLocalPhotoUri = rePrepared.localFileUri
                resolvedBase64 = rePrepared.jpegBase64
                resolvedDriveUrl = ""
                resolvedPhotoStatus = "PENDING_UPLOAD"
                if (sess != null && sess.photoUri != rePrepared.localFileUri) {
                    syncDao.upsertStudentSession(sess.copy(photoUri = rePrepared.localFileUri))
                }
                if (prog != null && prog.photoUri != rePrepared.localFileUri) {
                    syncDao.upsertUserProgress(prog.copy(photoUri = rePrepared.localFileUri))
                }
            }
        }

        val completedIds = decodeStringList(prog?.completedModuleIdsJson.orEmpty())
        val quizScores = assessments.filter { it.mode == AssessmentMode.QUIZ.firestoreValue }.map { it.score }
        val examScores = assessments.filter {
            it.mode == AssessmentMode.ULANGAN.firestoreValue || it.mode == AssessmentMode.LATIHAN.firestoreValue
        }.map { it.score }
        val bestQuiz = quizScores.maxOrNull() ?: 0L
        val avgExam = if (examScores.isEmpty()) 0L else examScores.average().toLong().coerceIn(0L, 100L)
        val summaries = assessments.take(20).map { att ->
            val modeLabel = AssessmentMode.fromString(att.mode).label
            val unit = if (att.mode == AssessmentMode.QUIZ.firestoreValue) "xp" else ""
            "$modeLabel • ${att.title.take(40)}: ${att.score}$unit (${att.correctCount}/${att.totalQuestions})"
        }
        val finalActivity = lastActivityTitle.trim().take(140)
            .ifBlank { existing?.lastActivityTitle.orEmpty() }
            .ifBlank { "Membuka aplikasi" }

        val entity = SyncedClientReportEntity(
            reportId = reportId,
            clientDeviceId = deviceId,
            role = if (isActive) StudentAccessMode.SISWA_AKTIF.firestoreValue else StudentAccessMode.TAMU.firestoreValue,
            nis = nis,
            nisHash = nisHash,
            fullName = fullName.take(80),
            classLevel = ClassLevel.fromCode(classLevel).code,
            classRoom = classRoom.take(30),
            email = email.take(120),
            photoUri = resolvedLocalPhotoUri.take(500),
            photoFileName = if (resolvedLocalPhotoUri.isNotBlank() || resolvedDriveUrl.isNotBlank()) targetPhotoFileName else "",
            photoDriveUrl = resolvedDriveUrl.take(500),
            photoDriveStatus = resolvedPhotoStatus,
            pendingPhotoBase64 = resolvedBase64.take(350_000),
            totalXp = (prog?.totalXp ?: 0L).coerceIn(0L, 1_000_000L),
            completedModulesCount = completedIds.size.toLong(),
            completedModuleIdsJson = encodeStringList(completedIds.take(100)),
            notesCount = notes.size.toLong(),
            assessmentCount = assessments.size.toLong(),
            bestQuizScore = bestQuiz.coerceIn(0L, 100_000L),
            avgExamScore = avgExam.coerceIn(0L, 100L),
            assessmentSummariesJson = encodeStringList(summaries),
            lastActivityTitle = finalActivity,
            updatedAtMillis = System.currentTimeMillis(),
            pendingCloudUpload = true
        )
        syncDao.upsertClientReport(entity)
        flushPendingClientUploads()
    }

    suspend fun enqueueOrSendPresence(
        presenceId: String,
        payloadMap: Map<String, Any>
    ) {
        if (isOnline()) {
            val sent = withTimeoutOrNull(3500L) {
                runCatching {
                    db.collection("student_presence").document(presenceId)
                        .set(payloadMap + mapOf("updatedAt" to FieldValue.serverTimestamp()))
                        .await()
                }.isSuccess
            } == true
            if (sent) return
        }
        val json = JSONObject().apply {
            payloadMap.forEach { (k, v) -> put(k, v) }
        }.toString()
        syncDao.insertPendingTelemetry(
            PendingClientTelemetryEntity(
                id = "pres_$presenceId",
                kind = TelemetryKind.PRESENCE,
                docId = presenceId,
                payloadJson = json,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun enqueueOrSendActivityLog(payloadMap: Map<String, Any>) {
        val docRef = db.collection("student_logs").document()
        if (isOnline()) {
            val sent = withTimeoutOrNull(3500L) {
                runCatching {
                    docRef.set(payloadMap + mapOf("createdAt" to FieldValue.serverTimestamp())).await()
                }.isSuccess
            } == true
            if (sent) return
        }
        val json = JSONObject().apply {
            payloadMap.forEach { (k, v) -> put(k, v) }
        }.toString()
        syncDao.insertPendingTelemetry(
            PendingClientTelemetryEntity(
                id = "act_${docRef.id}",
                kind = TelemetryKind.ACTIVITY_LOG,
                docId = docRef.id,
                payloadJson = json,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun enqueueOrSendCheatLog(payloadMap: Map<String, Any>) {
        val docRef = db.collection("exam_cheat_logs").document()
        if (isOnline()) {
            val sent = withTimeoutOrNull(4000L) {
                runCatching {
                    docRef.set(payloadMap + mapOf("createdAt" to FieldValue.serverTimestamp())).await()
                }.isSuccess
            } == true
            if (sent) return
        }
        val json = JSONObject().apply {
            payloadMap.forEach { (k, v) -> put(k, v) }
        }.toString()
        syncDao.insertPendingTelemetry(
            PendingClientTelemetryEntity(
                id = "cheat_${docRef.id}",
                kind = TelemetryKind.CHEAT_LOG,
                docId = docRef.id,
                payloadJson = json,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    /**
     * Mengunggah seluruh perubahan client yang tertunda ke Cloud Firestore (atau Server Lokal LAN bila offline)
     * secara otomatis dari HP manapun tanpa wajib login Google.
     */
    suspend fun flushPendingClientUploads(): Int {
        var uploaded = 0
        val pendingReports = syncDao.getPendingClientReports()
        val meta = syncPrefs.syncMetadata.first()
        val localLanUrl = meta.localServerUrl.trim()

        if (isOnline()) {
            for (report in pendingReports) {
                val completedList = decodeStringList(report.completedModuleIdsJson).take(100)
                val summaryList = decodeStringList(report.assessmentSummariesJson).take(30)
                val fullDataMap = mutableMapOf<String, Any>(
                    "reportId" to report.reportId,
                    "clientDeviceId" to report.clientDeviceId,
                    "role" to report.role,
                    "nis" to report.nis,
                    "nisHash" to report.nisHash,
                    "fullName" to report.fullName,
                    "classLevel" to report.classLevel,
                    "classRoom" to report.classRoom,
                    "email" to report.email,
                    "photoUri" to report.photoUri,
                    "photoFileName" to report.photoFileName,
                    "photoDriveUrl" to report.photoDriveUrl,
                    "photoDriveStatus" to report.photoDriveStatus.ifBlank { "NONE" },
                    "pendingPhotoBase64" to report.pendingPhotoBase64,
                    "totalXp" to report.totalXp,
                    "completedModulesCount" to report.completedModulesCount,
                    "completedModuleIds" to completedList,
                    "notesCount" to report.notesCount,
                    "assessmentCount" to report.assessmentCount,
                    "bestQuizScore" to report.bestQuizScore,
                    "avgExamScore" to report.avgExamScore,
                    "assessmentSummaries" to summaryList,
                    "lastActivityTitle" to report.lastActivityTitle,
                    "updatedAtMillis" to report.updatedAtMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val updateDataMap = fullDataMap.toMutableMap().apply {
                    if (report.photoDriveStatus == "NONE") {
                        remove("photoDriveUrl")
                        remove("photoDriveStatus")
                    }
                }

                val sent = withTimeoutOrNull(4500L) {
                    runCatching {
                        val ref = db.collection("client_reports").document(report.reportId)
                        runCatching {
                            ref.update(updateDataMap).await()
                        }.getOrElse {
                            ref.set(fullDataMap).await()
                        }
                    }.onFailure { err ->
                        Log.w("SyncCoordinator", "Push client_report gagal (${report.reportId}): ${err.message}")
                    }.isSuccess
                } == true

                if (sent) {
                    syncDao.upsertClientReport(report.copy(pendingCloudUpload = false))
                    syncPrefs.recordClientUpload()
                    uploaded++
                }
            }

            val pendingTel = syncDao.getPendingTelemetry()
            for (item in pendingTel) {
                val parsed = runCatching { JSONObject(item.payloadJson) }.getOrNull()
                if (parsed == null) {
                    syncDao.deletePendingTelemetryById(item.id)
                    continue
                }
                val map = linkedMapOf<String, Any>()
                parsed.keys().forEach { key ->
                    map[key] = parsed.get(key)
                }
                val sent = withTimeoutOrNull(3500L) {
                    runCatching {
                        when (item.kind) {
                            TelemetryKind.PRESENCE -> {
                                map["updatedAt"] = FieldValue.serverTimestamp()
                                db.collection("student_presence").document(item.docId).set(map).await()
                            }
                            TelemetryKind.ACTIVITY_LOG -> {
                                map["createdAt"] = FieldValue.serverTimestamp()
                                db.collection("student_logs").document(item.docId).set(map).await()
                            }
                            TelemetryKind.CHEAT_LOG -> {
                                map["createdAt"] = FieldValue.serverTimestamp()
                                db.collection("exam_cheat_logs").document(item.docId).set(map).await()
                            }
                        }
                    }.isSuccess
                } == true
                if (sent) {
                    syncDao.deletePendingTelemetryById(item.id)
                    uploaded++
                }
            }
        } else if (localLanUrl.isNotBlank() && pendingReports.isNotEmpty()) {
            // Fallback ke Server Lokal LAN Admin jika offline
            for (report in pendingReports) {
                val res = LocalSyncClient.pushClientReport(localLanUrl, report.toClientStudentReportDoc())
                if (res.isSuccess) {
                    syncDao.upsertClientReport(report.copy(pendingCloudUpload = false))
                    syncPrefs.recordClientUpload()
                    uploaded++
                }
            }
        }
        return uploaded
    }

    /**
     * Dipanggil di sisi Admin saat akun Google Admin (`studio08digital@gmail.com`) terotorisasi Drive:
     * mengunggah semua `pendingPhotoBase64` milik client ke Google Drive `cerdasfisika app/foto profil/<nis>_<nama siswa>.jpg`.
     */
    suspend fun uploadPendingClientPhotosToDrive(accessToken: String): Result<Int> {
        if (!isOnline()) {
            return Result.failure(IllegalStateException("Perangkat sedang offline."))
        }
        val localPending = syncDao.getAllClientReportsOnce().filter {
            it.pendingPhotoBase64.isNotBlank()
        }
        val cloudPending = if (auth.currentUser != null) {
            runCatching {
                withTimeoutOrNull(4500L) {
                    db.collection("client_reports")
                        .whereEqualTo("photoDriveStatus", "PENDING_UPLOAD")
                        .limit(50)
                        .get(Source.SERVER)
                        .await()
                        .toObjects(ClientStudentReportDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.pendingPhotoBase64.isNotBlank() }
                }
            }.getOrNull().orEmpty()
        } else {
            emptyList()
        }

        val combinedById = linkedMapOf<String, ClientStudentReportDoc>()
        cloudPending.forEach { doc ->
            val id = doc.reportId.ifBlank { doc.id }
            if (id.isNotBlank()) combinedById[id] = doc.copy(id = id, reportId = id)
        }
        localPending.forEach { entity ->
            if (entity.reportId !in combinedById) {
                combinedById[entity.reportId] = entity.toClientStudentReportDoc()
            }
        }

        val targets = combinedById.values.toList()
        if (targets.isEmpty()) return Result.success(0)

        var uploadedCount = 0
        for (doc in targets) {
            val bytes = runCatching {
                Base64.decode(doc.pendingPhotoBase64, Base64.DEFAULT)
            }.getOrNull()?.takeIf { it.isNotEmpty() } ?: continue

            val fileName = doc.photoFileName.ifBlank {
                GoogleDriveMediaManager.buildStudentProfilePhotoFileName(doc.nis, doc.fullName, "jpg")
            }
            val uploadRes = GoogleDriveMediaManager.uploadProfilePhotoBytesToDrive(
                accessToken = accessToken,
                bytes = bytes,
                fileName = fileName,
                mimeType = "image/jpeg"
            )
            if (uploadRes.isFailure) {
                val err = uploadRes.exceptionOrNull()
                if (err?.message?.contains("penuh", ignoreCase = true) == true) {
                    return Result.failure(err)
                }
                continue
            }
            val result = uploadRes.getOrThrow()
            val updatedDoc = doc.copy(
                photoFileName = fileName,
                photoDriveUrl = result.directImageUrl,
                photoDriveStatus = "UPLOADED",
                pendingPhotoBase64 = "",
                photoUri = result.directImageUrl
            )
            syncDao.upsertClientReport(ClientReportCodec.toRoomEntity(updatedDoc, pendingCloudUpload = false))
            if (auth.currentUser != null) {
                runCatching {
                    withTimeoutOrNull(3500L) {
                        db.collection("client_reports").document(updatedDoc.reportId).update(
                            mapOf(
                                "photoFileName" to fileName,
                                "photoDriveUrl" to result.directImageUrl,
                                "photoDriveStatus" to "UPLOADED",
                                "pendingPhotoBase64" to "",
                                "photoUri" to result.directImageUrl,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            uploadedCount++
        }
        return Result.success(uploadedCount)
    }

    suspend fun deleteClientReport(reportId: String): Result<Unit> {
        if (reportId.isBlank()) return Result.success(Unit)
        syncDao.deleteClientReportById(reportId)
        if (auth.currentUser != null && isOnline()) {
            runCatching {
                withTimeoutOrNull(3500L) {
                    db.collection("client_reports").document(reportId).delete().await()
                }
            }
        }
        return Result.success(Unit)
    }
}
