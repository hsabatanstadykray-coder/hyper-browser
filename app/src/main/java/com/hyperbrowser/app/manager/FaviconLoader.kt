package com.hyperbrowser.app.manager

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Loads website favicons (memory + disk cache) and converts WebView icons for storage.
 */
object FaviconLoader {
    private val memory = LruCache<String, ImageBitmap>(96)
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun decode(bytes: ByteArray?): ImageBitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun compress(bitmap: Bitmap, maxSize: Int = 64): ByteArray? {
        return try {
            val scaled = if (bitmap.width > maxSize || bitmap.height > maxSize) {
                val ratio = minOf(maxSize.toFloat() / bitmap.width, maxSize.toFloat() / bitmap.height)
                val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
                val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            } else {
                bitmap
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            if (scaled !== bitmap) scaled.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    suspend fun load(context: Context, pageUrl: String, faviconBytes: ByteArray? = null): ImageBitmap? {
        if (faviconBytes != null && faviconBytes.isNotEmpty()) {
            decode(faviconBytes)?.let { return it }
        }
        val host = try { Uri.parse(pageUrl).host } catch (_: Exception) { null } ?: return null
        memory.get(host)?.let { return it }
        return withContext(Dispatchers.IO) {
            memory.get(host)?.let { return@withContext it }
            val appContext = context.applicationContext
            val disk = File(appContext.cacheDir, "favicons/${host.hashCode().toUInt().toString(16)}.png")
            if (disk.exists()) {
                try {
                    decode(disk.readBytes())?.let { memory.put(host, it); return@withContext it }
                } catch (_: Exception) {
                }
            }
            try {
                val request = Request.Builder()
                    .url("https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=64")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) HyperBrowser/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val bytes = response.body?.bytes() ?: return@withContext null
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                    try {
                        disk.parentFile?.mkdirs()
                        disk.writeBytes(bytes)
                    } catch (_: Exception) {
                    }
                    val image = bitmap.asImageBitmap()
                    memory.put(host, image)
                    image
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun fetchFaviconBytes(context: Context, pageUrl: String): ByteArray? {
        val host = try { Uri.parse(pageUrl).host } catch (_: Exception) { null } ?: return null
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://www.google.com/s2/favicons?domain=${Uri.encode(host)}&sz=64")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) HyperBrowser/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val bytes = response.body?.bytes() ?: return@withContext null
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                    compress(bitmap, 64)
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}
