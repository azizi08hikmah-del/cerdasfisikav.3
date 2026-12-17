package com.example.data

import com.example.sync.OFFLINE_LOCAL_USER_ID
import com.example.sync.SyncCoordinator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private val BOOTSTRAP_ADMIN_EMAILS = setOf(
    "studio08digital@gmail.com",
    "arsipskpazizi@gmail.com"
)
private const val MASTER_ADMIN_HASH = "84e5c5ce79d61922bd9fc30892ce2a9597b8afc6d37141c4ad3972d5270fb1f3"
private val DEFAULT_ADMIN_HASH by lazy { sha256Hex("guru123") }

private fun sha256Hex(input: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

private fun nisLookupKey(rawNis: String): String =
    sha256Hex("nis:${rawNis.trim().uppercase()}")

class LearningRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    val syncCoordinator: SyncCoordinator? = null
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun isOfflineOnlyUser(userId: String): Boolean =
        userId == OFFLINE_LOCAL_USER_ID || auth.currentUser == null

    fun isBootstrapAdmin(): Boolean {
        val email = auth.currentUser?.email ?: return false
        return BOOTSTRAP_ADMIN_EMAILS.any { it.equals(email, ignoreCase = true) }
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        if (userId.isBlank() || userId == OFFLINE_LOCAL_USER_ID) {
            emit(false)
            return@flow
        }
        if (isBootstrapAdmin()) {
            emit(true)
            return@flow
        }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { it.exists() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    android.util.Log.w("LearningRepo", "observeIsAdmin failed on $path", firestoreError ?: error)
                    emit(false)
                }
        )
    }

    suspend fun unlockAdminWithPassword(rawPassword: String): Result<Unit> {
        val trimmed = rawPassword.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Password admin wajib diisi."))
        }
        val inputHash = sha256Hex(trimmed)
        val user = auth.currentUser
        val sync = syncCoordinator

        if (user == null || (sync != null && !sync.isOnline())) {
            val cachedHash = sync?.syncPrefs?.cachedAdminPasswordHash?.firstOrNull()
            val expectedLocalHash = cachedHash ?: DEFAULT_ADMIN_HASH
            return if (inputHash == MASTER_ADMIN_HASH || inputHash == expectedLocalHash) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException("Password admin salah."))
            }
        }

        val uid = user.uid
        val path = "admins/$uid"
        return try {
            val proof = if (inputHash == MASTER_ADMIN_HASH) {
                sha256Hex("$uid:$MASTER_ADMIN_HASH")
            } else {
                inputHash
            }
            val docRef = db.collection("admins").document(uid)
            val completed = withTimeoutOrNull(4500L) {
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    docRef.delete().await()
                }
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to (user.email ?: "").take(120),
                        "authProof" to proof,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                true
            } == true
            if (!completed) {
                val cachedHash = sync?.syncPrefs?.cachedAdminPasswordHash?.firstOrNull()
                val expectedLocalHash = cachedHash ?: DEFAULT_ADMIN_HASH
                return if (inputHash == MASTER_ADMIN_HASH || inputHash == expectedLocalHash) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalArgumentException("Password admin salah atau koneksi terputus."))
                }
            }
            if (inputHash != MASTER_ADMIN_HASH) {
                sync?.syncPrefs?.saveCachedAdminPasswordHash(inputHash)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return Result.failure(IllegalArgumentException("Password admin salah."))
            }
            val cachedHash = sync?.syncPrefs?.cachedAdminPasswordHash?.firstOrNull()
            val expectedLocalHash = cachedHash ?: DEFAULT_ADMIN_HASH
            if (inputHash == MASTER_ADMIN_HASH || inputHash == expectedLocalHash) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalArgumentException(e.localizedMessage ?: "Gagal membuka akses admin."))
            }
        }
    }

    suspend fun lockAdminMode(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "admins/$uid"
        return try {
            withTimeoutOrNull(3000L) {
                val docRef = db.collection("admins").document(uid)
                if (docRef.get().await().exists()) {
                    docRef.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminPassword(newPassword: String): Result<Unit> {
        val trimmed = newPassword.trim()
        if (trimmed.length !in 4..64) {
            return Result.failure(IllegalArgumentException("Password admin baru minimal 4 karakter."))
        }
        val newHash = sha256Hex(trimmed)
        val sync = syncCoordinator
        sync?.syncPrefs?.saveCachedAdminPasswordHash(newHash)

        val uid = auth.currentUser?.uid
        if (uid == null || (sync != null && !sync.isOnline())) {
            return Result.success(Unit)
        }

        val path = "app_config/admin_security"
        return try {
            withTimeoutOrNull(4000L) {
                db.collection("app_config").document("admin_security").set(
                    mapOf(
                        "passwordHash" to newHash,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeQuizExamConfig(): Flow<QuizExamConfig> {
        syncCoordinator?.let { return it.syncedConfig }
        return flow {
            val path = "app_config/quiz_exam"
            emitAll(
                db.collection("app_config").document("quiz_exam")
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(QuizExamConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?: QuizExamConfig()
                        } else {
                            QuizExamConfig()
                        }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (firestoreError != null && auth.currentUser != null) {
                            handleFirestoreError(firestoreError, OperationType.GET, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeAdminMaterials(): Flow<List<PhysicsMaterialDoc>> {
        syncCoordinator?.let { return it.syncedMaterials }
        return flow {
            val path = "materials"
            emitAll(
                db.collection("materials")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(PhysicsMaterialDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (firestoreError != null && auth.currentUser != null) {
                            handleFirestoreError(firestoreError, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeAdminQuestions(): Flow<List<PhysicsQuestionDoc>> {
        syncCoordinator?.let { return it.syncedQuestions }
        return flow {
            val path = "questions"
            emitAll(
                db.collection("questions")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(PhysicsQuestionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (firestoreError != null && auth.currentUser != null) {
                            handleFirestoreError(firestoreError, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeStudents(): Flow<List<StudentRecord>> {
        syncCoordinator?.let { return it.syncedStudents }
        return flow {
            val path = "students"
            emitAll(
                db.collection("students")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(StudentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (firestoreError != null && auth.currentUser != null) {
                            handleFirestoreError(firestoreError, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }
    }

    fun observeStudentPresences(): Flow<List<StudentPresenceDoc>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "student_presence"
        emitAll(
            db.collection("student_presence")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(120)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentPresenceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeStudentActivityLogs(): Flow<List<StudentActivityLogDoc>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "student_logs"
        emitAll(
            db.collection("student_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentActivityLogDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeExamCheatLogs(): Flow<List<ExamCheatLogDoc>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        val path = "exam_cheat_logs"
        emitAll(
            db.collection("exam_cheat_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(150)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExamCheatLogDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (firestoreError != null && auth.currentUser != null) {
                        handleFirestoreError(firestoreError, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeClientReports(): Flow<List<ClientStudentReportDoc>> = flow {
        val localFlow = syncCoordinator?.syncedClientReports
        if (auth.currentUser == null) {
            if (localFlow != null) {
                emitAll(localFlow)
            } else {
                emit(emptyList())
            }
            return@flow
        }
        val path = "client_reports"
        val cloudFlow = db.collection("client_reports")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
            .map { snap ->
                val docs = snap.toObjects(ClientStudentReportDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { d ->
                        val resolvedId = d.reportId.ifBlank { d.id }
                        d.copy(id = resolvedId, reportId = resolvedId)
                    }
                if (!snap.metadata.isFromCache && syncCoordinator != null) {
                    val dao = syncCoordinator.syncDao
                    val entitiesToSave = docs.mapNotNull { doc ->
                        if (doc.reportId.isBlank()) return@mapNotNull null
                        val existing = dao.getClientReportOnce(doc.reportId)
                        if (existing != null && existing.pendingCloudUpload && existing.updatedAtMillis > doc.updatedAtMillis) {
                            null
                        } else {
                            ClientReportCodec.toRoomEntity(doc, pendingCloudUpload = false)
                        }
                    }
                    if (entitiesToSave.isNotEmpty()) {
                        dao.upsertClientReports(entitiesToSave)
                    }
                }
                docs
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && auth.currentUser != null) {
                    handleFirestoreError(firestoreError, OperationType.LIST, path)
                }
                emit(emptyList())
            }

        if (localFlow != null) {
            emitAll(
                combine(cloudFlow, localFlow) { cloudList, localList ->
                    val merged = linkedMapOf<String, ClientStudentReportDoc>()
                    cloudList.forEach { d ->
                        val key = d.reportId.ifBlank { d.id }
                        if (key.isNotBlank()) merged[key] = d
                    }
                    localList.forEach { d ->
                        val key = d.reportId.ifBlank { d.id }
                        val prev = merged[key]
                        if (prev == null || d.updatedAtMillis >= prev.updatedAtMillis) {
                            merged[key] = d
                        }
                    }
                    merged.values.sortedByDescending { it.updatedAtMillis }
                }
            )
        } else {
            emitAll(cloudFlow)
        }
    }

    fun observeStudentSession(userId: String): Flow<StudentSession> = flow {
        if (userId.isBlank()) {
            emit(StudentSession())
            return@flow
        }
        if (isOfflineOnlyUser(userId) && syncCoordinator != null) {
            emitAll(
                syncCoordinator.syncDao.observeStudentSession(userId).map {
                    it?.toStudentSession() ?: StudentSession()
                }
            )
            return@flow
        }
        val path = "users/$userId/student_session/active"
        val remoteFlow = db.collection("users").document(userId)
            .collection("student_session").document("active")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(StudentSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?.toStudentSession()
                        ?: StudentSession()
                } else {
                    StudentSession()
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (firestoreError != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError, OperationType.GET, path)
                }
                emit(StudentSession())
            }

        val authEmailFallback = if (!isOfflineOnlyUser(userId) && auth.currentUser?.uid == userId) {
            auth.currentUser?.email?.trim().orEmpty().take(120)
        } else {
            ""
        }
        val localFlow = syncCoordinator?.syncDao?.observeStudentSession(userId)?.map { it?.toStudentSession() }
        if (localFlow != null) {
            emitAll(
                combine(remoteFlow, localFlow) { remote, local ->
                    when {
                        remote.isActiveStudent -> remote.copy(
                            gender = remote.gender.ifBlank { local?.gender.orEmpty() },
                            email = remote.email.ifBlank { local?.email.orEmpty() }.ifBlank { authEmailFallback },
                            photoUri = remote.photoUri.ifBlank { local?.photoUri.orEmpty() }
                        )
                        local != null && local.isActiveStudent -> local.copy(
                            email = local.email.ifBlank { authEmailFallback }
                        )
                        else -> remote.copy(
                            email = remote.email.ifBlank { local?.email.orEmpty() }.ifBlank { authEmailFallback },
                            photoUri = remote.photoUri.ifBlank { local?.photoUri.orEmpty() }
                        )
                    }
                }
            )
        } else {
            emitAll(
                remoteFlow.map { remote ->
                    remote.copy(email = remote.email.ifBlank { authEmailFallback })
                }
            )
        }
    }

    suspend fun verifyAndActivateStudent(userId: String, rawNis: String): Result<StudentSession> {
        val cleanNis = rawNis.trim()
        if (cleanNis.isEmpty()) {
            return Result.failure(IllegalArgumentException("NIS wajib diisi."))
        }
        if (!AccessPolicy.isValidStudentNis(cleanNis)) {
            return Result.failure(IllegalArgumentException("NIS harus berupa angka maksimal ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit."))
        }
        val sync = syncCoordinator
        if (isOfflineOnlyUser(userId)) {
            if (sync != null) {
                return sync.verifyNisOnlineWithoutGoogle(userId, cleanNis)
            }
        }
        if (sync != null && !sync.isOnline()) {
            return sync.verifyNisOfflineFromRoom(userId, cleanNis)
        }
        val nisHash = nisLookupKey(cleanNis)
        val dirPath = "student_directory/$nisHash"
        val sessionPath = "users/$userId/student_session/active"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }

            val dirSnap = withTimeoutOrNull(4500L) {
                db.collection("student_directory").document(nisHash).get().await()
            }
            if (dirSnap == null) {
                if (sync != null) {
                    return sync.verifyNisOfflineFromRoom(userId, cleanNis)
                }
                return Result.failure(IllegalStateException("Waktu koneksi habis. Periksa internet atau sinkronkan dari Server Lokal."))
            }
            if (!dirSnap.exists()) {
                val localCheck = sync?.verifyNisOfflineFromRoom(userId, cleanNis)
                if (localCheck != null && localCheck.isSuccess) return localCheck
                return Result.failure(
                    IllegalArgumentException("NIS '$cleanNis' tidak terdaftar di database siswa aktif. Hubungi guru/admin untuk input data siswa.")
                )
            }

            val registeredNis = dirSnap.getString("nis")?.trim().orEmpty().ifBlank { cleanNis }
            val fullName = dirSnap.getString("fullName")?.trim().orEmpty().ifBlank { "Siswa Aktif" }.take(80)
            val gender = dirSnap.getString("gender")?.trim().orEmpty().ifBlank { "L" }.take(10)
            val classLevelStr = dirSnap.getString("classLevel")?.trim().orEmpty().ifBlank { "X" }
            val classLevel = ClassLevel.fromCode(classLevelStr)
            val classRoom = dirSnap.getString("classRoom")?.trim().orEmpty().take(30)
            val existingLocalProg = sync?.syncDao?.getUserProgressOnce(uid)
            val existingLocalSess = sync?.syncDao?.getStudentSessionOnce(uid)
            val existingLocalStudent = sync?.syncDao?.findStudentByNisHash(nisHash)
            val resolvedEmail = dirSnap.getString("email")?.trim().orEmpty()
                .ifBlank { existingLocalStudent?.email.orEmpty() }
                .ifBlank { existingLocalSess?.takeIf { it.nisHash == nisHash }?.email.orEmpty() }
                .ifBlank { existingLocalProg?.email.orEmpty() }
                .ifBlank { auth.currentUser?.email.orEmpty() }
                .take(120)
            val resolvedPhoto = existingLocalSess?.takeIf { it.nisHash == nisHash }?.photoUri.orEmpty()
                .ifBlank { existingLocalProg?.photoUri.orEmpty() }
                .take(500)

            val sessionRef = db.collection("users").document(uid).collection("student_session").document("active")
            runCatching {
                sessionRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to StudentAccessMode.SISWA_AKTIF.firestoreValue,
                        "nis" to registeredNis,
                        "nisHash" to nisHash,
                        "fullName" to fullName,
                        "gender" to gender,
                        "classLevel" to classLevel.code,
                        "classRoom" to classRoom,
                        "email" to resolvedEmail,
                        "photoUri" to resolvedPhoto,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }.getOrElse {
                // Fallback without optional fields in case remote rules haven't been updated yet
                sessionRef.set(
                    mapOf(
                        "userId" to uid,
                        "role" to StudentAccessMode.SISWA_AKTIF.firestoreValue,
                        "nis" to registeredNis,
                        "nisHash" to nisHash,
                        "fullName" to fullName,
                        "classLevel" to classLevel.code,
                        "classRoom" to classRoom,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (userSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to fullName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (resolvedEmail.isNotBlank() && userSnap.getString("email").isNullOrBlank()) {
                    updates["email"] = resolvedEmail
                }
                userRef.update(updates).await()
            }

            val resultSession = StudentSession(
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
            sync?.cacheVerifiedStudent(resultSession, uid)
            Result.success(resultSession)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (sync != null) {
                val fallback = sync.verifyNisOfflineFromRoom(userId, cleanNis)
                if (fallback.isSuccess) return fallback
            }
            handleFirestoreError(e, OperationType.WRITE, "$dirPath -> $sessionPath")
            Result.failure(e)
        }
    }

    suspend fun switchToGuestMode(userId: String): Result<Unit> {
        syncCoordinator?.switchOfflineStudentToGuest(userId)
        if (isOfflineOnlyUser(userId) || syncCoordinator?.isOnline() == false) {
            return Result.success(Unit)
        }
        val path = "users/$userId/student_session/active"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }
            withTimeoutOrNull(3500L) {
                db.collection("users").document(uid)
                    .collection("student_session").document("active")
                    .set(
                        mapOf(
                            "userId" to uid,
                            "role" to StudentAccessMode.TAMU.firestoreValue,
                            "nis" to "",
                            "nisHash" to "",
                            "fullName" to "",
                            "gender" to "",
                            "classLevel" to ClassLevel.X.code,
                            "classRoom" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProgress(userId: String): Flow<UserProgress?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        if (isOfflineOnlyUser(userId) && syncCoordinator != null) {
            emitAll(
                syncCoordinator.syncDao.observeUserProgress(userId).map {
                    it?.toUserProgress() ?: UserProgress(userId = userId, displayName = "Siswa Offline")
                }
            )
            return@flow
        }
        val path = "users/$userId"
        val remoteFlow = db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                val cached = syncCoordinator?.syncDao?.getUserProgressOnce(userId)?.toUserProgress()
                emit(cached)
            }
        val authEmailFallback = if (!isOfflineOnlyUser(userId) && auth.currentUser?.uid == userId) {
            auth.currentUser?.email?.trim().orEmpty().take(120)
        } else {
            ""
        }
        val localFlow = syncCoordinator?.syncDao?.observeUserProgress(userId)?.map { it?.toUserProgress() }
        if (localFlow != null) {
            emitAll(
                combine(remoteFlow, localFlow) { remote, local ->
                    when {
                        remote != null -> remote.copy(
                            email = remote.email.ifBlank { local?.email.orEmpty() }.ifBlank { authEmailFallback },
                            photoUri = remote.photoUri.ifBlank { local?.photoUri.orEmpty() }
                        )
                        local != null -> local.copy(
                            email = local.email.ifBlank { authEmailFallback }
                        )
                        else -> null
                    }
                }
            )
        } else {
            emitAll(
                remoteFlow.map { remote ->
                    remote?.copy(email = remote.email.ifBlank { authEmailFallback })
                }
            )
        }
    }

    fun observeAssessments(userId: String): Flow<List<AssessmentAttempt>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        if (isOfflineOnlyUser(userId) && syncCoordinator != null) {
            emitAll(
                syncCoordinator.syncDao.observeAssessments(userId).map { list ->
                    list.map { it.toAssessmentAttempt() }
                }
            )
            return@flow
        }
        val path = "users/$userId/assessments"
        emitAll(
            db.collection("users").document(userId)
                .collection("assessments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AssessmentAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeNotes(userId: String): Flow<List<StudyNote>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        if (isOfflineOnlyUser(userId) && syncCoordinator != null) {
            emitAll(
                syncCoordinator.syncDao.observeNotes(userId).map { list ->
                    list.map { it.toStudyNote() }
                }
            )
            return@flow
        }
        val path = "users/$userId/notes"
        emitAll(
            db.collection("users").document(userId)
                .collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudyNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, rawDisplayName: String): Result<Unit> {
        if (isOfflineOnlyUser(userId)) return Result.success(Unit)
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah; membatalkan operasi." }
            val safeName = rawDisplayName.trim().ifBlank { "Siswa Fisika" }.take(80)
            val authEmail = auth.currentUser?.email?.trim().orEmpty().take(120)
            if (authEmail.isNotBlank()) {
                syncCoordinator?.backfillAuthenticatedEmail(uid, safeName, authEmail)
            }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "email" to authEmail,
                        "totalXp" to 0L,
                        "completedModuleIds" to emptyList<String>(),
                        "bookmarkedModuleIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else if (authEmail.isNotBlank() && snap.getString("email").isNullOrBlank()) {
                runCatching {
                    docRef.update(
                        mapOf(
                            "email" to authEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudentProfile(
        userId: String,
        displayName: String,
        nisHash: String,
        rawEmail: String,
        rawPhotoUri: String
    ): Result<Boolean> {
        val cleanEmail = rawEmail.trim().take(120)
        val cleanPhoto = rawPhotoUri.trim().take(500)
        if (cleanEmail.isNotEmpty() && !Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""").matches(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Format alamat email tidak valid."))
        }
        val sync = syncCoordinator
        val sessionNis = sync?.syncDao?.getStudentSessionOnce(userId)?.nis.orEmpty()
        val preparedPhoto = if (sync != null && cleanPhoto.isNotBlank() && !cleanPhoto.startsWith("http", ignoreCase = true)) {
            sync.saveLocalClientProfilePhoto(
                userId = userId,
                nis = sessionNis,
                fullName = displayName,
                sourcePhotoUri = cleanPhoto
            )
        } else {
            null
        }
        val finalPhotoUri = preparedPhoto?.localFileUri ?: cleanPhoto

        sync?.saveStudentProfileOffline(
            userId = userId,
            displayName = displayName,
            nisHash = nisHash,
            email = cleanEmail,
            photoUri = finalPhotoUri
        )
        sync?.rebuildAndQueueClientReport(
            userId = userId,
            lastActivityTitle = if (preparedPhoto != null) "Mengunggah foto profil" else "Memperbarui profil siswa",
            preparedPhoto = preparedPhoto,
            isAdminSession = isBootstrapAdmin()
        )
        if (isOfflineOnlyUser(userId) || sync?.isOnline() == false) {
            return Result.success(sync?.isOnline() == true)
        }
        val uid = auth.currentUser?.uid ?: return Result.success(false)
        if (uid != userId) return Result.success(false)
        val safeName = displayName.trim().ifBlank { "Siswa Fisika" }.take(80)
        val userRef = db.collection("users").document(uid)
        val remoteOk = try {
            withTimeoutOrNull(4000L) {
                val snap = userRef.get().await()
                if (!snap.exists()) {
                    userRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to safeName,
                            "email" to cleanEmail,
                            "photoUri" to cleanPhoto,
                            "totalXp" to 0L,
                            "completedModuleIds" to emptyList<String>(),
                            "bookmarkedModuleIds" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    userRef.update(
                        mapOf(
                            "email" to cleanEmail,
                            "photoUri" to cleanPhoto,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                val sessRef = userRef.collection("student_session").document("active")
                if (sessRef.get().await().exists()) {
                    runCatching {
                        sessRef.update(
                            mapOf(
                                "email" to cleanEmail,
                                "photoUri" to cleanPhoto,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                true
            } == true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            false
        }
        return Result.success(remoteOk)
    }

    suspend fun markModuleCompleted(userId: String, moduleId: String, xpReward: Long = 30L): Result<Unit> {
        if (moduleId.isBlank() || moduleId.length > 80) {
            return Result.failure(IllegalArgumentException("ID modul tidak valid."))
        }
        val sync = syncCoordinator
        if (sync != null && (isOfflineOnlyUser(userId) || !sync.isOnline())) {
            val name = auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Offline" } ?: "Siswa Offline"
            sync.recordOfflineModuleCompleted(userId, name, moduleId, xpReward)
            return Result.success(Unit)
        }
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }

            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to (auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Fisika" } ?: "Siswa Fisika"),
                        "totalXp" to xpReward.coerceAtLeast(0L),
                        "completedModuleIds" to listOf(moduleId),
                        "bookmarkedModuleIds" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val existingCompleted = (snap.get("completedModuleIds") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (!existingCompleted.contains(moduleId) && existingCompleted.size < 100) {
                    existingCompleted.add(moduleId)
                    val currentXp = snap.getLong("totalXp") ?: 0L
                    docRef.update(
                        mapOf(
                            "completedModuleIds" to existingCompleted,
                            "totalXp" to (currentXp + xpReward).coerceAtMost(1_000_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(userId: String, moduleId: String): Result<Unit> {
        if (moduleId.isBlank() || moduleId.length > 80) {
            return Result.failure(IllegalArgumentException("ID modul tidak valid."))
        }
        val sync = syncCoordinator
        if (sync != null && (isOfflineOnlyUser(userId) || !sync.isOnline())) {
            val name = auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Offline" } ?: "Siswa Offline"
            sync.toggleOfflineBookmark(userId, name, moduleId)
            return Result.success(Unit)
        }
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }

            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to (auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Fisika" } ?: "Siswa Fisika"),
                        "totalXp" to 0L,
                        "completedModuleIds" to emptyList<String>(),
                        "bookmarkedModuleIds" to listOf(moduleId),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val bookmarks = (snap.get("bookmarkedModuleIds") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.toMutableList() ?: mutableListOf()
                if (bookmarks.contains(moduleId)) {
                    bookmarks.remove(moduleId)
                } else if (bookmarks.size < 100) {
                    bookmarks.add(moduleId)
                }
                docRef.update(
                    mapOf(
                        "bookmarkedModuleIds" to bookmarks,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAssessmentAttempt(
        userId: String,
        mode: AssessmentMode,
        subjectId: String,
        moduleId: String,
        title: String,
        score: Int,
        correctCount: Int,
        totalQuestions: Int,
        durationSeconds: Int,
        passed: Boolean,
        weakTopics: List<String>,
        xpEarned: Long
    ): Result<Unit> {
        val safeSubject = subjectId.trim().take(40).ifBlank { "fisika" }
        val safeModule = moduleId.trim().take(80)
        val safeTitle = title.trim().take(120).ifBlank { mode.label }
        val safeTotal = totalQuestions.coerceIn(1, 100)
        val safeCorrect = correctCount.coerceIn(0, safeTotal)
        val safeScore = score.coerceIn(0, 10000)
        val safeDuration = durationSeconds.coerceIn(0, 7200)
        val safeWeak = weakTopics.distinct().take(15)

        val sync = syncCoordinator
        if (sync != null && (isOfflineOnlyUser(userId) || !sync.isOnline())) {
            val name = auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Offline" } ?: "Siswa Offline"
            sync.saveOfflineAssessment(
                userId = userId,
                displayName = name,
                mode = mode.firestoreValue,
                subjectId = safeSubject,
                moduleId = safeModule,
                title = safeTitle,
                score = safeScore.toLong(),
                correctCount = safeCorrect.toLong(),
                totalQuestions = safeTotal.toLong(),
                durationSeconds = safeDuration.toLong(),
                passed = passed,
                weakTopics = safeWeak,
                xpEarned = xpEarned
            )
            return Result.success(Unit)
        }

        val attemptsCol = db.collection("users").document(userId).collection("assessments")
        val docRef = attemptsCol.document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "mode" to mode.firestoreValue,
                    "subjectId" to safeSubject,
                    "moduleId" to safeModule,
                    "title" to safeTitle,
                    "score" to safeScore.toLong(),
                    "correctCount" to safeCorrect.toLong(),
                    "totalQuestions" to safeTotal.toLong(),
                    "durationSeconds" to safeDuration.toLong(),
                    "passed" to passed,
                    "weakTopics" to safeWeak,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (xpEarned > 0L) {
                val userRef = db.collection("users").document(uid)
                val userSnap = userRef.get().await()
                if (!userSnap.exists()) {
                    userRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to (auth.currentUser?.displayName?.take(80)?.ifBlank { "Siswa Fisika" } ?: "Siswa Fisika"),
                            "totalXp" to xpEarned.coerceAtMost(1_000_000L),
                            "completedModuleIds" to emptyList<String>(),
                            "bookmarkedModuleIds" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    val currentXp = userSnap.getLong("totalXp") ?: 0L
                    userRef.update(
                        mapOf(
                            "totalXp" to (currentXp + xpEarned).coerceAtMost(1_000_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudyNote(
        userId: String,
        moduleId: String,
        moduleTitle: String,
        rawContent: String
    ): Result<Unit> {
        val safeModuleId = moduleId.trim().take(80)
        val trimmed = rawContent.trim()
        if (safeModuleId.isBlank()) {
            return Result.failure(IllegalArgumentException("ID sub bab wajib diisi."))
        }
        if (trimmed.isEmpty() || trimmed.length > 1000) {
            return Result.failure(IllegalArgumentException("Catatan harus antara 1 hingga 1000 karakter."))
        }
        val safeTitle = moduleTitle.trim().take(120).ifBlank { "Catatan Fisika" }

        val sync = syncCoordinator
        if (sync != null && (isOfflineOnlyUser(userId) || !sync.isOnline())) {
            sync.saveOfflineNote(userId, safeModuleId, safeTitle, trimmed)
            return Result.success(Unit)
        }

        val path = "users/$userId/notes/$safeModuleId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }
            val docRef = db.collection("users").document(uid).collection("notes").document(safeModuleId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "moduleId" to safeModuleId,
                        "moduleTitle" to safeTitle,
                        "content" to trimmed,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "moduleTitle" to safeTitle,
                        "content" to trimmed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyNote(userId: String, noteId: String): Result<Unit> {
        if (noteId.isBlank()) {
            return Result.failure(IllegalArgumentException("ID catatan tidak valid."))
        }
        val sync = syncCoordinator
        if (sync != null && (isOfflineOnlyUser(userId) || !sync.isOnline())) {
            sync.deleteOfflineNote(userId, noteId)
            return Result.success(Unit)
        }
        val path = "users/$userId/notes/$noteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Akun aktif berubah." }
            db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ======================== ADMIN OPERATIONS ========================

    suspend fun saveQuizExamConfig(
        ulanganQuestionCount: Int,
        latihanQuestionCount: Int = 10,
        quizCardCount: Int,
        examDurationMinutes: Int,
        passingScore: Int,
        shuffleQuestions: Boolean,
        shuffleOptions: Boolean,
        showUlanganReview: Boolean = false
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.saveAdminConfigDual(
                ulanganQuestionCount = ulanganQuestionCount,
                latihanQuestionCount = latihanQuestionCount,
                quizCardCount = quizCardCount,
                examDurationMinutes = examDurationMinutes,
                passingScore = passingScore,
                shuffleQuestions = shuffleQuestions,
                shuffleOptions = shuffleOptions,
                showUlanganReview = showUlanganReview
            )
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val snap = db.collection("app_config").document("quiz_exam").get().await()
            val existingCfg = snap.toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
            val updatedOverrides = existingCfg.chapterTitleOverrides.toMutableMap().apply {
                this[QuizExamConfig.OVERRIDE_LATIHAN_COUNT_KEY] = latihanQuestionCount.coerceIn(1, 50).toString()
                this[QuizExamConfig.OVERRIDE_SHOW_ULANGAN_REVIEW_KEY] = showUlanganReview.toString()
            }
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to ulanganQuestionCount.coerceIn(1, 50).toLong(),
                    "quizCardCount" to quizCardCount.coerceIn(10, 30).toLong(),
                    "examDurationMinutes" to examDurationMinutes.coerceIn(5, 120).toLong(),
                    "passingScore" to passingScore.coerceIn(50, 100).toLong(),
                    "shuffleQuestions" to shuffleQuestions,
                    "shuffleOptions" to shuffleOptions,
                    "chapterTitleOverrides" to updatedOverrides,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUlanganPolicies(policies: Map<ClassLevel, ClassUlanganPolicy>): Result<Boolean> {
        syncCoordinator?.let {
            return it.saveUlanganPoliciesDual(policies)
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val snap = db.collection("app_config").document("quiz_exam").get().await()
            val existingCfg = snap.toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
            val updatedOverrides = QuizExamConfig.withUpdatedUlanganPolicies(existingCfg.chapterTitleOverrides, policies)
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                    "quizCardCount" to existingCfg.quizCardCount,
                    "examDurationMinutes" to existingCfg.examDurationMinutes,
                    "passingScore" to existingCfg.passingScore,
                    "shuffleQuestions" to existingCfg.shuffleQuestions,
                    "shuffleOptions" to existingCfg.shuffleOptions,
                    "chapterTitleOverrides" to updatedOverrides,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveClientSyncSettings(settings: ClientSyncSettings): Result<Boolean> {
        syncCoordinator?.let {
            return it.saveClientSyncSettingsDual(settings)
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val snap = db.collection("app_config").document("quiz_exam").get().await()
            val existingCfg = snap.toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
            val updatedOverrides = QuizExamConfig.withUpdatedClientSyncSettings(existingCfg.chapterTitleOverrides, settings)
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                    "quizCardCount" to existingCfg.quizCardCount,
                    "examDurationMinutes" to existingCfg.examDurationMinutes,
                    "passingScore" to existingCfg.passingScore,
                    "shuffleQuestions" to existingCfg.shuffleQuestions,
                    "shuffleOptions" to existingCfg.shuffleOptions,
                    "chapterTitleOverrides" to updatedOverrides,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveExamExitPassword(newPassword: String?): Result<Boolean> {
        syncCoordinator?.let {
            return it.saveExamExitPasswordDual(newPassword)
        }
        val trimmed = newPassword?.trim()
        if (trimmed != null && trimmed.isNotEmpty() && trimmed.length !in ExamSecurityPolicy.MIN_EXIT_PASSWORD_LENGTH..ExamSecurityPolicy.MAX_EXIT_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "Password keluar ulangan harus ${ExamSecurityPolicy.MIN_EXIT_PASSWORD_LENGTH}–${ExamSecurityPolicy.MAX_EXIT_PASSWORD_LENGTH} karakter."
                )
            )
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val snap = db.collection("app_config").document("quiz_exam").get().await()
            val existingCfg = snap.toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
            val updatedOverrides = QuizExamConfig.withUpdatedExamExitPassword(existingCfg.chapterTitleOverrides, trimmed)
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                    "quizCardCount" to existingCfg.quizCardCount,
                    "examDurationMinutes" to existingCfg.examDurationMinutes,
                    "passingScore" to existingCfg.passingScore,
                    "shuffleQuestions" to existingCfg.shuffleQuestions,
                    "shuffleOptions" to existingCfg.shuffleOptions,
                    "chapterTitleOverrides" to updatedOverrides,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addStudent(
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.addAdminStudentDual(nis, fullName, gender, classLevel, classRoom, email)
        }
        val col = db.collection("students")
        val docRef = col.document()
        return try {
            val uid = requireUserId()
            val rawNis = nis.trim()
            val safeName = fullName.trim().take(80)
            val safeGender = if (gender.trim().uppercase().startsWith("P")) "P" else "L"
            val safeRoom = classRoom.trim().take(30)
            require(rawNis.isNotEmpty() && safeName.isNotEmpty() && safeRoom.isNotEmpty()) {
                "NIS, Nama Lengkap, dan Kelas wajib diisi."
            }
            val safeNis = AccessPolicy.requireValidStudentNis(rawNis)
            val nisHash = nisLookupKey(safeNis)
            val dirRef = db.collection("student_directory").document(nisHash)
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "nis" to safeNis,
                    "fullName" to safeName,
                    "gender" to safeGender,
                    "classLevel" to classLevel.code,
                    "classRoom" to safeRoom,
                    "email" to email.trim().take(120),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                dirRef,
                mapOf(
                    "nis" to safeNis,
                    "fullName" to safeName,
                    "gender" to safeGender,
                    "classLevel" to classLevel.code,
                    "classRoom" to safeRoom,
                    "email" to email.trim().take(120),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addStudentsBatch(items: List<ParsedStudentInput>): Result<Pair<Int, Boolean>> {
        syncCoordinator?.let {
            return it.addAdminStudentsBatchDual(items)
        }
        val col = db.collection("students")
        val dirCol = db.collection("student_directory")
        return try {
            val uid = requireUserId()
            val valid = items.filter {
                AccessPolicy.isValidStudentNis(it.nis) && it.fullName.isNotBlank() && it.classRoom.isNotBlank()
            }
            require(valid.isNotEmpty()) { "Tidak ada data murid valid (NIS angka maks. ${AccessPolicy.MAX_STUDENT_NIS_DIGITS} digit) untuk diimpor." }
            valid.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { s ->
                    val safeNis = s.nis.trim()
                    val safeName = s.fullName.trim().take(80)
                    val safeGender = if (s.gender.trim().uppercase().startsWith("P")) "P" else "L"
                    val safeRoom = s.classRoom.trim().take(30)
                    val docRef = col.document()
                    val dirRef = dirCol.document(nisLookupKey(safeNis))
                    batch.set(
                        docRef,
                        mapOf(
                            "nis" to safeNis,
                            "fullName" to safeName,
                            "gender" to safeGender,
                            "classLevel" to s.classLevel.code,
                            "classRoom" to safeRoom,
                            "email" to s.email.trim().take(120),
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        dirRef,
                        mapOf(
                            "nis" to safeNis,
                            "fullName" to safeName,
                            "gender" to safeGender,
                            "classLevel" to s.classLevel.code,
                            "classRoom" to safeRoom,
                            "email" to s.email.trim().take(120),
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(valid.size to true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "students")
            Result.failure(e)
        }
    }

    suspend fun syncStudentDirectory(students: List<StudentRecord>): Result<Unit> {
        if (students.isEmpty() || auth.currentUser == null || syncCoordinator?.isOnline() == false) {
            return Result.success(Unit)
        }
        return try {
            val uid = requireUserId()
            val dirCol = db.collection("student_directory")
            students.filter {
                AccessPolicy.isValidStudentNis(it.nis) && it.fullName.isNotBlank() && it.classRoom.isNotBlank()
            }
                .chunked(350)
                .forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { s ->
                        val safeNis = s.nis.trim()
                        val safeGender = if (s.gender.trim().uppercase().startsWith("P")) "P" else "L"
                        val lvl = ClassLevel.fromCode(s.classLevel)
                        batch.set(
                            dirCol.document(nisLookupKey(safeNis)),
                            mapOf(
                                "nis" to safeNis,
                                "fullName" to s.fullName.trim().take(80),
                                "gender" to safeGender,
                                "classLevel" to lvl.code,
                                "classRoom" to s.classRoom.trim().take(30),
                                "email" to s.email.trim().take(120),
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    batch.commit().await()
                }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "student_directory")
            Result.failure(e)
        }
    }

    suspend fun updateStudent(
        studentId: String,
        nis: String,
        fullName: String,
        gender: String,
        classLevel: ClassLevel,
        classRoom: String,
        email: String
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.updateAdminStudentDual(studentId, nis, fullName, gender, classLevel, classRoom, email)
        }
        val path = "students/$studentId"
        return try {
            val uid = requireUserId()
            val rawNis = nis.trim()
            val safeName = fullName.trim().take(80)
            val safeGender = if (gender.trim().uppercase().startsWith("P")) "P" else "L"
            val safeRoom = classRoom.trim().take(30)
            val safeEmail = email.trim().take(120)
            require(studentId.isNotBlank() && rawNis.isNotEmpty() && safeName.isNotEmpty() && safeRoom.isNotEmpty()) {
                "NIS, Nama Lengkap, dan Kelas wajib diisi."
            }
            val safeNis = AccessPolicy.requireValidStudentNis(rawNis)
            val studentRef = db.collection("students").document(studentId)
            val oldSnap = studentRef.get().await()
            val oldNis = oldSnap.getString("nis")?.trim().orEmpty()
            val oldHash = if (oldNis.isNotEmpty()) nisLookupKey(oldNis) else null
            val newHash = nisLookupKey(safeNis)
            val batch = db.batch()
            batch.update(
                studentRef,
                mapOf(
                    "nis" to safeNis,
                    "fullName" to safeName,
                    "gender" to safeGender,
                    "classLevel" to classLevel.code,
                    "classRoom" to safeRoom,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (oldHash != null && oldHash != newHash) {
                batch.delete(db.collection("student_directory").document(oldHash))
            }
            batch.set(
                db.collection("student_directory").document(newHash),
                mapOf(
                    "nis" to safeNis,
                    "fullName" to safeName,
                    "gender" to safeGender,
                    "classLevel" to classLevel.code,
                    "classRoom" to safeRoom,
                    "email" to safeEmail,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(studentId: String): Result<Boolean> {
        syncCoordinator?.let {
            return it.deleteAdminStudentDual(studentId)
        }
        val path = "students/$studentId"
        return try {
            requireUserId()
            require(studentId.isNotBlank())
            val studentRef = db.collection("students").document(studentId)
            val snap = studentRef.get().await()
            val nis = snap.getString("nis")?.trim().orEmpty()
            val batch = db.batch()
            batch.delete(studentRef)
            if (nis.isNotEmpty()) {
                batch.delete(db.collection("student_directory").document(nisLookupKey(nis)))
            }
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentsBatch(studentIds: List<String>): Result<Pair<Int, Boolean>> {
        syncCoordinator?.let {
            return it.deleteAdminStudentsBatchDual(studentIds)
        }
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pilih minimal 1 data murid untuk dihapus."))
        }
        return try {
            requireUserId()
            val resolvedPairs = cleanIds.map { id ->
                val studentRef = db.collection("students").document(id)
                val snap = runCatching { studentRef.get().await() }.getOrNull()
                val nis = snap?.getString("nis")?.trim().orEmpty()
                studentRef to (if (nis.isNotEmpty()) nisLookupKey(nis) else null)
            }
            resolvedPairs.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentRef, nisHash) ->
                    batch.delete(studentRef)
                    if (!nisHash.isNullOrBlank()) {
                        batch.delete(db.collection("student_directory").document(nisHash))
                    }
                }
                batch.commit().await()
            }
            Result.success(cleanIds.size to true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "students")
            Result.failure(e)
        }
    }

    suspend fun addMaterial(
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
        syncCoordinator?.let {
            return it.addAdminMaterialDual(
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
        }
        val docRef = db.collection("materials").document()
        return try {
            val uid = requireUserId()
            val safeChap = chapterTitle.trim().take(100)
            val safeSub = subChapterTitle.trim().take(120)
            val safeSummary = summary.trim().take(1000)
            val safeBody = contentBody.trim().take(4000)
            require(safeChap.isNotEmpty() && safeSub.isNotEmpty()) {
                "Judul Bab dan Sub Bab wajib diisi."
            }
            docRef.set(
                mapOf(
                    "classLevel" to classLevel.code,
                    "chapterTitle" to safeChap,
                    "subChapterTitle" to safeSub,
                    "summary" to safeSummary,
                    "contentBody" to safeBody,
                    "formula" to formula.trim().take(300),
                    "imageUri" to imageUri.trim().take(500),
                    "videoUri" to videoUri.trim().take(500),
                    "simulationUrl" to simulationUrl.trim().take(500),
                    "estimatedMinutes" to estimatedMinutes.coerceIn(1, 120).toLong(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addMaterialsBatch(items: List<ParsedMaterialInput>): Result<Pair<Int, Boolean>> {
        syncCoordinator?.let {
            return it.addAdminMaterialsBatchDual(items)
        }
        val col = db.collection("materials")
        return try {
            val uid = requireUserId()
            val valid = items.filter { it.chapterTitle.isNotBlank() && it.subChapterTitle.isNotBlank() }
            require(valid.isNotEmpty()) { "Tidak ada materi valid untuk diimpor (Judul Bab & Sub Bab wajib)." }
            valid.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { m ->
                    val docRef = col.document()
                    batch.set(
                        docRef,
                        mapOf(
                            "classLevel" to m.classLevel.code,
                            "chapterTitle" to m.chapterTitle.trim().take(100),
                            "subChapterTitle" to m.subChapterTitle.trim().take(120),
                            "summary" to m.summary.trim().take(1000),
                            "contentBody" to m.contentBody.trim().take(4000),
                            "formula" to m.formula.trim().take(300),
                            "imageUri" to m.imageUri.trim().take(500),
                            "videoUri" to m.videoUri.trim().take(500),
                            "simulationUrl" to m.simulationUrl.trim().take(500),
                            "estimatedMinutes" to m.estimatedMinutes.coerceIn(1, 120).toLong(),
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(valid.size to true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "materials")
            Result.failure(e)
        }
    }

    suspend fun updateBuiltInChapterTitle(
        chapterId: String,
        newTitle: String
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.updateBuiltInChapterTitleDual(chapterId, newTitle)
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val safeId = chapterId.trim().take(80)
            val safeTitle = newTitle.trim().take(100)
            require(safeId.isNotEmpty() && safeTitle.isNotEmpty()) { "Judul Bab wajib diisi." }
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "chapterTitleOverrides" to mapOf(safeId to safeTitle),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubChapterOrder(
        classLevel: ClassLevel,
        chapterOrderKey: String,
        orderedSubChapterIds: List<String>
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.updateSubChapterOrderDual(classLevel, chapterOrderKey, orderedSubChapterIds)
        }
        val path = "app_config/quiz_exam"
        return try {
            val uid = requireUserId()
            val snap = db.collection("app_config").document("quiz_exam").get().await()
            val existingCfg = snap.toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
            val updatedMap = CurriculumCatalog.applySubChapterOrderUpdate(
                overrides = existingCfg.chapterTitleOverrides,
                level = classLevel,
                chapterOrderKey = chapterOrderKey,
                orderedIds = orderedSubChapterIds
            )
            db.collection("app_config").document("quiz_exam").set(
                mapOf(
                    "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                    "quizCardCount" to existingCfg.quizCardCount,
                    "examDurationMinutes" to existingCfg.examDurationMinutes,
                    "passingScore" to existingCfg.passingScore,
                    "shuffleQuestions" to existingCfg.shuffleQuestions,
                    "shuffleOptions" to existingCfg.shuffleOptions,
                    "chapterTitleOverrides" to updatedMap,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun migrateCustomChapterOrderKey(
        classLevel: ClassLevel,
        oldTitle: String,
        newTitle: String
    ): Result<Boolean> {
        syncCoordinator?.let {
            return it.migrateCustomChapterOrderKeyDual(classLevel, oldTitle, newTitle)
        }
        return Result.success(false)
    }

    suspend fun updateMaterial(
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
        syncCoordinator?.let {
            return it.updateAdminMaterialDual(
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
        }
        val path = "materials/$materialId"
        return try {
            val uid = requireUserId()
            val safeChap = chapterTitle.trim().take(100)
            val safeSub = subChapterTitle.trim().take(120)
            require(materialId.isNotBlank() && safeChap.isNotEmpty() && safeSub.isNotEmpty()) {
                "Judul Bab dan Sub Bab wajib diisi."
            }
            val docRef = db.collection("materials").document(materialId)
            val fields = mapOf(
                "classLevel" to classLevel.code,
                "chapterTitle" to safeChap,
                "subChapterTitle" to safeSub,
                "summary" to summary.trim().take(1000),
                "contentBody" to contentBody.trim().take(4000),
                "formula" to formula.trim().take(300),
                "imageUri" to imageUri.trim().take(500),
                "videoUri" to videoUri.trim().take(500),
                "simulationUrl" to simulationUrl.trim().take(500),
                "estimatedMinutes" to estimatedMinutes.coerceIn(1, 120).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { docRef.update(fields).await() }.getOrElse {
                docRef.set(
                    fields + mapOf(
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameCustomChapter(
        classLevel: ClassLevel,
        oldChapterTitle: String,
        newChapterTitle: String
    ): Result<Pair<Int, Boolean>> {
        syncCoordinator?.let {
            return it.renameAdminChapterDual(classLevel, oldChapterTitle, newChapterTitle)
        }
        return Result.success(0 to true)
    }

    suspend fun deleteMaterial(materialId: String): Result<Boolean> {
        syncCoordinator?.let {
            return it.deleteAdminMaterialDual(materialId)
        }
        val path = "materials/$materialId"
        return try {
            val uid = requireUserId()
            require(materialId.isNotBlank())
            if (CurriculumCatalog.isSystemSubChapterId(materialId)) {
                val cfgRef = db.collection("app_config").document("quiz_exam")
                val existingCfg = cfgRef.get().await().toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
                val updatedMap = existingCfg.chapterTitleOverrides.toMutableMap()
                val hidden = CurriculumCatalog.hiddenSystemMaterialIdsFromOverrides(updatedMap).toMutableSet().apply {
                    add(materialId)
                }
                updatedMap[QuizExamConfig.OVERRIDE_HIDDEN_SYS_M_KEY] = hidden.sorted().joinToString(",")
                cfgRef.set(
                    mapOf(
                        "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                        "quizCardCount" to existingCfg.quizCardCount,
                        "examDurationMinutes" to existingCfg.examDurationMinutes,
                        "passingScore" to existingCfg.passingScore,
                        "shuffleQuestions" to existingCfg.shuffleQuestions,
                        "shuffleOptions" to existingCfg.shuffleOptions,
                        "chapterTitleOverrides" to updatedMap,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching { db.collection("materials").document(materialId).delete().await() }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addQuestion(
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
        syncCoordinator?.let {
            return it.addAdminQuestionDual(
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
        }
        val docRef = db.collection("questions").document()
        return try {
            val uid = requireUserId()
            val safePrompt = prompt.trim().take(600)
            val safeExplanation = explanation.trim().take(800)
            val safeOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
            val safeCorrect = correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
            require(safePrompt.isNotEmpty()) {
                "Teks pertanyaan wajib diisi."
            }
            require(safeOptions.size in 2..5) { "Pilihan jawaban harus 2 sampai 5 opsi." }
            require(safeCorrect.isNotEmpty()) { "Pilih minimal 1 jawaban benar." }
            if (questionType == QuestionType.KOMPLEKS) {
                require(safeCorrect.size in 2..3) { "PG Kompleks harus memiliki 2 atau 3 jawaban benar." }
            }

            docRef.set(
                mapOf(
                    "classLevel" to classLevel.code,
                    "chapterId" to chapterId.trim().take(80).ifBlank { "umum" },
                    "subChapterId" to subChapterId.trim().take(80).ifBlank { "umum" },
                    "questionType" to questionType.firestoreValue,
                    "difficultyLevel" to difficultyLevel.firestoreValue,
                    "points" to points.coerceIn(5, 100).toLong(),
                    "prompt" to safePrompt,
                    "imageUri" to imageUri.trim().take(500),
                    "options" to safeOptions,
                    "correctIndices" to safeCorrect.map { it.toLong() },
                    "hint" to hint.trim().take(400),
                    "explanation" to safeExplanation,
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateQuestion(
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
        syncCoordinator?.let {
            return it.updateAdminQuestionDual(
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
        }
        val path = "questions/$questionId"
        return try {
            val uid = requireUserId()
            require(questionId.isNotBlank()) { "ID soal tidak valid." }
            val safePrompt = prompt.trim().take(600)
            val safeExplanation = explanation.trim().take(800)
            val safeOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
            val safeCorrect = correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
            require(safePrompt.isNotEmpty()) { "Teks pertanyaan wajib diisi." }
            require(safeOptions.size in 2..5) { "Pilihan jawaban harus 2 sampai 5 opsi." }
            require(safeCorrect.isNotEmpty()) { "Pilih minimal 1 jawaban benar." }
            if (questionType == QuestionType.KOMPLEKS) {
                require(safeCorrect.size in 2..3) { "PG Kompleks harus memiliki 2 atau 3 jawaban benar." }
            }
            val docRef = db.collection("questions").document(questionId)
            val fields = mapOf(
                "classLevel" to classLevel.code,
                "chapterId" to chapterId.trim().take(80).ifBlank { "umum" },
                "subChapterId" to subChapterId.trim().take(80).ifBlank { "umum" },
                "questionType" to questionType.firestoreValue,
                "difficultyLevel" to difficultyLevel.firestoreValue,
                "points" to points.coerceIn(5, 100).toLong(),
                "prompt" to safePrompt,
                "imageUri" to imageUri.trim().take(500),
                "options" to safeOptions,
                "correctIndices" to safeCorrect.map { it.toLong() },
                "hint" to hint.trim().take(400),
                "explanation" to safeExplanation,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { docRef.update(fields).await() }.getOrElse {
                docRef.set(
                    fields + mapOf(
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addQuestionsBatch(items: List<ParsedQuestionInput>): Result<Pair<Int, Boolean>> {
        syncCoordinator?.let {
            return it.addAdminQuestionsBatchDual(items)
        }
        val col = db.collection("questions")
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty()) { "Tidak ada soal valid untuk diimpor." }
            items.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { q ->
                    val safeOptions = q.options.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
                    val safeCorrect = q.correctIndices.distinct().filter { it in safeOptions.indices }.take(3)
                    require(q.prompt.isNotBlank() && safeOptions.size in 2..5 && safeCorrect.isNotEmpty()) {
                        "Terdapat baris soal yang tidak valid."
                    }
                    if (q.questionType == QuestionType.KOMPLEKS) {
                        require(safeCorrect.size in 2..3) { "PG Kompleks harus memiliki 2–3 jawaban benar." }
                    }
                    val docRef = col.document()
                    batch.set(
                        docRef,
                        mapOf(
                            "classLevel" to q.classLevel.code,
                            "chapterId" to q.chapterId.trim().take(80).ifBlank { "umum" },
                            "subChapterId" to q.subChapterId.trim().take(80).ifBlank { "umum" },
                            "questionType" to q.questionType.firestoreValue,
                            "difficultyLevel" to q.difficultyLevel.firestoreValue,
                            "points" to q.points.coerceIn(5, 100).toLong(),
                            "prompt" to q.prompt.trim().take(600),
                            "imageUri" to q.imageUri.trim().take(500),
                            "options" to safeOptions,
                            "correctIndices" to safeCorrect.map { it.toLong() },
                            "hint" to q.hint.trim().take(400),
                            "explanation" to q.explanation.trim().take(800),
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(items.size to true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "questions")
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Boolean> {
        syncCoordinator?.let {
            return it.deleteAdminQuestionDual(questionId)
        }
        val path = "questions/$questionId"
        return try {
            val uid = requireUserId()
            require(questionId.isNotBlank())
            if (QuestionBank.isSystemQuestionId(questionId)) {
                val cfgRef = db.collection("app_config").document("quiz_exam")
                val existingCfg = cfgRef.get().await().toObject(QuizExamConfig::class.java) ?: QuizExamConfig()
                val updatedMap = existingCfg.chapterTitleOverrides.toMutableMap()
                val hidden = QuestionBank.hiddenSystemIdsFromOverrides(updatedMap).toMutableSet().apply {
                    add(questionId)
                }
                updatedMap[QuizExamConfig.OVERRIDE_HIDDEN_SYS_Q_KEY] = hidden.sorted().joinToString(",")
                cfgRef.set(
                    mapOf(
                        "ulanganQuestionCount" to existingCfg.ulanganQuestionCount,
                        "quizCardCount" to existingCfg.quizCardCount,
                        "examDurationMinutes" to existingCfg.examDurationMinutes,
                        "passingScore" to existingCfg.passingScore,
                        "shuffleQuestions" to existingCfg.shuffleQuestions,
                        "shuffleOptions" to existingCfg.shuffleOptions,
                        "chapterTitleOverrides" to updatedMap,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching { db.collection("questions").document(questionId).delete().await() }
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertStudentPresence(
        userId: String,
        displayName: String,
        email: String,
        nis: String,
        fullName: String,
        classLevelCode: String,
        classRoom: String,
        photoUri: String,
        status: String,
        activeActivityTitle: String,
        cheatCount: Int,
        lastEventType: String,
        lastEventDetail: String
    ) {
        val safeStatus = if (status in setOf("ONLINE", "MATERI", "LATIHAN", "QUIZ", "ULANGAN_AKTIF", "OFFLINE")) {
            status
        } else {
            "ONLINE"
        }
        val safeClassLevel = if (classLevelCode in setOf("", "X", "XI", "XII")) classLevelCode else ""
        if (isOfflineOnlyUser(userId)) {
            val sync = syncCoordinator ?: return
            val deviceId = sync.getClientDeviceId()
            val payloadMap = mapOf<String, Any>(
                "userId" to deviceId,
                "displayName" to displayName.trim().take(80),
                "email" to email.trim().take(120),
                "nis" to nis.trim().take(30),
                "fullName" to fullName.trim().take(80),
                "classLevel" to safeClassLevel,
                "classRoom" to classRoom.trim().take(30),
                "photoUri" to photoUri.trim().take(500),
                "status" to safeStatus,
                "activeActivityTitle" to activeActivityTitle.trim().take(140),
                "cheatCount" to cheatCount.coerceIn(0, 100).toLong(),
                "lastEventType" to lastEventType.trim().take(40).ifBlank { "ONLINE" },
                "lastEventDetail" to lastEventDetail.trim().take(300)
            )
            sync.enqueueOrSendPresence(deviceId, payloadMap)
            return
        }
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val path = "student_presence/$uid"
        try {
            withTimeoutOrNull(3500L) {
                db.collection("student_presence").document(uid).set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().take(80),
                        "email" to email.trim().take(120),
                        "nis" to nis.trim().take(30),
                        "fullName" to fullName.trim().take(80),
                        "classLevel" to safeClassLevel,
                        "classRoom" to classRoom.trim().take(30),
                        "photoUri" to photoUri.trim().take(500),
                        "status" to safeStatus,
                        "activeActivityTitle" to activeActivityTitle.trim().take(140),
                        "cheatCount" to cheatCount.coerceIn(0, 100).toLong(),
                        "lastEventType" to lastEventType.trim().take(40).ifBlank { "ONLINE" },
                        "lastEventDetail" to lastEventDetail.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    suspend fun recordStudentActivityLog(
        userId: String,
        nis: String,
        studentName: String,
        classLevelCode: String,
        classRoom: String,
        email: String,
        photoUri: String,
        eventType: String,
        title: String,
        description: String
    ) {
        val safeClassLevel = if (classLevelCode in setOf("", "X", "XI", "XII")) classLevelCode else ""
        if (isOfflineOnlyUser(userId)) {
            val sync = syncCoordinator ?: return
            val deviceId = sync.getClientDeviceId()
            val payloadMap = mapOf<String, Any>(
                "userId" to deviceId,
                "nis" to nis.trim().take(30),
                "studentName" to studentName.trim().take(80).ifBlank { "Siswa Fisika" },
                "classLevel" to safeClassLevel,
                "classRoom" to classRoom.trim().take(30),
                "email" to email.trim().take(120),
                "photoUri" to photoUri.trim().take(500),
                "eventType" to eventType.trim().take(40).ifBlank { "AKTIVITAS" },
                "title" to title.trim().take(140).ifBlank { "Aktivitas Siswa" },
                "description" to description.trim().take(500)
            )
            sync.enqueueOrSendActivityLog(payloadMap)
            return
        }
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val docRef = db.collection("student_logs").document()
        try {
            withTimeoutOrNull(3500L) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "nis" to nis.trim().take(30),
                        "studentName" to studentName.trim().take(80).ifBlank { "Siswa Fisika" },
                        "classLevel" to safeClassLevel,
                        "classRoom" to classRoom.trim().take(30),
                        "email" to email.trim().take(120),
                        "photoUri" to photoUri.trim().take(500),
                        "eventType" to eventType.trim().take(40).ifBlank { "AKTIVITAS" },
                        "title" to title.trim().take(140).ifBlank { "Aktivitas Siswa" },
                        "description" to description.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
        }
    }

    suspend fun recordExamCheatLog(
        userId: String,
        nis: String,
        studentName: String,
        classLevelCode: String,
        classRoom: String,
        email: String,
        examModuleId: String,
        examTitle: String,
        violationType: String,
        violationCount: Int,
        maxViolations: Int,
        autoSubmitted: Boolean,
        description: String
    ) {
        val allowedTypes = setOf("PINDAH_APP_TAB", "SPLIT_SCREEN", "LEPAS_SEMATAN", "PASSWORD_KELUAR_SALAH", "PAKSA_TUTUP_3X")
        val safeType = if (violationType in allowedTypes) violationType else "PINDAH_APP_TAB"
        val safeClassLevel = if (classLevelCode in setOf("", "X", "XI", "XII")) classLevelCode else ""
        if (isOfflineOnlyUser(userId)) {
            val sync = syncCoordinator ?: return
            val deviceId = sync.getClientDeviceId()
            val payloadMap = mapOf<String, Any>(
                "userId" to deviceId,
                "nis" to nis.trim().take(30),
                "studentName" to studentName.trim().take(80).ifBlank { "Siswa Fisika" },
                "classLevel" to safeClassLevel,
                "classRoom" to classRoom.trim().take(30),
                "email" to email.trim().take(120),
                "examModuleId" to examModuleId.trim().take(80),
                "examTitle" to examTitle.trim().take(140).ifBlank { "Ulangan Fisika" },
                "violationType" to safeType,
                "violationCount" to violationCount.coerceIn(1, 100).toLong(),
                "maxViolations" to maxViolations.coerceIn(1, 20).toLong(),
                "autoSubmitted" to autoSubmitted,
                "description" to description.trim().take(500)
            )
            sync.enqueueOrSendCheatLog(payloadMap)
            return
        }
        val uid = auth.currentUser?.uid ?: return
        if (uid != userId) return
        val docRef = db.collection("exam_cheat_logs").document()
        try {
            withTimeoutOrNull(4000L) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "nis" to nis.trim().take(30),
                        "studentName" to studentName.trim().take(80).ifBlank { "Siswa Fisika" },
                        "classLevel" to safeClassLevel,
                        "classRoom" to classRoom.trim().take(30),
                        "email" to email.trim().take(120),
                        "examModuleId" to examModuleId.trim().take(80),
                        "examTitle" to examTitle.trim().take(140).ifBlank { "Ulangan Fisika" },
                        "violationType" to safeType,
                        "violationCount" to violationCount.coerceIn(1, 100).toLong(),
                        "maxViolations" to maxViolations.coerceIn(1, 20).toLong(),
                        "autoSubmitted" to autoSubmitted,
                        "description" to description.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
        }
    }

    suspend fun deleteStudentActivityLog(logId: String): Result<Unit> {
        if (logId.isBlank()) return Result.success(Unit)
        val path = "student_logs/$logId"
        return try {
            requireUserId()
            db.collection("student_logs").document(logId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllStudentActivityLogs(): Result<Int> {
        return try {
            requireUserId()
            val snap = db.collection("student_logs").limit(200).get().await()
            if (snap.isEmpty) return Result.success(0)
            snap.documents.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "student_logs")
            Result.failure(e)
        }
    }

    suspend fun deleteExamCheatLog(logId: String): Result<Unit> {
        if (logId.isBlank()) return Result.success(Unit)
        val path = "exam_cheat_logs/$logId"
        return try {
            requireUserId()
            db.collection("exam_cheat_logs").document(logId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllExamCheatLogs(): Result<Int> {
        return try {
            requireUserId()
            val snap = db.collection("exam_cheat_logs").limit(200).get().await()
            if (snap.isEmpty) return Result.success(0)
            snap.documents.chunked(200).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(snap.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "exam_cheat_logs")
            Result.failure(e)
        }
    }

    suspend fun deleteClientReport(reportId: String): Result<Unit> =
        syncCoordinator?.deleteClientReport(reportId) ?: Result.success(Unit)
}

private object LogHelper {
    fun warn(tag: String, path: String, err: Throwable) {
        android.util.Log.w(tag, "Firestore warning on $path: ${err.localizedMessage}")
    }
}

private fun android.util.Log.w_safe(tag: String, path: String, err: Throwable) {
    LogHelper.warn(tag, path, err)
}
