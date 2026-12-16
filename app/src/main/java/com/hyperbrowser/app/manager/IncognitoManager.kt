package com.hyperbrowser.app.manager

import android.app.Activity
import android.content.Context
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Controls the isolated Incognito process.
 *
 * Incognito runs in its own `:incognito` process and, on Android 9+, gives
 * WebView a dedicated data directory suffix. Cookies, localStorage and cache
 * created in Incognito never touch the normal browsing profile, and everything
 * is wiped again when the Incognito session ends.
 */
object IncognitoManager {
    private var dataDirConfigured = false

    /**
     * Must be called before the first WebView is created in the Incognito process.
     * Also removes any leftover private data directory from a previously killed
     * Incognito process so every session starts completely clean.
     */
    fun prepareProcess(context: Context) {
        if (dataDirConfigured) return
        dataDirConfigured = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val stale = File(context.applicationInfo.dataDir, "app_webview_incognito")
                if (stale.exists()) stale.deleteRecursively()
            } catch (_: Exception) {
            }
            try {
                WebView.setDataDirectorySuffix("incognito")
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Clears every trace of the private session: cookies, web storage, form data,
     * HTTP auth, cache and the dedicated incognito data directories.
     */
    suspend fun clearSession(activity: Activity) {
        withContext(Dispatchers.Main) {
            try {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            } catch (_: Exception) {
            }
            try {
                WebStorage.getInstance().deleteAllData()
            } catch (_: Exception) {
            }
            try {
                val db = WebViewDatabase.getInstance(activity)
                db.clearFormData()
                db.clearHttpAuthUsernamePassword()
                db.clearUsernamePassword()
            } catch (_: Exception) {
            }
        }
        withContext(Dispatchers.IO) {
            try {
                val base = File(activity.applicationInfo.dataDir)
                listOf("app_webview_incognito", "cache").forEach { name ->
                    val target = File(base, name)
                    if (target.exists()) {
                        if (name == "cache") {
                            target.listFiles()?.forEach { child ->
                                if (child.name.contains("webview", true) || child.name.contains("http", true)) {
                                    child.deleteRecursively()
                                }
                            }
                        } else {
                            target.deleteRecursively()
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}
