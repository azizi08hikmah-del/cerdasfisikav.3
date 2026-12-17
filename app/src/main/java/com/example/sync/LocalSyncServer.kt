package com.example.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import com.example.data.ClientReportCodec
import com.example.data.SyncBundle
import com.example.data.SyncBundleCodec
import com.example.data.SyncDao
import com.example.data.SyncedConfigEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket

const val DEFAULT_LOCAL_SYNC_PORT = 8765
const val NSD_SERVICE_TYPE = "_cerdasfisika._tcp."
const val NSD_SERVICE_NAME = "CerdasFisika-Server"

data class LocalServerStatus(
    val isRunning: Boolean = false,
    val port: Int = DEFAULT_LOCAL_SYNC_PORT,
    val urls: List<String> = emptyList(),
    val servedRequests: Int = 0,
    val lastError: String? = null
)

data class DiscoveredLocalServer(
    val name: String,
    val host: String,
    val port: Int
) {
    val url: String get() = "http://$host:$port"
}

class LocalSyncServer(
    private val context: Context,
    private val syncDao: SyncDao,
    private val onRemotePushReceived: suspend (SyncBundle) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(LocalServerStatus())
    val status: StateFlow<LocalServerStatus> = _status.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun start(preferredPort: Int = DEFAULT_LOCAL_SYNC_PORT) {
        if (_status.value.isRunning) return
        acceptJob = scope.launch {
            try {
                val socket = runCatching {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(preferredPort))
                    }
                }.getOrElse {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(0))
                    }
                }
                serverSocket = socket
                val boundPort = socket.localPort
                val urls = collectLanUrls(boundPort)
                _status.value = LocalServerStatus(
                    isRunning = true,
                    port = boundPort,
                    urls = urls,
                    servedRequests = 0,
                    lastError = null
                )
                registerNsd(boundPort)

                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch { handleClient(client) }
                }
            } catch (e: Exception) {
                Log.w("LocalSyncServer", "Failed to start local server", e)
                _status.value = LocalServerStatus(
                    isRunning = false,
                    lastError = e.localizedMessage ?: "Gagal menjalankan server lokal."
                )
            }
        }
    }

    fun stop() {
        unregisterNsd()
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _status.update { it.copy(isRunning = false, urls = emptyList()) }
    }

    fun refreshLanAddresses() {
        val current = _status.value
        if (current.isRunning) {
            _status.value = current.copy(urls = collectLanUrls(current.port))
        }
    }

    private suspend fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 10_000
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val headerBytes = ByteArrayOutputStream()
            var prev = 0
            var cur: Int
            var matchState = 0
            while (headerBytes.size() < 32_768) {
                cur = input.read()
                if (cur == -1) break
                headerBytes.write(cur)
                matchState = when {
                    matchState == 0 && cur == '\r'.code -> 1
                    matchState == 1 && cur == '\n'.code -> 2
                    matchState == 2 && cur == '\r'.code -> 3
                    matchState == 3 && cur == '\n'.code -> 4
                    cur == '\n'.code && prev == '\n'.code -> 4
                    else -> 0
                }
                prev = cur
                if (matchState == 4) break
            }

            val headerText = headerBytes.toByteArray().toString(Charsets.UTF_8)
            val lines = headerText.split("\r\n", "\n")
            val requestLine = lines.firstOrNull().orEmpty()
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase().orEmpty()
            val path = parts.getOrNull(1)?.substringBefore("?").orEmpty()

            var contentLength = 0
            for (line in lines.drop(1)) {
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim()
                    if (key == "content-length") {
                        contentLength = value.toIntOrNull()?.coerceIn(0, 8 * 1024 * 1024) ?: 0
                    }
                }
            }

            val bodyString = if (contentLength > 0) {
                val bodyBuf = ByteArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val n = input.read(bodyBuf, readTotal, contentLength - readTotal)
                    if (n <= 0) break
                    readTotal += n
                }
                String(bodyBuf, 0, readTotal, Charsets.UTF_8)
            } else {
                ""
            }

            if (method == "GET" && path.startsWith("/api/media/")) {
                val rawName = path.removePrefix("/api/media/")
                val safeName = sanitizeMediaFileName(rawName)
                if (safeName != null) {
                    val mediaDir = File(context.filesDir, "media_uploads").apply { mkdirs() }
                    val targetFile = File(mediaDir, safeName)
                    val isInsideDir = runCatching {
                        targetFile.canonicalPath.startsWith(mediaDir.canonicalPath + File.separator)
                    }.getOrDefault(false)
                    if (isInsideDir && targetFile.exists() && targetFile.isFile) {
                        val contentType = guessMediaContentType(safeName)
                        val headers = buildString {
                            append("HTTP/1.1 200 OK\r\n")
                            append("Content-Type: $contentType\r\n")
                            append("Content-Length: ${targetFile.length()}\r\n")
                            append("Connection: close\r\n")
                            append("\r\n")
                        }.toByteArray(Charsets.UTF_8)
                        output.write(headers)
                        targetFile.inputStream().use { fileStream ->
                            fileStream.copyTo(output)
                        }
                        output.flush()
                        return@use
                    }
                }
            }

            val (statusCode, statusText, jsonPayload) = when {
                method == "GET" && (path == "/api/health" || path == "/") -> {
                    val cfg = syncDao.getConfigOnce() ?: SyncedConfigEntity()
                    val mats = syncDao.getActiveMaterialsOnce()
                    val qs = syncDao.getActiveQuestionsOnce()
                    val studs = syncDao.getActiveStudentsOnce()
                    val healthJson = JSONObject().apply {
                        put("ok", true)
                        put("app", "CerdasFisika")
                        put("serverName", "Server Lokal ${Build.MODEL}")
                        put("revision", cfg.revision)
                        put("updatedAtMillis", cfg.updatedAtMillis)
                        put("materialCount", mats.size)
                        put("questionCount", qs.size)
                        put("studentCount", studs.size)
                    }.toString()
                    Triple(200, "OK", healthJson)
                }

                method == "GET" && path == "/api/sync-bundle" -> {
                    val cfg = syncDao.getConfigOnce() ?: SyncedConfigEntity()
                    val mats = syncDao.getActiveMaterialsOnce()
                    val qs = syncDao.getActiveQuestionsOnce()
                    val studs = syncDao.getActiveStudentsOnce()
                    val bundle = SyncBundle(
                        revision = cfg.revision,
                        generatedAtMillis = System.currentTimeMillis(),
                        serverName = "Server Lokal ${Build.MODEL}",
                        config = cfg,
                        materials = mats,
                        questions = qs,
                        students = studs
                    )
                    _status.update { it.copy(servedRequests = it.servedRequests + 1) }
                    Triple(200, "OK", SyncBundleCodec.encode(bundle))
                }

                method == "POST" && path == "/api/sync-bundle" -> {
                    try {
                        val incoming = SyncBundleCodec.decode(bodyString)
                        syncDao.applyRemoteSnapshot(
                            config = incoming.config,
                            materials = incoming.materials,
                            questions = incoming.questions,
                            students = incoming.students,
                            keepPendingAdminChanges = false
                        )
                        onRemotePushReceived(incoming)
                        Triple(
                            200,
                            "OK",
                            JSONObject().apply {
                                put("ok", true)
                                put("revision", incoming.revision)
                                put("materials", incoming.materials.size)
                                put("questions", incoming.questions.size)
                            }.toString()
                        )
                    } catch (e: Exception) {
                        Triple(
                            400,
                            "Bad Request",
                            JSONObject().apply {
                                put("ok", false)
                                put("error", e.message ?: "Payload sync tidak valid.")
                            }.toString()
                        )
                    }
                }

                method == "POST" && path == "/api/client-report" -> {
                    try {
                        val incomingReport = ClientReportCodec.decode(bodyString)
                        val existing = syncDao.getClientReportOnce(incomingReport.reportId)
                        val merged = ClientReportCodec.toRoomEntity(
                            doc = incomingReport.copy(
                                photoDriveUrl = incomingReport.photoDriveUrl.ifBlank { existing?.photoDriveUrl.orEmpty() },
                                photoDriveStatus = when {
                                    incomingReport.pendingPhotoBase64.isNotBlank() -> "PENDING_UPLOAD"
                                    incomingReport.photoDriveUrl.isNotBlank() -> "UPLOADED"
                                    else -> existing?.photoDriveStatus ?: incomingReport.photoDriveStatus
                                }
                            ),
                            pendingCloudUpload = false
                        )
                        syncDao.upsertClientReport(merged)
                        _status.update { it.copy(servedRequests = it.servedRequests + 1) }
                        Triple(
                            200,
                            "OK",
                            JSONObject().apply {
                                put("ok", true)
                                put("reportId", merged.reportId)
                            }.toString()
                        )
                    } catch (e: Exception) {
                        Triple(
                            400,
                            "Bad Request",
                            JSONObject().apply {
                                put("ok", false)
                                put("error", e.message ?: "Laporan siswa tidak valid.")
                            }.toString()
                        )
                    }
                }

                else -> {
                    Triple(404, "Not Found", "{\"ok\":false,\"error\":\"Endpoint tidak ditemukan\"}")
                }
            }

            val bodyBytes = jsonPayload.toByteArray(Charsets.UTF_8)
            val headers = buildString {
                append("HTTP/1.1 $statusCode $statusText\r\n")
                append("Content-Type: application/json; charset=utf-8\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Connection: close\r\n")
                append("\r\n")
            }.toByteArray(Charsets.UTF_8)

            output.write(headers)
            output.write(bodyBytes)
            output.flush()
        }
    }

    private fun registerNsd(port: Int) {
        try {
            val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = manager
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = NSD_SERVICE_NAME
                serviceType = NSD_SERVICE_TYPE
                setPort(port)
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) = Unit
                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) = Unit
            }
            registrationListener = listener
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.w("LocalSyncServer", "NSD registration skipped: ${e.message}")
        }
    }

    private fun unregisterNsd() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        runCatching { manager.unregisterService(listener) }
        registrationListener = null
    }

    companion object {
        fun sanitizeMediaFileName(rawName: String): String? {
            val decoded = runCatching { java.net.URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName).trim()
            if (decoded.isBlank() || decoded.contains("..") || decoded.contains('/') || decoded.contains('\\')) {
                return null
            }
            return if (Regex("""^[A-Za-z0-9._-]+$""").matches(decoded)) decoded else null
        }

        fun guessMediaContentType(fileName: String): String {
            return when (fileName.substringAfterLast('.', "").lowercase()) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "mp4" -> "video/mp4"
                "webm" -> "video/webm"
                else -> "application/octet-stream"
            }
        }

        fun collectLanUrls(port: Int): List<String> {
            val result = linkedSetOf<String>()
            try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addresses = iface.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val addr = addresses.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                                result.add("http://$ip:$port")
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
            return result.toList()
        }

        fun discoverLocalServers(context: Context): Flow<List<DiscoveredLocalServer>> = callbackFlow {
            val manager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            if (manager == null) {
                trySend(emptyList())
                close()
                return@callbackFlow
            }
            val found = linkedMapOf<String, DiscoveredLocalServer>()
            val discoveryListener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) = Unit

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (!serviceInfo.serviceType.contains("cerdasfisika") && !serviceInfo.serviceType.contains("cerdasbelajar")) return
                    @Suppress("DEPRECATION")
                    manager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(resolved: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val host = resolved.host?.hostAddress ?: return
                                val item = DiscoveredLocalServer(
                                    name = resolved.serviceName,
                                    host = host,
                                    port = resolved.port
                                )
                                found[item.url] = item
                                trySend(found.values.toList())
                            }
                        }
                    )
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    found.entries.removeAll { it.value.name == serviceInfo.serviceName }
                    trySend(found.values.toList())
                }

                override fun onDiscoveryStopped(serviceType: String) = Unit
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    trySend(emptyList())
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            }

            runCatching {
                manager.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            }.onFailure {
                trySend(emptyList())
            }

            awaitClose {
                runCatching { manager.stopServiceDiscovery(discoveryListener) }
            }
        }
    }
}
