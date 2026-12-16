package com.hyperbrowser.app.manager

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import com.hyperbrowser.app.data.SearchEngine
import java.net.URLEncoder

/**
 * Central place for URL validation, search resolution and external scheme handling.
 */
object SecurityManager {

    private val BLOCKED_SCHEMES = setOf(
        "file", "content", "javascript", "vbscript", "chrome", "chrome-extension",
        "resource", "jar", "view-source", "data", "blob", "filesystem"
    )

    private val IP_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(/.*)?$")
    private val DOMAIN_REGEX = Regex("^([a-zA-Z0-9][a-zA-Z0-9-]*\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$")

    fun looksLikeUrl(raw: String): Boolean {
        val q = raw.trim()
        if (q.isEmpty() || q.contains(" ")) return false
        if (q.startsWith("http://", true) || q.startsWith("https://", true)) return true
        if (q.equals("localhost", true) || q.startsWith("localhost:", true) || q.startsWith("localhost/", true)) return true
        if (IP_REGEX.matches(q)) return true
        return DOMAIN_REGEX.matches(q)
    }

    fun resolveInput(raw: String, engine: SearchEngine): String {
        val q = raw.trim()
        if (q.isEmpty()) return ""
        if (q.startsWith("http://", true) || q.startsWith("https://", true)) return q
        if (looksLikeUrl(q)) {
            val local = q.startsWith("localhost", true) || IP_REGEX.matches(q)
            return if (local) "http://$q" else "https://$q"
        }
        val encoded = URLEncoder.encode(q, "UTF-8")
        return engine.searchUrl.format(encoded)
    }

    fun isHttpUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("http://", true) || url.startsWith("https://", true)
    }

    fun isHttps(url: String?): Boolean = url?.startsWith("https://", true) == true

    fun hostOf(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return try {
            Uri.parse(url).host?.removePrefix("www.") ?: url
        } catch (_: Exception) {
            url
        }
    }

    /** A compact, readable URL for the address bar. */
    fun displayUrl(url: String, showFull: Boolean): String {
        if (showFull) return url
        return try {
            val uri = Uri.parse(url)
            val host = uri.host?.removePrefix("www.") ?: return url
            val path = uri.path ?: ""
            return if (path.isEmpty() || path == "/") host else host + path
        } catch (_: Exception) {
            url
        }
    }

    fun isBlockedScheme(url: String): Boolean {
        val scheme = try { Uri.parse(url).scheme?.lowercase() } catch (_: Exception) { null } ?: return false
        return scheme in BLOCKED_SCHEMES
    }

    fun isWebScheme(url: String): Boolean {
        val scheme = try { Uri.parse(url).scheme?.lowercase() } catch (_: Exception) { null }
        return scheme == "http" || scheme == "https"
    }

    fun fallbackUrlForIntent(url: String): String? {
        return try {
            val intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            val fallback = intent.getStringExtra("browser_fallback_url")
            if (isHttpUrl(fallback)) fallback else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Tries to hand a non-web URL (mailto:, tel:, intent:, market:, ...) to another app.
     * Dangerous local schemes are refused earlier by [isBlockedScheme].
     */
    fun openExternal(context: Context, url: String): Boolean {
        val scheme = try { Uri.parse(url).scheme?.lowercase() } catch (_: Exception) { null } ?: return false
        if (scheme in BLOCKED_SCHEMES) return false
        return try {
            val intent: Intent = if (scheme == "intent") {
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            if (intent.action == null) intent.action = Intent.ACTION_VIEW
            intent.addCategory(Intent.CATEGORY_BROWSABLE)
            intent.component = null
            intent.selector = null
            if (scheme == "intent") {
                val pkg = intent.`package`
                if (pkg != null && context.packageManager.getPackageInfo(pkg, 0) == null) return false
            } else if (intent.resolveActivity(context.packageManager) == null) {
                return false
            }
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun isUnmeteredConnection(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun sanitizeFileName(rawName: String): String {
        var name = rawName.substringAfterLast('/').substringAfterLast('\\')
        name = name.replace(Regex("[\\x00-\\x1F<>:\"|?*]"), "_").trim().trim('.')
        if (name.isEmpty()) name = "download_${System.currentTimeMillis()}"
        if (name.length > 110) {
            val dot = name.lastIndexOf('.')
            name = if (dot > 0 && dot > name.length - 12) {
                name.substring(0, 100) + name.substring(dot)
            } else {
                name.substring(0, 110)
            }
        }
        return name
    }

    fun normalizeFileName(url: String, contentDisposition: String?, mimeType: String?): String {
        val guessed = try {
            URLUtil.guessFileName(url, contentDisposition, mimeType)
        } catch (_: Exception) {
            "download"
        }
        var name = sanitizeFileName(guessed.ifBlank { "download" })
        if (!name.contains('.')) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType ?: "")
            if (!ext.isNullOrBlank()) name = "$name.$ext"
        }
        return name
    }

    fun normalizeMime(mime: String?): String =
        if (mime.isNullOrBlank() || mime == "application/octet-stream") "application/octet-stream" else mime

    fun mimeForFileName(fileName: String, fallback: String? = null): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mapped = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!mapped.isNullOrBlank()) return mapped
        return when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "rar" -> "application/x-rar-compressed"
            "7z" -> "application/x-7z-compressed"
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "txt" -> "text/plain"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            else -> fallback?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        }
    }

    fun hostMatches(host: String, pattern: String): Boolean {
        val h = host.lowercase()
        val p = pattern.lowercase()
        return h == p || h.endsWith(".$p")
    }

    fun safeQuery(url: String): String = try { Uri.encode(url) } catch (_: Exception) { url }
}
