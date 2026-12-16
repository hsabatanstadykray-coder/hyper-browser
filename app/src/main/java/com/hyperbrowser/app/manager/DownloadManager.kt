package com.hyperbrowser.app.manager

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.MediaStore
import android.webkit.CookieManager
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.hyperbrowser.app.data.BrowserPreferences
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.DestinationType
import com.hyperbrowser.app.data.DownloadDao
import com.hyperbrowser.app.data.DownloadEntity
import com.hyperbrowser.app.data.DownloadLocation
import com.hyperbrowser.app.data.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.coroutines.coroutineContext

data class PendingDownload(
    val url: String,
    val userAgent: String,
    val contentDisposition: String = "",
    val mimeType: String = "",
    val contentLength: Long = -1L,
    val referer: String = "",
    val suggestedName: String? = null
)

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val status: String
)

/**
 * Self-contained HTTP download engine.
 *
 * Files are streamed with OkHttp straight into MediaStore (Android 10+), the public
 * Downloads folder (Android 8-9), app storage or a SAF folder chosen by the user.
 * It does not depend on the system DownloadManager, which keeps failing with
 * ERROR_UNKNOWN (code 1000) on some devices and ROMs.
 */
class DownloadManager(
    private val app: Application,
    private val dao: DownloadDao,
    private val preferences: BrowserPreferences,
    private val permissionBridge: PermissionBridge,
    private val scope: CoroutineScope
) {
    val downloads: Flow<List<DownloadEntity>> = dao.observeAll()

    private val _progress = MutableStateFlow<Map<Long, DownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<Long, DownloadProgress>> = _progress

    private val _pending = MutableStateFlow<PendingDownload?>(null)
    val pending: StateFlow<PendingDownload?> = _pending

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 24)
    val events: SharedFlow<String> = _events

    private val jobs = ConcurrentHashMap<Long, Job>()
    private val calls = ConcurrentHashMap<Long, Call>()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    init {
        // Any record still marked as active belongs to a previous process: the download
        // job died with it, so surface a clear retryable error instead of a stuck spinner.
        scope.launch(Dispatchers.IO) {
            try {
                dao.getActive().forEach { entity ->
                    dao.update(
                        entity.copy(
                            status = DownloadStatus.FAILED,
                            error = "Download interrupted. Tap Retry to start it again."
                        )
                    )
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun emitEvent(message: String) {
        _events.tryEmit(message)
    }

    fun requestDownload(info: PendingDownload) {
        scope.launch {
            val settings = preferences.current()
            if (!SecurityManager.isHttpUrl(info.url)) {
                emitEvent("This link cannot be downloaded")
                return@launch
            }
            if (!SecurityManager.isNetworkAvailable(app)) {
                emitEvent("No internet connection")
                return@launch
            }
            if (settings.askBeforeDownload) {
                _pending.value = info
            } else {
                proceed(info, settings)
            }
        }
    }

    fun confirmPending() {
        val info = _pending.value ?: return
        _pending.value = null
        scope.launch { proceed(info, preferences.current()) }
    }

    fun cancelPending() {
        _pending.value = null
    }

    private suspend fun proceed(info: PendingDownload, settings: BrowserSettings) {
        if (settings.wifiOnlyDownloads && !SecurityManager.isUnmeteredConnection(app)) {
            emitEvent("Wi-Fi only downloads is enabled. Connect to Wi-Fi or change it in Settings.")
            return
        }
        if (settings.downloadLocation == DownloadLocation.CUSTOM_FOLDER && settings.downloadTreeUri.isBlank()) {
            emitEvent("Choose a download folder in Settings › Downloads first")
            return
        }
        if (settings.downloadLocation == DownloadLocation.PUBLIC_DOWNLOADS &&
            Build.VERSION.SDK_INT <= 28 &&
            !permissionBridge.hasPermission(app, android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        ) {
            val result = requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
            if (result[android.Manifest.permission.WRITE_EXTERNAL_STORAGE] != true) {
                emitEvent("Storage permission is required to save files to Downloads")
                return
            }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            settings.downloadNotifications &&
            !permissionBridge.hasPermission(app, android.Manifest.permission.POST_NOTIFICATIONS)
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS))
        }
        withContext(Dispatchers.IO) { startDownload(info, settings) }
    }

    private suspend fun requestPermissions(permissions: Array<String>): Map<String, Boolean> {
        return suspendCancellableCoroutine { cont ->
            permissionBridge.request(permissions) { result ->
                if (cont.isActive) cont.resumeWith(Result.success(result))
            }
        }
    }

    private suspend fun startDownload(info: PendingDownload, settings: BrowserSettings) {
        val baseName = info.suggestedName?.takeIf { it.isNotBlank() }
            ?.let { SecurityManager.sanitizeFileName(it) }
            ?: SecurityManager.normalizeFileName(info.url, info.contentDisposition, info.mimeType.ifBlank { null })
        val fileName = uniqueName(baseName)
        val mime = SecurityManager.mimeForFileName(fileName, info.mimeType.ifBlank { null })

        val available = try {
            StatFs(Environment.getExternalStorageDirectory().absolutePath).availableBytes
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
        if (info.contentLength > 0 && info.contentLength > available) {
            emitEvent("Not enough storage space for $fileName")
            return
        }

        val destination = when (settings.downloadLocation) {
            DownloadLocation.PUBLIC_DOWNLOADS -> DestinationType.PUBLIC
            DownloadLocation.APP_STORAGE -> DestinationType.APP
            DownloadLocation.CUSTOM_FOLDER -> DestinationType.CUSTOM
        }

        if (destination == DestinationType.CUSTOM) {
            val tree = DocumentFile.fromTreeUri(app, Uri.parse(settings.downloadTreeUri))
            if (tree == null || !tree.canWrite()) {
                emitEvent("Cannot write to the selected download folder")
                return
            }
        }

        val entity = DownloadEntity(
            systemId = 0L,
            url = info.url,
            fileName = fileName,
            mimeType = mime,
            totalBytes = if (info.contentLength > 0) info.contentLength else -1L,
            downloadedBytes = 0L,
            status = DownloadStatus.RUNNING,
            destination = destination,
            safTreeUri = if (destination == DestinationType.CUSTOM) settings.downloadTreeUri else null,
            createdAt = System.currentTimeMillis()
        )
        val id = dao.insert(entity)
        _progress.value = _progress.value + (id to DownloadProgress(0L, entity.totalBytes, DownloadStatus.RUNNING))
        emitEvent("Download started: $fileName")

        val job = scope.launch(Dispatchers.IO) {
            runDownload(id, info, settings, entity)
        }
        jobs[id] = job
        job.invokeOnCompletion { jobs.remove(id) }
    }

    private suspend fun uniqueName(raw: String): String {
        var candidate = raw
        val dot = candidate.lastIndexOf('.')
        val stem = if (dot > 0) candidate.substring(0, dot) else candidate
        val ext = if (dot > 0) candidate.substring(dot) else ""
        var index = 1
        while (true) {
            val taken = try {
                dao.countWithNamePrefix(candidate) > 0
            } catch (_: Exception) {
                false
            } || publicFileExists(candidate) || appFileExists(candidate)
            if (!taken) return candidate
            candidate = "${stem}_$index$ext"
            index++
        }
    }

    private fun appFileExists(name: String): Boolean = try {
        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
        File(dir, name).exists()
    } catch (_: Exception) {
        false
    }

    private fun publicFileExists(name: String): Boolean {
        if (Build.VERSION.SDK_INT >= 29) return false
        return try {
            File(publicDownloadDir(), name).exists()
        } catch (_: Exception) {
            false
        }
    }

    private fun publicDownloadDir(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "HyperBrowser")

    private suspend fun runDownload(
        id: Long,
        info: PendingDownload,
        settings: BrowserSettings,
        initial: DownloadEntity
    ) {
        var snapshot = initial
        var output: OutputStream? = null
        var mediaUri: Uri? = null
        var fileTarget: File? = null
        var safDocUri: Uri? = null
        var finished = false
        try {
            val requestBuilder = Request.Builder()
                .url(info.url)
                .header("User-Agent", info.userAgent.ifBlank { MOBILE_USER_AGENT })
                .header("Accept", "*/*")
            if (info.referer.isNotBlank()) requestBuilder.header("Referer", info.referer)
            try {
                CookieManager.getInstance().getCookie(info.url)?.let { cookie ->
                    requestBuilder.header("Cookie", cookie)
                }
            } catch (_: Exception) {
            }

            val call = client.newCall(requestBuilder.build())
            calls[id] = call
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response from server")
                val total = body.contentLength().takeIf { it > 0 } ?: info.contentLength
                if (total > 0 && snapshot.totalBytes != total) {
                    snapshot = snapshot.copy(totalBytes = total)
                    dao.update(snapshot)
                }

                when (snapshot.destination) {
                    DestinationType.PUBLIC -> {
                        if (Build.VERSION.SDK_INT >= 29) {
                            val values = ContentValues().apply {
                                put(MediaStore.Downloads.DISPLAY_NAME, snapshot.fileName)
                                put(MediaStore.Downloads.MIME_TYPE, snapshot.mimeType)
                                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HyperBrowser")
                                put(MediaStore.Downloads.IS_PENDING, 1)
                            }
                            val uri = app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                                ?: throw IOException("Could not create the file in Downloads")
                            mediaUri = uri
                            output = app.contentResolver.openOutputStream(uri)
                                ?: throw IOException("Could not open the Downloads file for writing")
                        } else {
                            val dir = publicDownloadDir()
                            if (!dir.exists() && !dir.mkdirs()) {
                                throw IOException("Could not create the Downloads folder")
                            }
                            val file = File(dir, snapshot.fileName)
                            fileTarget = file
                            output = file.outputStream()
                        }
                    }
                    DestinationType.APP -> {
                        val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
                        if (!dir.exists()) dir.mkdirs()
                        val file = File(dir, snapshot.fileName)
                        fileTarget = file
                        output = file.outputStream()
                    }
                    DestinationType.CUSTOM -> {
                        val tree = DocumentFile.fromTreeUri(app, Uri.parse(settings.downloadTreeUri))
                            ?: throw IOException("The selected download folder is no longer available")
                        val doc = tree.createFile(snapshot.mimeType, snapshot.fileName)
                            ?: tree.createFile("application/octet-stream", snapshot.fileName)
                            ?: throw IOException("Could not create the file in the selected folder")
                        safDocUri = doc.uri
                        output = app.contentResolver.openOutputStream(doc.uri, "w")
                            ?: throw IOException("Could not open the selected folder for writing")
                    }
                }

                var downloaded = 0L
                var lastUpdate = 0L
                body.byteStream().use { input ->
                    val sink = output ?: throw IOException("Could not open the destination file")
                    sink.use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUpdate >= 350L) {
                                lastUpdate = now
                                _progress.value = _progress.value + (
                                    id to DownloadProgress(downloaded, total, DownloadStatus.RUNNING)
                                    )
                                snapshot = snapshot.copy(
                                    downloadedBytes = downloaded,
                                    totalBytes = if (total > 0) total else snapshot.totalBytes
                                )
                                try {
                                    dao.update(snapshot)
                                } catch (_: Exception) {
                                }
                            }
                        }
                        out.flush()
                    }
                    output = null
                }

                mediaUri?.let { uri ->
                    val values = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    try {
                        app.contentResolver.update(uri, values, null, null)
                    } catch (_: Exception) {
                    }
                }
                fileTarget?.let { file ->
                    try {
                        MediaScannerConnection.scanFile(
                            app,
                            arrayOf(file.absolutePath),
                            arrayOf(snapshot.mimeType),
                            null
                        )
                    } catch (_: Exception) {
                    }
                }

                val localUri = when {
                    mediaUri != null -> mediaUri.toString()
                    safDocUri != null -> safDocUri.toString()
                    fileTarget != null -> try {
                        FileProvider.getUriForFile(app, "${app.packageName}.files", fileTarget!!).toString()
                    } catch (_: Exception) {
                        null
                    }
                    else -> null
                }

                snapshot = snapshot.copy(
                    status = DownloadStatus.COMPLETED,
                    downloadedBytes = if (downloaded > 0) downloaded else snapshot.downloadedBytes,
                    totalBytes = if (total > 0) total else snapshot.totalBytes,
                    localUri = localUri,
                    localPath = fileTarget?.absolutePath,
                    completedAt = System.currentTimeMillis(),
                    error = null
                )
                dao.update(snapshot)
                _progress.value = _progress.value - id
                notifyIfEnabled(snapshot)
                finished = true
                emitEvent("Downloaded: ${snapshot.fileName}")
            }
        } catch (canceled: CancellationException) {
            throw canceled
        } catch (error: Exception) {
            val message = friendlyError(error)
            try {
                val current = dao.getById(id) ?: snapshot
                snapshot = current.copy(
                    status = DownloadStatus.FAILED,
                    error = message,
                    downloadedBytes = current.downloadedBytes
                )
                dao.update(snapshot)
                _progress.value = _progress.value - id
                notifyIfEnabled(snapshot)
            } catch (_: Exception) {
            }
            emitEvent("Download failed: $message")
        } finally {
            calls.remove(id)
            try {
                output?.close()
            } catch (_: Exception) {
            }
            if (!finished) {
                mediaUri?.let { uri ->
                    try {
                        app.contentResolver.delete(uri, null, null)
                    } catch (_: Exception) {
                    }
                }
                fileTarget?.let { file ->
                    try {
                        file.delete()
                    } catch (_: Exception) {
                    }
                }
                safDocUri?.let { uri ->
                    try {
                        DocumentFile.fromSingleUri(app, uri)?.delete()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun friendlyError(error: Exception): String = when (error) {
        is UnknownHostException -> "No internet connection or the server could not be reached"
        is SocketTimeoutException -> "Connection timed out. Check your network and try again."
        is SSLException -> "Secure connection failed (SSL error)"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Download failed"
    }

    private suspend fun notifyIfEnabled(entity: DownloadEntity) {
        try {
            if (preferences.current().downloadNotifications) {
                val success = entity.status == DownloadStatus.COMPLETED
                NotificationHelper.notifyDownloadComplete(app, entity.id, entity.fileName, success, entity.error)
            }
        } catch (_: Exception) {
        }
    }

    fun retry(record: DownloadEntity) {
        scope.launch {
            calls[record.id]?.cancel()
            jobs[record.id]?.cancelAndJoin()
            jobs.remove(record.id)
            _progress.value = _progress.value - record.id
            dao.deleteById(record.id)
            cleanupFile(record)
            proceed(
                PendingDownload(
                    url = record.url,
                    userAgent = MOBILE_USER_AGENT,
                    mimeType = record.mimeType,
                    suggestedName = record.fileName
                ),
                preferences.current()
            )
        }
    }

    fun syncNow() {
        // Downloads run inside the app process; no system polling is required.
    }

    fun cancel(record: DownloadEntity) {
        scope.launch(Dispatchers.IO) {
            try {
                calls[record.id]?.cancel()
                jobs[record.id]?.cancelAndJoin()
            } catch (_: Exception) {
            }
            jobs.remove(record.id)
            cleanupFile(record)
            dao.deleteById(record.id)
            _progress.value = _progress.value - record.id
            emitEvent("Download canceled")
        }
    }

    fun delete(record: DownloadEntity) {
        scope.launch(Dispatchers.IO) {
            calls[record.id]?.cancel()
            jobs[record.id]?.cancel()
            jobs.remove(record.id)
            cleanupFile(record)
            dao.deleteById(record.id)
            _progress.value = _progress.value - record.id
            emitEvent("Download deleted")
        }
    }

    fun deleteAll() {
        scope.launch(Dispatchers.IO) {
            calls.values.forEach { it.cancel() }
            calls.clear()
            jobs.values.forEach { it.cancel() }
            jobs.clear()
            val all = dao.getAll()
            all.forEach { cleanupFile(it) }
            dao.clearAll()
            _progress.value = emptyMap()
            emitEvent("All downloads removed")
        }
    }

    private fun cleanupFile(record: DownloadEntity) {
        record.localUri?.let { raw ->
            try {
                val uri = Uri.parse(raw)
                if (uri.scheme == "content") {
                    app.contentResolver.delete(uri, null, null)
                }
            } catch (_: Exception) {
            }
        }
        record.safDocUri?.let { raw ->
            try {
                DocumentFile.fromSingleUri(app, Uri.parse(raw))?.delete()
            } catch (_: Exception) {
            }
        }
        record.localPath?.let { path ->
            try {
                val file = File(path)
                if (file.exists()) file.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveUri(record: DownloadEntity): Uri? {
        if (record.status != DownloadStatus.COMPLETED) return null
        record.localUri?.let { raw ->
            try {
                return Uri.parse(raw)
            } catch (_: Exception) {
            }
        }
        record.localPath?.let { path ->
            val file = File(path)
            if (file.exists()) {
                return try {
                    FileProvider.getUriForFile(app, "${app.packageName}.files", file)
                } catch (_: Exception) {
                    null
                }
            }
        }
        return null
    }

    fun open(context: Context, record: DownloadEntity) {
        val uri = resolveUri(record)
        if (uri == null) {
            emitEvent(if (record.status == DownloadStatus.COMPLETED) "File is no longer available" else "Download is not finished yet")
            return
        }
        val mime = if (record.fileName.endsWith(".apk", true)) {
            "application/vnd.android.package-archive"
        } else {
            record.mimeType
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            emitEvent("No app found to open this file")
        }
    }

    fun share(context: Context, record: DownloadEntity) {
        val uri = resolveUri(record)
        if (uri == null) {
            emitEvent("File is not available to share yet")
            return
        }
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = record.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, record.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Share ${record.fileName}")
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (_: Exception) {
            emitEvent("No app found to share this file")
        }
    }

    fun openFolder(context: Context) {
        scope.launch {
            val settings = preferences.current()
            val target = when (settings.downloadLocation) {
                DownloadLocation.CUSTOM_FOLDER -> settings.downloadTreeUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                else -> Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload%2FHyperBrowser")
            }
            withContext(Dispatchers.Main) {
                if (target != null) {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(target, "vnd.android.document/directory")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        return@withContext
                    } catch (_: Exception) {
                    }
                }
                try {
                    context.startActivity(
                        Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                    emitEvent("Unable to open the downloads folder")
                }
            }
        }
    }

    companion object {
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
