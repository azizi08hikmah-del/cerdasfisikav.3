package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.ClientReportCodec
import com.example.data.ClientStudentReportDoc
import com.example.data.SyncBundle
import com.example.data.SyncBundleCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import android.net.Uri
import java.io.File
import java.net.Inet4Address
import java.util.concurrent.TimeUnit

data class LocalServerHealth(
    val serverName: String,
    val revision: Long,
    val materialCount: Int,
    val questionCount: Int,
    val studentCount: Int
)

object LocalSyncClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val quickProbeClient = OkHttpClient.Builder()
        .connectTimeout(1200, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    fun normalizeServerUrl(rawInput: String): String {
        val trimmed = rawInput.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val withoutScheme = withScheme.substringAfter("://")
        val hostPart = withoutScheme.substringBefore("/")
        return if (':' in hostPart) {
            withScheme
        } else {
            val scheme = withScheme.substringBefore("://")
            val rest = withoutScheme.substringAfter("/", "")
            if (rest.isEmpty()) "$scheme://$hostPart:$DEFAULT_LOCAL_SYNC_PORT"
            else "$scheme://$hostPart:$DEFAULT_LOCAL_SYNC_PORT/$rest"
        }
    }

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun guessWifiGatewayUrls(context: Context): List<String> {
        val urls = linkedSetOf<String>()
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val linkProps = if (network != null) cm.getLinkProperties(network) else null
            linkProps?.routes?.forEach { route ->
                val gw = route.gateway
                if (gw is Inet4Address && !gw.isLoopbackAddress && !gw.isAnyLocalAddress) {
                    val host = gw.hostAddress?.trim().orEmpty()
                    if (host.isNotEmpty() && host != "0.0.0.0") {
                        urls.add("http://$host:$DEFAULT_LOCAL_SYNC_PORT")
                    }
                }
            }
        }
        urls.add("http://192.168.43.1:$DEFAULT_LOCAL_SYNC_PORT")
        return urls.toList()
    }

    suspend fun checkHealthQuick(rawUrl: String): Result<LocalServerHealth> =
        checkHealthWithClient(rawUrl, quickProbeClient)

    suspend fun checkHealth(rawUrl: String): Result<LocalServerHealth> =
        checkHealthWithClient(rawUrl, httpClient)

    private suspend fun checkHealthWithClient(rawUrl: String, client: OkHttpClient): Result<LocalServerHealth> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawUrl)
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Alamat server lokal wajib diisi."))
        }
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/health")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Server merespons kode ${response.code}."))
                }
                val json = JSONObject(body)
                if (!json.optBoolean("ok", false)) {
                    return@withContext Result.failure(IllegalStateException("Server lokal tidak valid."))
                }
                Result.success(
                    LocalServerHealth(
                        serverName = json.optString("serverName", "Server Lokal"),
                        revision = json.optLong("revision", 1L),
                        materialCount = json.optInt("materialCount", 0),
                        questionCount = json.optInt("questionCount", 0),
                        studentCount = json.optInt("studentCount", 0)
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Tidak dapat terhubung ke $baseUrl. Pastikan HP berada di Wi-Fi/Hotspot yang sama.", e)
            )
        }
    }

    suspend fun fetchBundle(rawUrl: String): Result<SyncBundle> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawUrl)
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Alamat server lokal wajib diisi."))
        }
        try {
            val request = Request.Builder()
                .url("$baseUrl/api/sync-bundle")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Gagal mengunduh data lokal (HTTP ${response.code})."))
                }
                Result.success(SyncBundleCodec.decode(body))
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Gagal sinkronisasi ke $baseUrl: ${e.localizedMessage ?: "Periksa koneksi Wi-Fi/Hotspot."}", e)
            )
        }
    }

    suspend fun downloadMediaFile(rawUrl: String, fileName: String, destFile: File): Result<File> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawUrl)
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL server lokal kosong."))
        }
        try {
            val safeEncoded = Uri.encode(fileName)
            val request = Request.Builder()
                .url("$baseUrl/api/media/$safeEncoded")
                .get()
                .build()
            httpClient.newCall(request).execute().use { response ->
                val body = response.body
                if (!response.isSuccessful || body == null) {
                    return@withContext Result.failure(IllegalStateException("Media tidak ditemukan (HTTP ${response.code})."))
                }
                destFile.parentFile?.mkdirs()
                val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
                body.byteStream().use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (destFile.exists()) destFile.delete()
                tmp.renameTo(destFile)
                Result.success(destFile)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushBundle(rawUrl: String, bundle: SyncBundle): Result<Unit> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawUrl)
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Alamat server lokal tujuan wajib diisi."))
        }
        try {
            val payload = SyncBundleCodec.encode(bundle)
            val requestBody = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("$baseUrl/api/sync-bundle")
                .post(requestBody)
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Server lokal menolak sinkronisasi (HTTP ${response.code})."))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Gagal mengirim perubahan ke $baseUrl: ${e.localizedMessage ?: "Server tidak merespons."}", e)
            )
        }
    }

    suspend fun pushClientReport(rawUrl: String, report: ClientStudentReportDoc): Result<Unit> = withContext(Dispatchers.IO) {
        val baseUrl = normalizeServerUrl(rawUrl)
        if (baseUrl.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL Server Lokal kosong."))
        }
        try {
            val payload = ClientReportCodec.encode(report)
            val requestBody = payload.toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url("$baseUrl/api/client-report")
                .post(requestBody)
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Server lokal menolak laporan (HTTP ${response.code})."))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
