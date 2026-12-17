package com.example.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StudentAccessMode(val firestoreValue: String, val label: String) {
    TAMU("TAMU", "Tamu"),
    SISWA_AKTIF("SISWA_AKTIF", "Siswa Aktif");

    companion object {
        fun fromString(raw: String?): StudentAccessMode =
            entries.firstOrNull { it.firestoreValue.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: TAMU
    }
}

data class StudentSession(
    val role: StudentAccessMode = StudentAccessMode.TAMU,
    val nis: String = "",
    val nisHash: String = "",
    val fullName: String = "",
    val gender: String = "",
    val classLevel: ClassLevel = ClassLevel.X,
    val classRoom: String = "",
    val email: String = "",
    val photoUri: String = ""
) {
    val isActiveStudent: Boolean
        get() = role == StudentAccessMode.SISWA_AKTIF && nis.isNotBlank()
}

enum class UlanganAvailabilityMode(val code: String, val label: String, val description: String) {
    OPEN("OPEN", "Terbuka Bebas", "Siswa sesuai target dapat mengerjakan kapan saja."),
    SCHEDULED("SCHEDULED", "Terjadwal", "Hanya terbuka sesuai rentang tanggal dan jam yang ditentukan."),
    CLOSED("CLOSED", "Ditutup", "Ulangan ditutup sementara oleh admin.");

    companion object {
        fun fromCode(raw: String?): UlanganAvailabilityMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class UlanganTargetMode(val code: String, val label: String, val description: String) {
    ALL_REGISTERED("ALL_REGISTERED", "Semua Siswa Terdaftar", "Seluruh siswa aktif (NIS terdaftar) pada jenjang kelas ini."),
    SPECIFIC_CLASSROOMS("SPECIFIC_CLASSROOMS", "Kelas Tertentu", "Hanya rombel/kelas tertentu (misal: X IPA 1)."),
    REMEDIAL_NIS("REMEDIAL_NIS", "Remidi Berdasarkan NIS", "Hanya siswa dengan NIS khusus peserta remidi.");

    companion object {
        fun fromCode(raw: String?): UlanganTargetMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: ALL_REGISTERED
    }
}

data class ClassUlanganPolicy(
    val classLevel: ClassLevel = ClassLevel.X,
    val availabilityMode: UlanganAvailabilityMode = UlanganAvailabilityMode.OPEN,
    val scheduleStartMillis: Long = 0L,
    val scheduleEndMillis: Long = 0L,
    val maxAttempts: Int = 0, // 0 = tak terbatas, 1..20 = batas per NIS & materi/bab
    val targetMode: UlanganTargetMode = UlanganTargetMode.ALL_REGISTERED,
    val targetClassRooms: List<String> = emptyList(),
    val remedialNisList: List<String> = emptyList()
) {
    fun normalized(): ClassUlanganPolicy = copy(
        maxAttempts = maxAttempts.coerceIn(0, 20),
        scheduleStartMillis = scheduleStartMillis.coerceAtLeast(0L),
        scheduleEndMillis = scheduleEndMillis.coerceAtLeast(0L),
        targetClassRooms = targetClassRooms.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        remedialNisList = remedialNisList.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    )

    fun isSameRuleAs(other: ClassUlanganPolicy): Boolean {
        val a = normalized()
        val b = other.normalized()
        return a.availabilityMode == b.availabilityMode &&
            a.scheduleStartMillis == b.scheduleStartMillis &&
            a.scheduleEndMillis == b.scheduleEndMillis &&
            a.maxAttempts == b.maxAttempts &&
            a.targetMode == b.targetMode &&
            a.targetClassRooms.map { it.uppercase() }.toSet() == b.targetClassRooms.map { it.uppercase() }.toSet() &&
            a.remedialNisList.map { it.uppercase() }.toSet() == b.remedialNisList.map { it.uppercase() }.toSet()
    }
}

object ClassUlanganPolicyCodec {
    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    fun encode(policy: ClassUlanganPolicy): String {
        val p = policy.normalized()
        val rooms = p.targetClassRooms.joinToString(",") { enc(it) }
        val nises = p.remedialNisList.joinToString(",") { enc(it) }
        return listOf(
            "mode=${p.availabilityMode.code}",
            "start=${p.scheduleStartMillis}",
            "end=${p.scheduleEndMillis}",
            "max=${p.maxAttempts}",
            "target=${p.targetMode.code}",
            "rooms=$rooms",
            "nis=$nises"
        ).joinToString("\n")
    }

    fun decode(classLevel: ClassLevel, raw: String?): ClassUlanganPolicy {
        if (raw.isNullOrBlank()) return ClassUlanganPolicy(classLevel = classLevel)
        val map = mutableMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val eq = line.indexOf('=')
            if (eq > 0) {
                map[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
            }
        }
        val rooms = map["rooms"]
            ?.split(',')
            ?.map { dec(it.trim()).trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            .orEmpty()
        val nises = map["nis"]
            ?.split(',')
            ?.map { dec(it.trim()).trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            .orEmpty()
        return ClassUlanganPolicy(
            classLevel = classLevel,
            availabilityMode = UlanganAvailabilityMode.fromCode(map["mode"]),
            scheduleStartMillis = map["start"]?.toLongOrNull() ?: 0L,
            scheduleEndMillis = map["end"]?.toLongOrNull() ?: 0L,
            maxAttempts = (map["max"]?.toIntOrNull() ?: 0).coerceIn(0, 20),
            targetMode = UlanganTargetMode.fromCode(map["target"]),
            targetClassRooms = rooms,
            remedialNisList = nises
        ).normalized()
    }
}

data class ClientSyncSettings(
    val enableOnlineSync: Boolean = true,
    val enableOfflineLocalSync: Boolean = true,
    val defaultLocalServerUrl: String = "",
    val driveBundleUrl: String = ""
) {
    fun normalized(): ClientSyncSettings = copy(
        defaultLocalServerUrl = defaultLocalServerUrl.trim().take(200),
        driveBundleUrl = driveBundleUrl.trim().take(400)
    )
}

object ClientSyncSettingsCodec {
    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    fun encode(settings: ClientSyncSettings): String {
        val clean = settings.normalized()
        return listOf(
            "online=${clean.enableOnlineSync}",
            "offline=${clean.enableOfflineLocalSync}",
            "url=${enc(clean.defaultLocalServerUrl)}",
            "drive=${enc(clean.driveBundleUrl)}"
        ).joinToString("\n")
    }

    fun decode(raw: String?): ClientSyncSettings {
        if (raw.isNullOrBlank()) return ClientSyncSettings()
        val map = mutableMapOf<String, String>()
        raw.lineSequence().forEach { line ->
            val eq = line.indexOf('=')
            if (eq > 0) {
                map[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
            }
        }
        return ClientSyncSettings(
            enableOnlineSync = map["online"]?.toBooleanStrictOrNull() ?: true,
            enableOfflineLocalSync = map["offline"]?.toBooleanStrictOrNull() ?: true,
            defaultLocalServerUrl = map["url"]?.let { dec(it) }.orEmpty(),
            driveBundleUrl = map["drive"]?.let { dec(it) }.orEmpty()
        ).normalized()
    }
}

data class UlanganAccessDecision(
    val isAllowed: Boolean,
    val badgeLabel: String,
    val reason: String? = null,
    val requiresNisLogin: Boolean = false,
    val attemptsUsed: Int = 0,
    val maxAttempts: Int = 0
)

object ExamSecurityPolicy {
    const val DEFAULT_EXIT_PASSWORD = "123456"
    const val MAX_FORCE_EXIT_VIOLATIONS = 3
    const val MIN_EXIT_PASSWORD_LENGTH = 4
    const val MAX_EXIT_PASSWORD_LENGTH = 32

    fun hashExitPassword(rawPassword: String): String {
        val trimmed = rawPassword.trim()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("exam_exit:$trimmed".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object AccessPolicy {
    const val MAX_STUDENT_NIS_DIGITS = 6
    private val BUILT_IN_FIRST_CHAPTER_IDS = setOf("x_bab1", "xi_bab1", "xii_bab1")

    fun sanitizeNisInput(raw: String): String =
        raw.filter { it.isDigit() }.take(MAX_STUDENT_NIS_DIGITS)

    fun isValidStudentNis(raw: String): Boolean {
        val clean = raw.trim()
        return clean.length in 1..MAX_STUDENT_NIS_DIGITS && clean.all { it.isDigit() }
    }

    fun requireValidStudentNis(raw: String): String {
        val clean = raw.trim()
        require(isValidStudentNis(clean)) {
            "NIS wajib berupa 1 sampai $MAX_STUDENT_NIS_DIGITS digit angka."
        }
        return clean
    }

    fun ulanganAttemptModuleId(packageKey: String, nis: String): String {
        val cleanKey = packageKey.trim().take(42)
        val cleanNis = sanitizeNisInput(nis)
        return if (cleanNis.isNotEmpty()) "$cleanKey|nis:$cleanNis" else cleanKey
    }

    fun nisAttemptMapKey(nis: String, packageKey: String): String =
        "${nis.trim().uppercase()}|${packageKey.trim()}"

    fun formatDateTimeId(millis: Long): String {
        if (millis <= 0L) return "Belum diatur"
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
        return fmt.format(Date(millis))
    }

    fun formatScheduleWindow(startMillis: Long, endMillis: Long): String = when {
        startMillis > 0L && endMillis > 0L -> "${formatDateTimeId(startMillis)} – ${formatDateTimeId(endMillis)}"
        startMillis > 0L -> "Mulai ${formatDateTimeId(startMillis)}"
        endMillis > 0L -> "Selesai ${formatDateTimeId(endMillis)}"
        else -> "Jadwal belum ditentukan"
    }

    fun isFirstChapterOfClass(
        subChapter: PhysicsSubChapter,
        allSubChapters: List<PhysicsSubChapter> = CurriculumCatalog.subChapters
    ): Boolean {
        if (subChapter.chapterId in BUILT_IN_FIRST_CHAPTER_IDS) return true
        val normalizedChap = subChapter.chapterTitle.trim().lowercase()
        if (normalizedChap.startsWith("bab 1") || normalizedChap.startsWith("bab i:") || normalizedChap == "bab 1") {
            return true
        }
        val firstForClass = allSubChapters.firstOrNull { it.classLevel == subChapter.classLevel }
        return firstForClass != null && firstForClass.chapterId == subChapter.chapterId
    }

    fun canAccessClassLevel(
        level: ClassLevel,
        isAdmin: Boolean,
        session: StudentSession
    ): Boolean {
        if (isAdmin) return true
        return when (session.role) {
            StudentAccessMode.TAMU -> true
            StudentAccessMode.SISWA_AKTIF -> level == session.classLevel
        }
    }

    fun canAccessSubChapter(
        subChapter: PhysicsSubChapter,
        allSubChapters: List<PhysicsSubChapter>,
        isAdmin: Boolean,
        session: StudentSession
    ): Boolean {
        if (isAdmin) return true
        return when (session.role) {
            StudentAccessMode.TAMU -> isFirstChapterOfClass(subChapter, allSubChapters)
            StudentAccessMode.SISWA_AKTIF -> subChapter.classLevel == session.classLevel
        }
    }

    fun canAccessLatihan(
        subChapter: PhysicsSubChapter,
        allSubChapters: List<PhysicsSubChapter>,
        isAdmin: Boolean,
        session: StudentSession
    ): Boolean = canAccessSubChapter(subChapter, allSubChapters, isAdmin, session)

    fun canAccessQuiz(
        isAdmin: Boolean,
        session: StudentSession
    ): Boolean = isAdmin || session.isActiveStudent

    fun canAccessUlangan(
        targetClassLevel: ClassLevel?,
        isAdmin: Boolean,
        session: StudentSession
    ): Boolean {
        if (isAdmin) return true
        if (!session.isActiveStudent) return false
        return targetClassLevel != null && targetClassLevel == session.classLevel
    }

    fun evaluateUlanganAccess(
        targetClassLevel: ClassLevel?,
        isAdmin: Boolean,
        session: StudentSession,
        policy: ClassUlanganPolicy?,
        attemptsUsed: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): UlanganAccessDecision {
        val activePolicy = policy?.normalized()
        val maxAttempts = activePolicy?.maxAttempts ?: 0

        if (isAdmin) {
            val statusSuffix = when (activePolicy?.availabilityMode) {
                UlanganAvailabilityMode.CLOSED -> "Admin Preview • Status Siswa: Ditutup"
                UlanganAvailabilityMode.SCHEDULED -> "Admin Preview • Terjadwal"
                else -> "Mode Admin"
            }
            return UlanganAccessDecision(
                isAllowed = true,
                badgeLabel = statusSuffix,
                reason = null,
                requiresNisLogin = false,
                attemptsUsed = attemptsUsed,
                maxAttempts = maxAttempts
            )
        }

        if (!session.isActiveStudent) {
            return UlanganAccessDecision(
                isAllowed = false,
                badgeLabel = "Perlu NIS",
                reason = "Masuk menggunakan NIS Siswa Aktif untuk mengikuti ulangan.",
                requiresNisLogin = true,
                attemptsUsed = 0,
                maxAttempts = maxAttempts
            )
        }

        if (targetClassLevel == null || targetClassLevel != session.classLevel) {
            return UlanganAccessDecision(
                isAllowed = false,
                badgeLabel = "Khusus ${session.classLevel.label}",
                reason = "Ulangan hanya dibuka untuk jenjang kelasmu (${session.classLevel.label}).",
                requiresNisLogin = false,
                attemptsUsed = attemptsUsed,
                maxAttempts = maxAttempts
            )
        }

        if (activePolicy != null) {
            when (activePolicy.availabilityMode) {
                UlanganAvailabilityMode.CLOSED -> {
                    return UlanganAccessDecision(
                        isAllowed = false,
                        badgeLabel = "Ditutup",
                        reason = "Ulangan ${targetClassLevel.label} sedang ditutup oleh Admin.",
                        requiresNisLogin = false,
                        attemptsUsed = attemptsUsed,
                        maxAttempts = maxAttempts
                    )
                }
                UlanganAvailabilityMode.SCHEDULED -> {
                    val start = activePolicy.scheduleStartMillis
                    val end = activePolicy.scheduleEndMillis
                    if (start > 0L && nowMillis < start) {
                        return UlanganAccessDecision(
                            isAllowed = false,
                            badgeLabel = "Terjadwal",
                            reason = "Ulangan belum dimulai. Jadwal buka: ${formatDateTimeId(start)}.",
                            requiresNisLogin = false,
                            attemptsUsed = attemptsUsed,
                            maxAttempts = maxAttempts
                        )
                    }
                    if (end > 0L && nowMillis > end) {
                        return UlanganAccessDecision(
                            isAllowed = false,
                            badgeLabel = "Jadwal Berakhir",
                            reason = "Waktu jadwal ulangan telah berakhir (${formatDateTimeId(end)}).",
                            requiresNisLogin = false,
                            attemptsUsed = attemptsUsed,
                            maxAttempts = maxAttempts
                        )
                    }
                }
                UlanganAvailabilityMode.OPEN -> Unit
            }

            when (activePolicy.targetMode) {
                UlanganTargetMode.ALL_REGISTERED -> Unit
                UlanganTargetMode.SPECIFIC_CLASSROOMS -> {
                    val studentRoom = session.classRoom.trim()
                    val allowedRooms = activePolicy.targetClassRooms
                    val matches = allowedRooms.any { it.equals(studentRoom, ignoreCase = true) }
                    if (!matches) {
                        val roomDesc = if (allowedRooms.isEmpty()) "kelas yang ditetapkan admin" else allowedRooms.joinToString(", ")
                        return UlanganAccessDecision(
                            isAllowed = false,
                            badgeLabel = "Khusus Kelas Tertentu",
                            reason = "Ulangan ini hanya ditujukan untuk kelas: $roomDesc (kelasmu: ${studentRoom.ifBlank { "-" }}).",
                            requiresNisLogin = false,
                            attemptsUsed = attemptsUsed,
                            maxAttempts = maxAttempts
                        )
                    }
                }
                UlanganTargetMode.REMEDIAL_NIS -> {
                    val studentNis = session.nis.trim()
                    val allowedNis = activePolicy.remedialNisList
                    val matches = allowedNis.any { it.equals(studentNis, ignoreCase = true) }
                    if (!matches) {
                        return UlanganAccessDecision(
                            isAllowed = false,
                            badgeLabel = "Khusus Remidi",
                            reason = "Ulangan ini khusus peserta Remidi sesuai daftar NIS dari Admin.",
                            requiresNisLogin = false,
                            attemptsUsed = attemptsUsed,
                            maxAttempts = maxAttempts
                        )
                    }
                }
            }

            if (maxAttempts > 0 && attemptsUsed >= maxAttempts) {
                return UlanganAccessDecision(
                    isAllowed = false,
                    badgeLabel = "Kesempatan Habis ($attemptsUsed/$maxAttempts)",
                    reason = "Batas kesempatan untuk NIS ${session.nis} pada materi ini sudah habis ($attemptsUsed dari $maxAttempts kali).",
                    requiresNisLogin = false,
                    attemptsUsed = attemptsUsed,
                    maxAttempts = maxAttempts
                )
            }
        }

        val badge = when {
            maxAttempts > 0 -> "Sisa ${maxAttempts - attemptsUsed}/$maxAttempts Kesempatan"
            activePolicy?.availabilityMode == UlanganAvailabilityMode.SCHEDULED -> "Sedang Dibuka"
            else -> "Terbuka"
        }
        return UlanganAccessDecision(
            isAllowed = true,
            badgeLabel = badge,
            reason = null,
            requiresNisLogin = false,
            attemptsUsed = attemptsUsed,
            maxAttempts = maxAttempts
        )
    }

    fun lockReasonForSubChapter(
        subChapter: PhysicsSubChapter,
        allSubChapters: List<PhysicsSubChapter>,
        isAdmin: Boolean,
        session: StudentSession
    ): String? {
        if (canAccessSubChapter(subChapter, allSubChapters, isAdmin, session)) return null
        return when (session.role) {
            StudentAccessMode.TAMU ->
                "Mode Tamu hanya dapat mengakses Bab 1 tiap kelas. Masuk dengan NIS Siswa Aktif untuk membuka bab ini."
            StudentAccessMode.SISWA_AKTIF ->
                "Akun Siswa Aktif (${session.classLevel.label}) hanya dapat mengakses materi ${session.classLevel.label}."
        }
    }
}
