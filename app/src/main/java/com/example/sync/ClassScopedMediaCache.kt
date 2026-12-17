package com.example.sync

import android.content.Context
import android.util.Log
import com.example.data.ClassLevel
import com.example.data.QuestionOptionCodec
import com.example.data.SyncedMaterialEntity
import com.example.data.SyncedQuestionEntity
import com.example.data.decodeStringList
import java.io.File
import java.security.MessageDigest

data class ClassMediaSyncStats(
    val classLevel: ClassLevel,
    val totalNeeded: Int,
    val downloadedCount: Int,
    val alreadyCachedCount: Int,
    val deletedObsoleteFiles: Int
)

/**
 * Mengelola cache media (gambar/video) di ROM HP secara terisolasi per tingkat kelas (X / XI / XII)
 * dengan penamaan deterministik bebas bentrok (`gd_<fileId>` atau `url_<sha256>`).
 */
object ClassScopedMediaCache {
    private const val CACHE_ROOT_DIR = "class_media_cache"
    private const val TAG = "ClassScopedMediaCache"

    fun rootCacheDir(context: Context): File =
        File(context.filesDir, CACHE_ROOT_DIR).apply { mkdirs() }

    fun classCacheDir(context: Context, classLevel: ClassLevel): File =
        File(rootCacheDir(context), classLevel.code).apply { mkdirs() }

    fun isRemoteCacheableUri(rawUri: String): Boolean {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true) ||
            trimmed.startsWith("asset://", ignoreCase = true)
        ) {
            return false
        }
        return GoogleDriveMediaManager.extractGoogleDriveFileId(trimmed) != null ||
            trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    /**
     * Menghasilkan key nama file deterministik tanpa karakter ilegal dan bebas bentrok antar kelas/bab/soal.
     */
    fun cacheKeyForUri(rawUri: String): String {
        val trimmed = rawUri.trim()
        val driveId = GoogleDriveMediaManager.extractGoogleDriveFileId(trimmed)
        if (!driveId.isNullOrBlank()) {
            val safeId = driveId.replace(Regex("[^A-Za-z0-9_-]"), "")
            return "gd_$safeId"
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trimmed.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return "url_$digest"
    }

    /**
     * Mengumpulkan seluruh URL media remote (Google Drive / HTTPS) yang hanya dibutuhkan oleh [targetClassLevel].
     */
    fun collectRemoteMediaUrlsForClass(
        targetClassLevel: ClassLevel,
        materials: List<SyncedMaterialEntity>,
        questions: List<SyncedQuestionEntity>
    ): Set<String> {
        val urls = linkedSetOf<String>()
        materials.forEach { material ->
            if (ClassLevel.fromCode(material.classLevel) != targetClassLevel) return@forEach
            val img = material.imageUri.trim()
            if (isRemoteCacheableUri(img)) {
                urls.add(img)
            }
        }
        questions.forEach { question ->
            if (ClassLevel.fromCode(question.classLevel) != targetClassLevel) return@forEach
            val qImg = question.imageUri.trim()
            if (isRemoteCacheableUri(qImg)) {
                urls.add(qImg)
            }
            decodeStringList(question.optionsJson).forEach { opt ->
                val optImg = QuestionOptionCodec.extractImageUri(opt)?.trim().orEmpty()
                if (isRemoteCacheableUri(optImg)) {
                    urls.add(optImg)
                }
            }
        }
        return urls
    }

    /**
     * Mengumpulkan nama file media internal (`media_uploads`) yang hanya dibutuhkan oleh [targetClassLevel]
     * untuk sinkronisasi via Server Lokal LAN agar ROM siswa tidak penuh.
     */
    fun collectLocalMediaNamesForClass(
        targetClassLevel: ClassLevel,
        materials: List<SyncedMaterialEntity>,
        questions: List<SyncedQuestionEntity>
    ): Set<String> {
        val names = linkedSetOf<String>()
        materials.forEach { material ->
            if (ClassLevel.fromCode(material.classLevel) != targetClassLevel) return@forEach
            GoogleDriveMediaManager.extractLocalMediaFileName(material.imageUri)?.let { names.add(it) }
            GoogleDriveMediaManager.extractLocalMediaFileName(material.videoUri)?.let { names.add(it) }
        }
        questions.forEach { question ->
            if (ClassLevel.fromCode(question.classLevel) != targetClassLevel) return@forEach
            GoogleDriveMediaManager.extractLocalMediaFileName(question.imageUri)?.let { names.add(it) }
            decodeStringList(question.optionsJson).forEach { opt ->
                QuestionOptionCodec.extractImageUri(opt)?.let { optImg ->
                    GoogleDriveMediaManager.extractLocalMediaFileName(optImg)?.let { names.add(it) }
                }
            }
        }
        return names
    }

    fun findCachedFile(context: Context, rawUri: String): File? {
        if (!isRemoteCacheableUri(rawUri)) return null
        val key = cacheKeyForUri(rawUri)
        val root = File(context.filesDir, CACHE_ROOT_DIR)
        if (!root.exists()) return null
        for (level in ClassLevel.entries) {
            val dir = File(root, level.code)
            if (!dir.exists() || !dir.isDirectory) continue
            val match = findFileByKeyInDir(dir, key)
            if (match != null) return match
        }
        return null
    }

    private fun findFileByKeyInDir(dir: File, key: String): File? {
        val files = dir.listFiles() ?: return null
        return files.firstOrNull { file ->
            file.isFile &&
                file.length() > 0L &&
                !file.name.endsWith(".tmp") &&
                (file.nameWithoutExtension == key || file.name == key)
        }
    }

    /**
     * Mengunduh media hanya untuk [targetClassLevel] dan membersihkan cache kelas lain
     * serta file usang yang sudah tidak dipakai.
     */
    suspend fun syncClassMediaOnly(
        context: Context,
        targetClassLevel: ClassLevel,
        materials: List<SyncedMaterialEntity>,
        questions: List<SyncedQuestionEntity>,
        cleanOtherClasses: Boolean = true
    ): ClassMediaSyncStats {
        val root = rootCacheDir(context)
        var deletedFiles = 0

        if (cleanOtherClasses) {
            root.listFiles()?.forEach { child ->
                if (child.isDirectory && !child.name.equals(targetClassLevel.code, ignoreCase = false)) {
                    deletedFiles += child.walkBottomUp().count { it.isFile }
                    runCatching { child.deleteRecursively() }
                }
            }
        }

        val targetDir = classCacheDir(context, targetClassLevel)
        val neededUrls = collectRemoteMediaUrlsForClass(targetClassLevel, materials, questions)
        val neededKeys = neededUrls.map { cacheKeyForUri(it) }.toSet()

        // Bersihkan file di kelas aktif yang sudah tidak ada di daftar materi/soal terbaru
        targetDir.listFiles()?.forEach { existing ->
            if (existing.isFile) {
                val baseKey = existing.nameWithoutExtension
                if (existing.name.endsWith(".tmp") || baseKey !in neededKeys) {
                    if (existing.delete()) deletedFiles++
                }
            }
        }

        var downloaded = 0
        var alreadyCached = 0
        val processedKeys = hashSetOf<String>()

        for (url in neededUrls) {
            val key = cacheKeyForUri(url)
            if (!processedKeys.add(key)) continue

            val existing = findFileByKeyInDir(targetDir, key)
            if (existing != null && existing.length() > 0L) {
                alreadyCached++
                continue
            }

            val savedFile = runCatching {
                GoogleDriveMediaManager.downloadRemoteMediaToFile(
                    rawUrl = url,
                    destDir = targetDir,
                    baseFileName = key
                )
            }.onFailure { err ->
                Log.w(TAG, "Gagal mengunduh media kelas ${targetClassLevel.code} ($key): ${err.message}")
            }.getOrNull()

            if (savedFile != null && savedFile.exists() && savedFile.length() > 0L) {
                downloaded++
            }
        }

        return ClassMediaSyncStats(
            classLevel = targetClassLevel,
            totalNeeded = neededKeys.size,
            downloadedCount = downloaded,
            alreadyCachedCount = alreadyCached,
            deletedObsoleteFiles = deletedFiles
        )
    }

    /**
     * Mengumpulkan URL gambar hanya dari Bab 1 tiap kelas untuk Mode Tamu (agar Bab 1 langsung tampil tanpa memenuhi ROM).
     */
    fun collectRemoteMediaUrlsForGuestStarter(
        materials: List<SyncedMaterialEntity>,
        questions: List<SyncedQuestionEntity>
    ): Map<ClassLevel, Set<String>> {
        val grouped = linkedMapOf<ClassLevel, MutableSet<String>>()
        val guestMatIds = hashSetOf<String>()

        materials.forEach { m ->
            val chap = m.chapterTitle.trim().lowercase()
            val isBab1 = chap.startsWith("bab 1") || chap.startsWith("bab i:") || chap == "bab 1"
            if (isBab1) {
                guestMatIds.add(m.id)
                val img = m.imageUri.trim()
                if (isRemoteCacheableUri(img)) {
                    val lvl = ClassLevel.fromCode(m.classLevel)
                    grouped.getOrPut(lvl) { linkedSetOf() }.add(img)
                }
            }
        }

        val bab1BuiltInChapters = setOf("x_bab1", "xi_bab1", "xii_bab1")
        questions.forEach { q ->
            val isBab1 = q.chapterId in bab1BuiltInChapters || q.subChapterId in guestMatIds
            if (!isBab1) return@forEach
            val lvl = ClassLevel.fromCode(q.classLevel)
            val qImg = q.imageUri.trim()
            if (isRemoteCacheableUri(qImg)) {
                grouped.getOrPut(lvl) { linkedSetOf() }.add(qImg)
            }
            decodeStringList(q.optionsJson).forEach { opt ->
                val optImg = QuestionOptionCodec.extractImageUri(opt)?.trim().orEmpty()
                if (isRemoteCacheableUri(optImg)) {
                    grouped.getOrPut(lvl) { linkedSetOf() }.add(optImg)
                }
            }
        }
        return grouped
    }

    suspend fun syncGuestStarterMedia(
        context: Context,
        materials: List<SyncedMaterialEntity>,
        questions: List<SyncedQuestionEntity>
    ): ClassMediaSyncStats {
        val byClass = collectRemoteMediaUrlsForGuestStarter(materials, questions)
        var totalNeeded = 0
        var downloaded = 0
        var alreadyCached = 0
        val processedKeys = hashSetOf<String>()

        byClass.forEach { (level, urls) ->
            val dir = classCacheDir(context, level)
            urls.forEach { url ->
                val key = cacheKeyForUri(url)
                if (!processedKeys.add(key)) return@forEach
                totalNeeded++
                val existing = findFileByKeyInDir(dir, key)
                if (existing != null && existing.length() > 0L) {
                    alreadyCached++
                } else {
                    val savedFile = runCatching {
                        GoogleDriveMediaManager.downloadRemoteMediaToFile(
                            rawUrl = url,
                            destDir = dir,
                            baseFileName = key
                        )
                    }.getOrNull()
                    if (savedFile != null && savedFile.exists() && savedFile.length() > 0L) {
                        downloaded++
                    }
                }
            }
        }

        return ClassMediaSyncStats(
            classLevel = ClassLevel.X,
            totalNeeded = totalNeeded,
            downloadedCount = downloaded,
            alreadyCachedCount = alreadyCached,
            deletedObsoleteFiles = 0
        )
    }

    fun clearAllCache(context: Context): Int {
        val root = File(context.filesDir, CACHE_ROOT_DIR)
        if (!root.exists()) return 0
        val count = root.walkBottomUp().count { it.isFile }
        runCatching { root.deleteRecursively() }
        return count
    }
}
