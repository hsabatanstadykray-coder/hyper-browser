package com.hyperbrowser.app.manager

import android.app.Application
import android.app.DownloadManager as SystemDownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.webkit.CookieManager
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.hyperbrowser.app.data.BrowserPreferences
import com.hyperbrowser.app.data.DestinationType
import com.hyperbrowser.app.data.DownloadDao
import com.hyperbrowser.app.data.DownloadEntity
import com.hyperbrowser.app.data.DownloadLocation
import com.hyperbrowser.app.data.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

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
 * Real download engine built on top of Android's DownloadManager.
 * Metadata and history are persisted with Room; progress is polled from the system.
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

    private val system: SystemDownloadManager
        get() = app.getSystemService(Context.DOWNLOAD_SERVICE) as SystemDownloadManager

    private val mutex = Mutex()

    init {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    refreshActive()
                } catch (_: Exception) {
                }
                delay(750)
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

    private suspend fun proceed(info: PendingDownload, settings: com.hyperbrowser.app.data.BrowserSettings) {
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
        enqueueNow(info, settings)
    }

    private suspend fun requestPermissions(permissions: Array<String>): Map<String, Boolean> {
        return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            permissionBridge.request(permissions) { result ->
                if (cont.isActive) cont.resumeWith(Result.success(result))
            }
        }
    }

    private suspend fun enqueueNow(info: PendingDownload, settings: com.hyperbrowser.app.data.BrowserSettings) {
        var fileName = info.suggestedName?.takeIf { it.isNotBlank() }?.let { SecurityManager.sanitizeFileName(it) }
            ?: SecurityManager.normalizeFileName(info.url, info.contentDisposition, info.mimeType.ifBlank { null })
        if (dao.countWithNamePrefix(fileName) > 0) {
            val dot = fileName.lastIndexOf('.')
            fileName = if (dot > 0) {
                fileName.substring(0, dot) + "_" + (System.currentTimeMillis() % 100000) + fileName.substring(dot)
            } else {
                fileName + "_" + (System.currentTimeMillis() % 100000)
            }
        }
        val mime = SecurityManager.mimeForFileName(fileName, info.mimeType.ifBlank { null })

        val storage = Environment.getExternalStorageDirectory()
        return try {
            val available = try { StatFs(storage.absolutePath).availableBytes } catch (_: Exception) { Long.MAX_VALUE }
            if (info.contentLength > 0 && info.contentLength > available) {
                emitEvent("Not enough storage space for $fileName")
                return
            }
            val request = SystemDownloadManager.Request(Uri.parse(info.url))
            request.setMimeType(mime)
            request.setTitle(fileName)
            request.setDescription("Hyper Browser download")
            request.setAllowedOverMetered(true)
            request.setAllowedOverRoaming(true)
            request.setNotificationVisibility(
                if (settings.downloadNotifications) SystemDownloadManager.Request.VISIBILITY_VISIBLE
                else SystemDownloadManager.Request.VISIBILITY_HIDDEN
            )
            if (info.userAgent.isNotBlank()) request.addRequestHeader("User-Agent", info.userAgent)
            if (info.referer.isNotBlank()) request.addRequestHeader("Referer", info.referer)
            try {
                CookieManager.getInstance().getCookie(info.url)?.let { cookie ->
                    request.addRequestHeader("Cookie", cookie)
                }
            } catch (_: Exception) {
            }

            var destination = DestinationType.PUBLIC
            var localPath: String? = null
            var localUri: String? = null
            var safTreeUri: String? = null
            var safDocUri: String? = null

            when (settings.downloadLocation) {
                DownloadLocation.PUBLIC_DOWNLOADS -> {
                    destination = DestinationType.PUBLIC
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "HyperBrowser/$fileName")
                    localPath = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        "HyperBrowser/$fileName"
                    ).absolutePath
                }
                DownloadLocation.APP_STORAGE -> {
                    destination = DestinationType.APP
                    request.setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, fileName)
                    val dir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
                    val file = File(dir, fileName)
                    localPath = file.absolutePath
                    localUri = try {
                        FileProvider.getUriForFile(app, "${app.packageName}.files", file).toString()
                    } catch (_: Exception) {
                        null
                    }
                }
                DownloadLocation.CUSTOM_FOLDER -> {
                    destination = DestinationType.CUSTOM
                    val tree = DocumentFile.fromTreeUri(app, Uri.parse(settings.downloadTreeUri))
                    if (tree == null || !tree.canWrite()) {
                        emitEvent("Cannot write to the selected download folder")
                        return
                    }
                    val doc = tree.createFile(mime, fileName) ?: tree.createFile("application/octet-stream", fileName)
                    if (doc == null) {
                        emitEvent("Could not create the file in the selected folder")
                        return
                    }
                    safTreeUri = tree.uri.toString()
                    safDocUri = doc.uri.toString()
                    val tmpDirName = ".saf_tmp"
                    request.setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, "$tmpDirName/$fileName")
                    localPath = File(
                        app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir,
                        "$tmpDirName/$fileName"
                    ).absolutePath
                }
            }

            val systemId = system.enqueue(request)
            if (systemId <= 0) {
                emitEvent("Unable to start download")
                return
            }
            val entity = DownloadEntity(
                systemId = systemId,
                url = info.url,
                fileName = fileName,
                mimeType = mime,
                totalBytes = if (info.contentLength > 0) info.contentLength else -1L,
                downloadedBytes = 0L,
                status = DownloadStatus.RUNNING,
                localUri = localUri,
                localPath = localPath,
                safTreeUri = safTreeUri,
                safDocUri = safDocUri,
                destination = destination,
                createdAt = System.currentTimeMillis()
            )
            val id = dao.insert(entity)
            _progress.value = _progress.value + (id to DownloadProgress(0L, entity.totalBytes, DownloadStatus.RUNNING))
            emitEvent("Download started: $fileName")
        } catch (e: Exception) {
            emitEvent("Download failed: ${e.message ?: "unknown error"}")
        }
    }

    fun syncNow() {
        scope.launch(Dispatchers.IO) {
            try {
                refreshActive()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun refreshActive() {
        mutex.withLock {
            val active = dao.getActive()
            if (active.isEmpty()) return
            val currentProgress = _progress.value.toMutableMap()
            for (entity in active) {
                val cursor = try {
                    system.query(SystemDownloadManager.Query().setFilterById(entity.systemId))
                } catch (_: Exception) {
                    null
                }
                try {
                    if (cursor == null || !cursor.moveToFirst()) {
                        val updated = entity.copy(status = DownloadStatus.FAILED, error = "Download was removed by the system")
                        dao.update(updated)
                        currentProgress.remove(entity.id)
                        notifyIfEnabled(updated)
                    } else {
                        val status = cursor.getInt(cursor.getColumnIndexOrThrow(SystemDownloadManager.COLUMN_STATUS))
                        val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(SystemDownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        val total = cursor.getLong(cursor.getColumnIndexOrThrow(SystemDownloadManager.COLUMN_TOTAL_BYTES_SIZE))
                        val reason = cursor.getInt(cursor.getColumnIndexOrThrow(SystemDownloadManager.COLUMN_REASON))
                        when (status) {
                            SystemDownloadManager.STATUS_RUNNING, SystemDownloadManager.STATUS_PENDING, SystemDownloadManager.STATUS_PAUSED -> {
                                currentProgress[entity.id] = DownloadProgress(
                                    downloaded.coerceAtLeast(0L),
                                    total,
                                    if (status == SystemDownloadManager.STATUS_PAUSED) "PAUSED" else "RUNNING"
                                )
                                if (total > 0 && entity.totalBytes != total) {
                                    dao.update(entity.copy(totalBytes = total))
                                }
                            }
                            SystemDownloadManager.STATUS_SUCCESSFUL -> {
                                currentProgress.remove(entity.id)
                                val withBytes = entity.copy(
                                    downloadedBytes = if (total > 0) total else downloaded.coerceAtLeast(0L),
                                    totalBytes = if (total > 0) total else entity.totalBytes
                                )
                                val finished = finalizeSuccess(withBytes)
                                dao.update(finished)
                                notifyIfEnabled(finished)
                            }
                            SystemDownloadManager.STATUS_FAILED -> {
                                currentProgress.remove(entity.id)
                                val message = reasonText(reason)
                                val finished = entity.copy(
                                    status = DownloadStatus.FAILED,
                                    error = message,
                                    downloadedBytes = downloaded.coerceAtLeast(0L)
                                )
                                dao.update(finished)
                                notifyIfEnabled(finished)
                            }
                        }
                    }
                } finally {
                    try {
                        cursor?.close()
                    } catch (_: Exception) {
                    }
                }
            }
            _progress.value = currentProgress
        }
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

    private fun finalizeSuccess(entity: DownloadEntity): DownloadEntity {
        return try {
            when (entity.destination) {
                DestinationType.CUSTOM -> {
                    val docUri = entity.safDocUri
                    val tmpPath = entity.localPath
                    if (docUri == null || tmpPath == null) {
                        entity.copy(status = DownloadStatus.FAILED, error = "Temporary file missing")
                    } else {
                        val tmpFile = File(tmpPath)
                        if (!tmpFile.exists()) {
                            entity.copy(status = DownloadStatus.FAILED, error = "Temporary file missing")
                        } else {
                            app.contentResolver.openOutputStream(Uri.parse(docUri), "w")?.use { out ->
                                tmpFile.inputStream().use { input -> input.copyTo(out) }
                            } ?: throw IllegalStateException("Cannot open destination document")
                            try {
                                tmpFile.delete()
                            } catch (_: Exception) {
                            }
                            entity.copy(
                                status = DownloadStatus.COMPLETED,
                                localUri = docUri,
                                localPath = null,
                                completedAt = System.currentTimeMillis()
                            )
                        }
                    }
                }
                DestinationType.APP -> {
                    val uri = entity.localUri ?: entity.localPath?.let { path ->
                        try {
                            FileProvider.getUriForFile(app, "${app.packageName}.files", File(path)).toString()
                        } catch (_: Exception) {
                            null
                        }
                    }
                    entity.copy(
                        status = DownloadStatus.COMPLETED,
                        localUri = uri,
                        completedAt = System.currentTimeMillis()
                    )
                }
                else -> {
                    val uri = try {
                        system.getUriForDownloadedFile(entity.systemId)?.toString()
                    } catch (_: Exception) {
                        null
                    }
                    entity.copy(
                        status = DownloadStatus.COMPLETED,
                        localUri = uri ?: entity.localUri,
                        completedAt = System.currentTimeMillis()
                    )
                }
            }
        } catch (e: Exception) {
            entity.copy(status = DownloadStatus.FAILED, error = "Could not save file: ${e.message ?: "unknown error"}")
        }
    }

    private fun reasonText(reason: Int): String = when (reason) {
        SystemDownloadManager.ERROR_INSUFFICIENT_SPACE -> "Not enough storage space"
        SystemDownloadManager.ERROR_DEVICE_NOT_FOUND -> "Storage unavailable"
        SystemDownloadManager.ERROR_FILE_ALREADY_EXISTS -> "File already exists"
        SystemDownloadManager.ERROR_CANNOT_RESUME -> "Cannot resume download"
        SystemDownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Too many redirects"
        SystemDownloadManager.ERROR_HTTP_DATA_ERROR -> "Network error"
        SystemDownloadManager.ERROR_FILE_ERROR -> "File error"
        SystemDownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Server error"
        else -> "Download failed (code $reason)"
    }

    fun cancel(record: DownloadEntity) {
        scope.launch(Dispatchers.IO) {
            try {
                system.remove(record.systemId)
            } catch (_: Exception) {
            }
            cleanupFile(record)
            dao.deleteById(record.id)
            _progress.value = _progress.value - record.id
            emitEvent("Download canceled")
        }
    }

    fun delete(record: DownloadEntity) {
        scope.launch(Dispatchers.IO) {
            cleanupFile(record)
            dao.deleteById(record.id)
            _progress.value = _progress.value - record.id
            emitEvent("Download deleted")
        }
    }

    fun deleteAll() {
        scope.launch(Dispatchers.IO) {
            val all = dao.getAll()
            all.forEach { cleanupFile(it) }
            dao.clearAll()
            _progress.value = emptyMap()
            emitEvent("All downloads removed")
        }
    }

    private fun cleanupFile(record: DownloadEntity) {
        record.safDocUri?.let { uri ->
            try {
                val doc = DocumentFile.fromSingleUri(app, Uri.parse(uri))
                doc?.delete()
            } catch (_: Exception) {
            }
        }
        if (record.destination == DestinationType.APP || record.destination == DestinationType.CUSTOM) {
            record.localPath?.let { path ->
                try {
                    File(path).delete()
                } catch (_: Exception) {
                }
            }
        }
        if (record.destination == DestinationType.PUBLIC) {
            record.localPath?.let { path ->
                try {
                    if (Build.VERSION.SDK_INT <= 28) File(path).delete()
                } catch (_: Exception) {
                }
            }
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    app.contentResolver.delete(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                        arrayOf(record.fileName, "Download/HyperBrowser%")
                    )
                } catch (_: Exception) {
                }
            }
        }
        try {
            system.remove(record.systemId)
        } catch (_: Exception) {
        }
    }

    private fun resolveUri(record: DownloadEntity): Uri? {
        if (record.status != DownloadStatus.COMPLETED) return null
        if (record.destination == DestinationType.PUBLIC) {
            try {
                system.getUriForDownloadedFile(record.systemId)?.let { return it }
            } catch (_: Exception) {
            }
        }
        val raw = record.localUri ?: return null
        return try {
            Uri.parse(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun open(context: Context, record: DownloadEntity) {
        val uri = resolveUri(record)
        if (uri == null) {
            emitEvent(if (record.status == DownloadStatus.COMPLETED) "File is no longer available" else "Download is not finished yet")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, record.mimeType)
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
                    context.startActivity(Intent(SystemDownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                    emitEvent("Unable to open the downloads folder")
                }
            }
        }
    }
}
