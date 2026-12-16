package com.hyperbrowser.app.manager

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Message
import android.print.PrintManager
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.hyperbrowser.app.data.BrowserPreferences
import com.hyperbrowser.app.data.BrowserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.UUID

enum class ErrorType { NO_INTERNET, PAGE_ERROR, SECURITY }

data class BrowserError(val type: ErrorType, val title: String, val message: String)

data class TabContextMenu(val url: String, val isImage: Boolean)

data class FindState(
    val active: Boolean = false,
    val query: String = "",
    val current: Int = 0,
    val total: Int = 0
)

sealed class JsDialogRequest {
    abstract val message: String
    data class Alert(override val message: String, val result: JsResult) : JsDialogRequest()
    data class Confirm(override val message: String, val result: JsResult) : JsDialogRequest()
    data class Prompt(override val message: String, val defaultValue: String, val result: JsPromptResult) : JsDialogRequest()
}

data class SitePermissionRequest(
    val origin: String,
    val resources: List<String>,
    val request: PermissionRequest
) {
    val wantsCamera: Boolean get() = resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
    val wantsMicrophone: Boolean get() = resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
}

data class GeolocationRequest(
    val origin: String,
    val callback: GeolocationPermissions.Callback
)

data class TabSnapshot(val url: String, val title: String)

class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    initialUrl: String? = null,
    initialTitle: String = "",
    val isIncognito: Boolean = false,
    desktopMode: Boolean = false
) {
    var isHome by mutableStateOf(initialUrl.isNullOrBlank())
    var url by mutableStateOf(initialUrl ?: "")
    var title by mutableStateOf(initialTitle.ifBlank { if (initialUrl.isNullOrBlank()) "New Tab" else initialUrl })
    var favicon by mutableStateOf<ImageBitmap?>(null)
    var faviconBytes by mutableStateOf<ByteArray?>(null)
    var progress by mutableStateOf(0)
    var isLoading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var error by mutableStateOf<BrowserError?>(null)
    var desktopMode by mutableStateOf(desktopMode)
    var webView by mutableStateOf<WebView?>(null)

    internal var pendingLoadUrl: String? = initialUrl?.takeIf { it.isNotBlank() }
    internal var isPopupTab: Boolean = false
    internal var destroyed: Boolean = false

    val displayTitle: String
        get() = title.ifBlank { SecurityManager.hostOf(if (url.isNotBlank()) url else pendingLoadUrl ?: "") }.ifBlank { "New Tab" }
}

/**
 * Owns every live WebView tab, its history, favicons and navigation state.
 * Normal and Incognito sessions each create their own instance in separate processes.
 */
class BrowserTabManager(
    private val activity: Activity,
    private val preferences: BrowserPreferences? = null,
    private val adBlocker: HyperAdBlocker?,
    private val historyManager: HistoryManager?,
    private val downloadManager: DownloadManager?,
    private val bookmarkManager: BookmarkManager?,
    private val websitePermissionManager: WebsitePermissionManager?,
    private val permissionBridge: PermissionBridge,
    private val sessionStore: TabSessionStore?,
    val isIncognito: Boolean,
    initialSettings: BrowserSettings,
    initialSessions: List<TabSnapshot> = emptyList(),
    initialActiveIndex: Int = 0,
    private val openFileChooser: (Intent) -> Unit,
    private val onFullscreenChange: (Boolean) -> Unit = {},
    private val onSessionEnded: () -> Unit = {}
) {
    val tabs = mutableStateListOf<BrowserTab>()
    var activeTabId by mutableStateOf<String?>(null)
        private set
    val recentlyClosed = mutableStateListOf<TabSnapshot>()

    var contextMenu by mutableStateOf<TabContextMenu?>(null)
    var jsDialog by mutableStateOf<JsDialogRequest?>(null)
        private set
    var sitePermissionRequest by mutableStateOf<SitePermissionRequest?>(null)
        private set
    var geolocationRequest by mutableStateOf<GeolocationRequest?>(null)
        private set
    var findState by mutableStateOf(FindState())
        private set
    var fullscreenView by mutableStateOf<View?>(null)
        private set

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var settings: BrowserSettings = initialSettings
    private var lastDefaultDesktopMode: Boolean = initialSettings.desktopModeDefault
    private var pendingFileChooser: ValueCallback<Array<Uri>>? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var sessionEnded = false

    private val mobileUserAgent: String by lazy {
        try {
            WebSettings.getDefaultUserAgent(activity)
        } catch (_: Exception) {
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Mobile Safari/537.36"
        }
    }

    private val desktopUserAgent =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    init {
        if (initialSessions.isNotEmpty()) {
            initialSessions.forEach { snap ->
                tabs.add(
                    BrowserTab(
                        initialUrl = snap.url,
                        initialTitle = snap.title,
                        isIncognito = isIncognito,
                        desktopMode = initialSettings.desktopModeDefault
                    )
                )
            }
            activeTabId = tabs.getOrNull(initialActiveIndex.coerceIn(0, tabs.lastIndex))?.id ?: tabs.firstOrNull()?.id
        } else {
            val home = BrowserTab(isIncognito = isIncognito, desktopMode = initialSettings.desktopModeDefault)
            tabs.add(home)
            activeTabId = home.id
        }
    }

    private fun emit(message: String) {
        _events.tryEmit(message)
    }

    // ---------------------------------------------------------------------
    // Tab lifecycle
    // ---------------------------------------------------------------------

    fun newTab(makeActive: Boolean = true, desktopOverride: Boolean? = null): BrowserTab? {
        val limit = if (isIncognito) 25 else 60
        if (tabs.size >= limit) {
            emit("Tab limit reached. Close a tab first.")
            return null
        }
        val tab = BrowserTab(
            isIncognito = isIncognito,
            desktopMode = desktopOverride ?: settings.desktopModeDefault
        )
        tabs.add(tab)
        if (makeActive || activeTabId == null) {
            activateTab(tab.id, persist = false)
        }
        saveSession()
        return tab
    }

    fun activateTab(id: String, persist: Boolean = true) {
        val tab = tabs.firstOrNull { it.id == id } ?: return
        if (activeTabId == id) {
            if (persist) saveSession()
            return
        }
        val previous = activeTab
        try {
            previous?.webView?.onPause()
        } catch (_: Exception) {
        }
        if (previous?.webView != null) {
            try {
                previous.webView?.clearMatches()
            } catch (_: Exception) {
            }
        }
        findState = FindState()
        activeTabId = id
        if (!tab.isHome) startPendingLoadIfNeeded(tab)
        try {
            tab.webView?.onResume()
        } catch (_: Exception) {
        }
        if (persist) saveSession()
    }

    fun closeTab(id: String) {
        val index = tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val tab = tabs[index]
        val wasActive = tab.id == activeTabId
        rememberClosed(tab)
        destroyWebView(tab)
        tabs.removeAt(index)
        if (tabs.isEmpty()) {
            activeTabId = null
            if (isIncognito) {
                finishIncognitoSession()
                return
            }
            val fresh = BrowserTab(isIncognito = false, desktopMode = settings.desktopModeDefault)
            tabs.add(fresh)
            activeTabId = fresh.id
            findState = FindState()
            saveSession()
            return
        }
        if (wasActive) {
            val next = tabs.getOrNull(index.coerceAtMost(tabs.lastIndex)) ?: tabs.last()
            activeTabId = next.id
            findState = FindState()
            if (!next.isHome) startPendingLoadIfNeeded(next)
            try {
                next.webView?.onResume()
            } catch (_: Exception) {
            }
        }
        saveSession()
    }

    fun closeAllTabs() {
        if (tabs.isEmpty()) return
        tabs.forEach { rememberClosed(it) }
        tabs.forEach { destroyWebView(it) }
        tabs.clear()
        activeTabId = null
        findState = FindState()
        if (isIncognito) {
            finishIncognitoSession()
            return
        }
        val fresh = BrowserTab(isIncognito = false, desktopMode = settings.desktopModeDefault)
        tabs.add(fresh)
        activeTabId = fresh.id
        saveSession()
    }

    private fun rememberClosed(tab: BrowserTab) {
        if (isIncognito) return
        if (!tab.isHome && SecurityManager.isHttpUrl(tab.url)) {
            recentlyClosed.add(TabSnapshot(tab.url, tab.title.ifBlank { SecurityManager.hostOf(tab.url) }))
            while (recentlyClosed.size > 20) recentlyClosed.removeAt(0)
        }
    }

    fun duplicateTab(id: String) {
        val source = tabs.firstOrNull { it.id == id } ?: return
        if (source.isHome) {
            newTab(makeActive = true)
            return
        }
        val copy = newTab(makeActive = true) ?: return
        navigateTo(copy, source.url)
    }

    fun restoreRecentlyClosed() {
        val snap = recentlyClosed.removeLastOrNull()
        if (snap == null) {
            emit("No recently closed tabs")
            return
        }
        restoreSnapshot(snap, removeFromList = false)
    }

    fun restoreSnapshot(snapshot: TabSnapshot, removeFromList: Boolean = true) {
        if (removeFromList) {
            val index = recentlyClosed.indexOfFirst { it.url == snapshot.url }
            if (index >= 0) recentlyClosed.removeAt(index)
        }
        val tab = newTab(makeActive = true) ?: return
        loadUrl(tab, snapshot.url)
    }

    private fun finishIncognitoSession() {
        if (sessionEnded) return
        sessionEnded = true
        onSessionEnded()
    }

    // ---------------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------------

    fun loadInActiveTab(url: String) {
        val tab = activeTab ?: newTab() ?: return
        loadUrl(tab, url)
    }

    fun openInNewTab(url: String) {
        val tab = newTab(makeActive = true) ?: return
        loadUrl(tab, url)
    }

    fun loadUrl(tab: BrowserTab, target: String) {
        val url = target.trim()
        if (url.isBlank()) return
        tab.destroyed = false
        tab.isHome = false
        tab.url = url
        tab.pendingLoadUrl = null
        tab.title = SecurityManager.hostOf(url).ifBlank { "Loading…" }
        tab.error = null
        tab.progress = 0
        tab.isLoading = true
        val wv = ensureWebView(tab) ?: return
        applyWebSettings(tab, wv)
        wv.loadUrl(url, buildHeaders(settings))
        saveSession()
    }

    private fun navigateTo(tab: BrowserTab, url: String) {
        if (SecurityManager.isHttpUrl(url) || url == "about:blank") {
            loadUrl(tab, url)
            return
        }
        if (SecurityManager.openExternal(activity, url)) return
        val fallback = if (url.startsWith("intent:", true)) SecurityManager.fallbackUrlForIntent(url) else null
        if (fallback != null) {
            loadUrl(tab, fallback)
        } else {
            emit("No app can open this link")
        }
    }

    fun goHome(tab: BrowserTab) {
        tab.isHome = true
        tab.url = ""
        tab.pendingLoadUrl = null
        tab.title = "New Tab"
        tab.error = null
        tab.isLoading = false
        tab.progress = 0
        tab.canGoBack = false
        tab.canGoForward = false
        tab.favicon = null
        tab.faviconBytes = null
        tab.isPopupTab = false
        findState = FindState()
        try {
            tab.webView?.stopLoading()
            tab.webView?.clearHistory()
            tab.webView?.loadUrl("about:blank")
        } catch (_: Exception) {
        }
        saveSession()
    }

    fun goBack(tab: BrowserTab): Boolean {
        val wv = tab.webView ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun goForward(tab: BrowserTab) {
        val wv = tab.webView ?: return
        if (wv.canGoForward()) wv.goForward()
    }

    fun reload(tab: BrowserTab) {
        if (tab.isHome) return
        tab.error = null
        val wv = tab.webView
        if (wv == null) {
            startPendingLoadIfNeeded(tab)
        } else {
            tab.isLoading = true
            wv.reload()
        }
    }

    fun stopLoading(tab: BrowserTab) {
        tab.webView?.stopLoading()
        tab.isLoading = false
    }

    fun retry(tab: BrowserTab) {
        tab.error = null
        if (tab.isHome) return
        val wv = tab.webView
        if (wv != null && tab.url.isNotBlank()) {
            tab.isLoading = true
            tab.progress = 0
            wv.loadUrl(tab.url, buildHeaders(settings))
        } else {
            startPendingLoadIfNeeded(tab)
        }
    }

    fun setDesktopMode(tab: BrowserTab, enabled: Boolean) {
        tab.desktopMode = enabled
        val wv = tab.webView
        if (wv != null) {
            applyWebSettings(tab, wv)
            if (!tab.isHome && !tab.isLoading) {
                try {
                    wv.reload()
                } catch (_: Exception) {
                }
            }
        }
        emit(if (enabled) "Desktop site enabled" else "Desktop site disabled")
    }

    fun toggleDesktopMode() {
        val tab = activeTab ?: return
        setDesktopMode(tab, !tab.desktopMode)
    }

    private fun buildHeaders(settings: BrowserSettings): Map<String, String> =
        if (settings.doNotTrack) mapOf("DNT" to "1", "Sec-GPC" to "1") else emptyMap()

    // ---------------------------------------------------------------------
    // WebView creation and configuration
    // ---------------------------------------------------------------------

    private fun startPendingLoadIfNeeded(tab: BrowserTab) {
        if (tab.webView == null && tab.pendingLoadUrl != null) {
            val wv = ensureWebView(tab) ?: return
            val target = tab.pendingLoadUrl ?: return
            tab.pendingLoadUrl = null
            tab.isLoading = true
            tab.url = target
            tab.isHome = false
            wv.loadUrl(target, buildHeaders(settings))
        }
    }

    /** Used by the Compose WebView host. */
    fun provideWebView(tab: BrowserTab): WebView? {
        if (tab.destroyed) return null
        if (tab.webView == null && !tab.isHome && tab.pendingLoadUrl != null) {
            startPendingLoadIfNeeded(tab)
        }
        return tab.webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applyWebSettings(tab: BrowserTab, wv: WebView) {
        val s = settings
        try {
            wv.settings.apply {
                javaScriptEnabled = s.javaScriptEnabled
                javaScriptCanOpenWindowsAutomatically = !s.popupBlocking
                domStorageEnabled = s.websiteStorage
                databaseEnabled = s.websiteStorage
                loadsImagesAutomatically = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                mediaPlaybackRequiresUserGesture = false
                textZoom = s.fontSize.zoom
                cacheMode = WebSettings.LOAD_DEFAULT
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                setSupportMultipleWindows(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSafeBrowsingEnabled(s.safeBrowsing)
                userAgentString = if (tab.desktopMode) desktopUserAgent else mobileUserAgent
            }
        } catch (_: Exception) {
        }
        try {
            CookieManager.getInstance().setAcceptCookie(s.cookiesEnabled)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, s.thirdPartyCookies && s.cookiesEnabled)
        } catch (_: Exception) {
        }
        try {
            wv.setLayerType(
                if (s.hardwareAcceleration) View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_SOFTWARE,
                null
            )
        } catch (_: Exception) {
        }
    }

    private fun ensureWebView(tab: BrowserTab): WebView? {
        if (tab.destroyed) return null
        tab.webView?.let { return it }
        return try {
            val wv = WebView(activity)
            wv.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            applyWebSettings(tab, wv)
            wv.webViewClient = createWebViewClient(tab)
            wv.webChromeClient = createWebChromeClient(tab)
            wv.setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
                handleDownload(tab, url, userAgent, contentDisposition, mimetype, contentLength)
            }
            wv.setOnLongClickListener { handleLongClick(tab, wv) }
            wv.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
                if (isDoneCounting) {
                    findState = findState.copy(current = activeMatchOrdinal, total = numberOfMatches)
                }
            }
            tab.webView = wv
            wv
        } catch (e: Exception) {
            emit("Unable to create browser view")
            null
        }
    }

    private fun updateNavigation(tab: BrowserTab, view: WebView?) {
        try {
            tab.canGoBack = view?.canGoBack() == true
            tab.canGoForward = view?.canGoForward() == true
        } catch (_: Exception) {
        }
    }

    private fun handleDownload(
        tab: BrowserTab,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimetype: String?,
        contentLength: Long
    ) {
        if (!SecurityManager.isHttpUrl(url)) {
            emit("This type of link can't be downloaded")
            return
        }
        if (isIncognito) {
            emit("Downloads are disabled in Incognito mode")
            return
        }
        val dm = downloadManager
        if (dm == null) {
            emit("Downloads are not available")
            return
        }
        dm.requestDownload(
            PendingDownload(
                url = url,
                userAgent = userAgent.ifBlank { mobileUserAgent },
                contentDisposition = contentDisposition,
                mimeType = mimetype ?: "",
                contentLength = contentLength,
                referer = tab.url
            )
        )
    }

    // ---------------------------------------------------------------------
    // WebViewClient
    // ---------------------------------------------------------------------

    private fun createWebViewClient(tab: BrowserTab): WebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val url = request?.url?.toString() ?: return false
            return handleUrlOverride(tab, url)
        }

        @Deprecated("Deprecated in Java")
        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
            return handleUrlOverride(tab, url ?: return false)
        }

        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
            val url = request?.url?.toString() ?: return null
            if (tab.destroyed) return null
            val blocker = adBlocker
            if (settings.adBlockEnabled && blocker != null && request.isForMainFrame != true && blocker.shouldBlock(url)) {
                blocker.recordBlocked()
                return WebResourceResponse(
                    "text/plain",
                    "utf-8",
                    204,
                    "No Content",
                    emptyMap(),
                    ByteArrayInputStream(ByteArray(0))
                )
            }
            return null
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (tab.destroyed || url == null || url == "about:blank" || url.startsWith("data:")) return
            tab.isPopupTab = false
            tab.isHome = false
            tab.url = url
            tab.error = null
            tab.isLoading = true
            tab.progress = maxOf(tab.progress, 5)
            updateNavigation(tab, view)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (tab.destroyed || url == null || url == "about:blank" || url.startsWith("data:")) return
            tab.isHome = false
            tab.url = url
            tab.isLoading = false
            tab.progress = 100
            updateNavigation(tab, view)
            val pageTitle = view?.title?.takeIf { it.isNotBlank() && it != url }
            if (pageTitle != null) tab.title = pageTitle else if (tab.title.isBlank() || tab.title == "Loading…") {
                tab.title = SecurityManager.hostOf(url).ifBlank { url }
            }
            if (tab.error == null && !isIncognito && SecurityManager.isHttpUrl(url)) {
                scope.launch {
                    try {
                        historyManager?.record(url, tab.title, tab.faviconBytes)
                    } catch (_: Exception) {
                    }
                }
            }
            saveSession()
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            if (tab.destroyed || url.isNullOrBlank() || url == "about:blank" || url.startsWith("data:")) return
            if (SecurityManager.isHttpUrl(url)) {
                tab.isHome = false
                tab.url = url
                updateNavigation(tab, view)
                saveSession()
            }
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (tab.destroyed) return
            if (request?.isForMainFrame == true) {
                tab.isLoading = false
                tab.error = makeLoadError(error?.errorCode ?: 0, error?.description?.toString() ?: "")
                tab.progress = 0
            }
        }

        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
            if (tab.destroyed) return
            if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 500) {
                tab.isLoading = false
                tab.error = BrowserError(
                    ErrorType.PAGE_ERROR,
                    "Website error",
                    "The server returned an error (${errorResponse?.statusCode}). Please try again later."
                )
            }
        }

        override fun onReceivedSslError(view: WebView?, handler: android.webkit.SslErrorHandler?, error: android.net.http.SslError?) {
            // Never bypass certificate errors. Cancel first, then decide whether to show the error page.
            handler?.cancel()
            if (tab.destroyed) return
            val failingUrl = error?.url ?: ""
            val isMainFrame = failingUrl.isBlank() ||
                tab.webView?.url == failingUrl ||
                (SecurityManager.isHttpUrl(failingUrl) &&
                    SecurityManager.hostOf(failingUrl) == SecurityManager.hostOf(tab.webView?.url ?: tab.url))
            if (isMainFrame) {
                tab.isLoading = false
                tab.progress = 0
                tab.error = BrowserError(
                    ErrorType.SECURITY,
                    "Connection not secure",
                    "Hyper Browser blocked this page because its security certificate is not trusted. Certificate errors are never bypassed to keep your data safe."
                )
            }
        }
    }

    private fun makeLoadError(code: Int, description: String): BrowserError {
        val online = SecurityManager.isNetworkAvailable(activity)
        return when {
            !online -> BrowserError(
                ErrorType.NO_INTERNET,
                "No internet connection",
                "Check your Wi-Fi or mobile data connection and try again."
            )
            code == WebViewClient.ERROR_HOST_LOOKUP || code == WebViewClient.ERROR_CONNECT -> BrowserError(
                ErrorType.PAGE_ERROR,
                "Website unavailable",
                "Hyper Browser couldn't reach this website. Check the address or your connection and try again."
            )
            code == WebViewClient.ERROR_TIMEOUT -> BrowserError(
                ErrorType.PAGE_ERROR,
                "Connection timed out",
                "The website took too long to respond. Please try again."
            )
            code == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> BrowserError(
                ErrorType.SECURITY,
                "Connection not secure",
                "A secure connection could not be established with this website."
            )
            code == WebViewClient.ERROR_UNSUPPORTED_SCHEME -> BrowserError(
                ErrorType.PAGE_ERROR,
                "Unsupported link",
                "This link uses a protocol that Hyper Browser can't open."
            )
            else -> BrowserError(
                ErrorType.PAGE_ERROR,
                "Page couldn't load",
                description.ifBlank { "Something went wrong while loading this page." }
            )
        }
    }

    private fun handleUrlOverride(tab: BrowserTab, url: String): Boolean {
        if (url.isBlank()) return false
        val scheme = try { Uri.parse(url).scheme?.lowercase() } catch (_: Exception) { null }
        if (url == "about:blank" || scheme == "http" || scheme == "https") return false
        if (scheme == "about") return true
        if (scheme == null) return true
        if (scheme == "javascript" || scheme == "file" || scheme == "content" || scheme == "data" || scheme == "blob") {
            emit("Blocked for your security: ${scheme}: links are not allowed")
            closeBlankPopupIfNeeded(tab)
            return true
        }
        if (SecurityManager.openExternal(activity, url)) {
            closeBlankPopupIfNeeded(tab)
            return true
        }
        if (scheme == "intent") {
            val fallback = SecurityManager.fallbackUrlForIntent(url)
            if (fallback != null) {
                closeBlankPopupIfNeeded(tab)
                loadUrl(tab, fallback)
                return true
            }
        }
        emit("No app can open this link")
        closeBlankPopupIfNeeded(tab)
        return true
    }

    private fun closeBlankPopupIfNeeded(tab: BrowserTab) {
        if (tab.isPopupTab && tab.url.isBlank() && tabs.size > 0) {
            closeTab(tab.id)
        }
    }

    // ---------------------------------------------------------------------
    // WebChromeClient
    // ---------------------------------------------------------------------

    private fun createWebChromeClient(tab: BrowserTab): WebChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            if (tab.destroyed) return
            tab.progress = newProgress.coerceIn(0, 100)
            if (tab.progress >= 100) tab.isLoading = false
            updateNavigation(tab, view)
        }

        override fun onReceivedTitle(view: WebView?, title: String?) {
            if (tab.destroyed || tab.isHome) return
            if (!title.isNullOrBlank() && title != "about:blank") {
                tab.title = title
                saveSession()
            }
        }

        override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
            if (tab.destroyed || icon == null) return
            try {
                tab.favicon = icon.asImageBitmap()
                tab.faviconBytes = FaviconLoader.compress(icon, 64)
            } catch (_: Exception) {
            }
        }

        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            pendingFileChooser?.onReceiveValue(null)
            pendingFileChooser = filePathCallback
            if (filePathCallback == null) return false
            return try {
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                openFileChooser(intent)
                true
            } catch (_: Exception) {
                pendingFileChooser = null
                filePathCallback.onReceiveValue(null)
                emit("Unable to open the file picker")
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest?) {
            if (tab.destroyed || request == null) return
            handleSitePermission(request)
        }

        override fun onPermissionRequestCanceled(request: PermissionRequest?) {
            if (sitePermissionRequest?.request === request) {
                sitePermissionRequest = null
            }
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String?, callback: GeolocationPermissions.Callback?) {
            if (tab.destroyed || callback == null) return
            handleGeolocation(origin ?: "", callback)
        }

        override fun onGeolocationPermissionsHidePrompt() {
            geolocationRequest?.let { req ->
                geolocationRequest = null
                try {
                    req.callback.invoke(req.origin, false, false)
                } catch (_: Exception) {
                }
            }
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (tab.destroyed) {
                callback?.onCustomViewHidden()
                return
            }
            if (fullscreenView != null) {
                callback?.onCustomViewHidden()
                return
            }
            if (view == null) {
                callback?.onCustomViewHidden()
                return
            }
            (view.parent as? ViewGroup)?.removeView(view)
            fullscreenCallback = callback
            fullscreenView = view
            onFullscreenChange(true)
        }

        override fun onHideCustomView() {
            hideFullscreen(notifyCallback = true)
        }

        override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
            if (tab.destroyed) return false
            if (settings.popupBlocking) {
                emit("Pop-up blocked")
                return false
            }
            val result = resultMsg ?: return false
            val popupTab = newTab(makeActive = true) ?: return false
            popupTab.isPopupTab = true
            popupTab.isHome = false
            popupTab.url = ""
            val wv = ensureWebView(popupTab) ?: run {
                closeTab(popupTab.id)
                return false
            }
            val transport = result.obj as? WebView.WebViewTransport ?: run {
                closeTab(popupTab.id)
                return false
            }
            transport.webView = wv
            result.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView?) {
            val target = tabs.firstOrNull { it.webView === window } ?: return
            closeTab(target.id)
        }

        override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
            if (result == null) return false
            jsDialog = JsDialogRequest.Alert(message ?: "", result)
            return true
        }

        override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
            if (result == null) return false
            jsDialog = JsDialogRequest.Confirm(message ?: "", result)
            return true
        }

        override fun onJsPrompt(
            view: WebView?,
            url: String?,
            message: String?,
            defaultValue: String?,
            result: JsPromptResult?
        ): Boolean {
            if (result == null) return false
            jsDialog = JsDialogRequest.Prompt(message ?: "", defaultValue ?: "", result)
            return true
        }
    }

    private fun hideFullscreen(notifyCallback: Boolean) {
        val view = fullscreenView ?: return
        (view.parent as? ViewGroup)?.removeView(view)
        fullscreenView = null
        onFullscreenChange(false)
        val cb = fullscreenCallback
        fullscreenCallback = null
        if (notifyCallback) {
            try {
                cb?.onCustomViewHidden()
            } catch (_: Exception) {
            }
        }
    }

    fun exitFullscreen() {
        hideFullscreen(notifyCallback = true)
    }

    // ---------------------------------------------------------------------
    // Website permissions
    // ---------------------------------------------------------------------

    private fun handleSitePermission(request: PermissionRequest) {
        val origin = request.origin?.toString() ?: ""
        val resources = (request.resources ?: emptyArray()).filter {
            it == PermissionRequest.RESOURCE_VIDEO_CAPTURE || it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
        }
        if (resources.isEmpty()) {
            request.deny()
            return
        }
        val manager = websitePermissionManager
        if (manager == null) {
            sitePermissionRequest = SitePermissionRequest(origin, resources, request)
            return
        }
        scope.launch {
            val cam = manager.getDecision(origin, WebsitePermissionManager.CAMERA)
            val mic = manager.getDecision(origin, WebsitePermissionManager.MICROPHONE)
            val allAllowed = resources.all { res ->
                if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) cam == true else mic == true
            }
            val anyDenied = resources.any { res ->
                if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) cam == false else mic == false
            }
            if (allAllowed) {
                requestOsPermissionsAndGrant(origin, resources, request)
            } else if (anyDenied) {
                request.deny()
            } else {
                sitePermissionRequest = SitePermissionRequest(origin, resources, request)
            }
        }
    }

    fun allowSitePermission() {
        val req = sitePermissionRequest ?: return
        sitePermissionRequest = null
        scope.launch {
            val decisions = req.resources.associate { res ->
                (if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) WebsitePermissionManager.CAMERA
                else WebsitePermissionManager.MICROPHONE) to true
            }
            websitePermissionManager?.setDecisions(req.origin, decisions)
            requestOsPermissionsAndGrant(req.origin, req.resources, req.request)
        }
    }

    fun denySitePermission() {
        val req = sitePermissionRequest ?: return
        sitePermissionRequest = null
        scope.launch {
            val decisions = req.resources.associate { res ->
                (if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) WebsitePermissionManager.CAMERA
                else WebsitePermissionManager.MICROPHONE) to false
            }
            websitePermissionManager?.setDecisions(req.origin, decisions)
            try {
                req.request.deny()
            } catch (_: Exception) {
            }
        }
    }

    private fun requestOsPermissionsAndGrant(origin: String, resources: List<String>, request: PermissionRequest) {
        val osPermissions = mutableListOf<String>()
        if (resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
            osPermissions.add(android.Manifest.permission.CAMERA)
        }
        if (resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
            osPermissions.add(android.Manifest.permission.RECORD_AUDIO)
        }
        val missing = osPermissions.filter { !permissionBridge.hasPermission(activity, it) }
        val grant = { allowed: List<String> ->
            try {
                if (allowed.isEmpty()) request.deny() else request.grant(allowed.toTypedArray())
            } catch (_: Exception) {
            }
        }
        if (missing.isEmpty()) {
            grant(resources)
            return
        }
        permissionBridge.request(missing.toTypedArray()) { result ->
            scope.launch {
                val granted = resources.filter { res ->
                    val perm = if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE) android.Manifest.permission.CAMERA
                    else android.Manifest.permission.RECORD_AUDIO
                    result[perm] == true || permissionBridge.hasPermission(activity, perm)
                }
                if (granted.isEmpty()) emit("Permission denied by device")
                grant(granted)
            }
        }
    }

    private fun handleGeolocation(origin: String, callback: GeolocationPermissions.Callback) {
        val manager = websitePermissionManager
        if (manager == null) {
            geolocationRequest = GeolocationRequest(origin, callback)
            return
        }
        scope.launch {
            when (manager.getDecision(origin, WebsitePermissionManager.LOCATION)) {
                true -> requestLocationAndGrant(origin, callback)
                false -> callback.invoke(origin, false, false)
                null -> geolocationRequest = GeolocationRequest(origin, callback)
            }
        }
    }

    fun allowGeolocation() {
        val req = geolocationRequest ?: return
        geolocationRequest = null
        scope.launch {
            websitePermissionManager?.setDecision(req.origin, WebsitePermissionManager.LOCATION, true)
            requestLocationAndGrant(req.origin, req.callback)
        }
    }

    fun denyGeolocation() {
        val req = geolocationRequest ?: return
        geolocationRequest = null
        scope.launch {
            websitePermissionManager?.setDecision(req.origin, WebsitePermissionManager.LOCATION, false)
            try {
                req.callback.invoke(req.origin, false, false)
            } catch (_: Exception) {
            }
        }
    }

    private fun requestLocationAndGrant(origin: String, callback: GeolocationPermissions.Callback) {
        val perms = arrayOf(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val missing = perms.filter { !permissionBridge.hasPermission(activity, it) }
        if (missing.isEmpty()) {
            callback.invoke(origin, true, false)
            return
        }
        permissionBridge.request(missing.toTypedArray()) { result ->
            val ok = perms.any { result[it] == true || permissionBridge.hasPermission(activity, it) }
            if (!ok) emit("Location permission denied")
            try {
                callback.invoke(origin, ok, false)
            } catch (_: Exception) {
            }
        }
    }

    // ---------------------------------------------------------------------
    // JS dialogs
    // ---------------------------------------------------------------------

    fun confirmJsDialog(input: String? = null) {
        val dialog = jsDialog ?: return
        jsDialog = null
        try {
            when (dialog) {
                is JsDialogRequest.Alert -> dialog.result.confirm()
                is JsDialogRequest.Confirm -> dialog.result.confirm()
                is JsDialogRequest.Prompt -> dialog.result.confirm(input ?: dialog.defaultValue)
            }
        } catch (_: Exception) {
        }
    }

    fun cancelJsDialog() {
        val dialog = jsDialog ?: return
        jsDialog = null
        try {
            when (dialog) {
                is JsDialogRequest.Alert -> dialog.result.cancel()
                is JsDialogRequest.Confirm -> dialog.result.cancel()
                is JsDialogRequest.Prompt -> dialog.result.cancel()
            }
        } catch (_: Exception) {
        }
    }

    // ---------------------------------------------------------------------
    // Long press link / image menu
    // ---------------------------------------------------------------------

    @Suppress("DEPRECATION")
    private fun handleLongClick(tab: BrowserTab, wv: WebView): Boolean {
        val result = wv.hitTestResult ?: return false
        return when (result.type) {
            WebView.HitTestResult.SRC_ANCHOR_TYPE,
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                val url = result.extra
                if (!url.isNullOrBlank()) {
                    contextMenu = TabContextMenu(url, isImage = false)
                    true
                } else {
                    false
                }
            }
            WebView.HitTestResult.IMAGE_TYPE -> {
                val url = result.extra
                if (!url.isNullOrBlank()) {
                    contextMenu = TabContextMenu(url, isImage = true)
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    fun dismissContextMenu() {
        contextMenu = null
    }

    fun openContextLink(openInNewTab: Boolean) {
        val menu = contextMenu ?: return
        contextMenu = null
        val tab = activeTab ?: return
        if (openInNewTab) {
            val fresh = newTab(makeActive = true) ?: return
            loadUrl(fresh, menu.url)
        } else {
            navigateTo(tab, menu.url)
        }
    }

    fun copyContextLink() {
        val menu = contextMenu ?: return
        contextMenu = null
        try {
            val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(if (menu.isImage) "Image URL" else "Link", menu.url))
            emit(if (menu.isImage) "Image URL copied" else "Link copied")
        } catch (_: Exception) {
            emit("Unable to copy link")
        }
    }

    fun shareContextLink() {
        val menu = contextMenu ?: return
        contextMenu = null
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, menu.url)
            }
            activity.startActivity(Intent.createChooser(send, "Share link"))
        } catch (_: Exception) {
            emit("No app available to share")
        }
    }

    fun downloadContextLink() {
        val menu = contextMenu ?: return
        contextMenu = null
        if (isIncognito) {
            emit("Downloads are disabled in Incognito mode")
            return
        }
        val dm = downloadManager ?: return
        val tab = activeTab
        dm.requestDownload(
            PendingDownload(
                url = menu.url,
                userAgent = tab?.webView?.settings?.userAgentString ?: mobileUserAgent,
                mimeType = if (menu.isImage) "image/*" else "",
                referer = tab?.url ?: ""
            )
        )
    }

    // ---------------------------------------------------------------------
    // Find in page / share / print / translate / bookmarks
    // ---------------------------------------------------------------------

    fun startFind() {
        val tab = activeTab
        if (tab == null || tab.isHome) {
            emit("Open a webpage to search within it")
            return
        }
        findState = FindState(active = true)
    }

    fun updateFindQuery(query: String) {
        findState = findState.copy(query = query)
        val wv = activeTab?.webView
        if (query.isBlank()) {
            try {
                wv?.clearMatches()
            } catch (_: Exception) {
            }
            findState = findState.copy(current = 0, total = 0)
        } else {
            try {
                wv?.findAllAsync(query)
            } catch (_: Exception) {
            }
        }
    }

    fun findNext(forward: Boolean) {
        val wv = activeTab?.webView ?: return
        try {
            wv.findNext(forward)
        } catch (_: Exception) {
        }
    }

    fun closeFind() {
        try {
            activeTab?.webView?.clearMatches()
        } catch (_: Exception) {
        }
        findState = FindState()
    }

    fun shareCurrent() {
        val tab = activeTab
        if (tab == null || tab.isHome || tab.url.isBlank()) {
            emit("Open a webpage to share it")
            return
        }
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, tab.displayTitle)
                putExtra(Intent.EXTRA_TEXT, "${tab.displayTitle}\n${tab.url}")
            }
            activity.startActivity(Intent.createChooser(send, "Share page"))
        } catch (_: Exception) {
            emit("No app available to share")
        }
    }

    fun printCurrent(): Boolean {
        val tab = activeTab
        val wv = tab?.webView
        if (tab == null || tab.isHome || wv == null) {
            emit("Open a webpage first")
            return false
        }
        return try {
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val adapter = wv.createPrintDocumentAdapter(tab.displayTitle.ifBlank { "Hyper Browser Page" })
            printManager.print("Hyper Browser - ${tab.displayTitle.ifBlank { "Page" }}", adapter, null)
            true
        } catch (_: Exception) {
            emit("Unable to print this page")
            false
        }
    }

    fun translateCurrent() {
        val tab = activeTab
        if (tab == null || tab.isHome || tab.url.isBlank()) {
            emit("Open a webpage first")
            return
        }
        val lang = Locale.getDefault().language.takeIf { it.isNotBlank() } ?: "en"
        val url = "https://translate.google.com/translate?sl=auto&tl=$lang&u=${Uri.encode(tab.url)}"
        openInNewTab(url)
    }

    suspend fun toggleBookmark(tab: BrowserTab): String {
        val manager = bookmarkManager ?: return "Bookmarks are unavailable"
        if (tab.isHome || !SecurityManager.isHttpUrl(tab.url)) return "Open a webpage to bookmark it"
        return try {
            val existing = manager.findByUrl(tab.url)
            if (existing != null) {
                manager.deleteBookmark(existing)
                "Bookmark removed"
            } else {
                val fav = tab.faviconBytes ?: FaviconLoader.fetchFaviconBytes(activity, tab.url)
                manager.addBookmark(tab.displayTitle, tab.url, null, fav)
                "Bookmark added"
            }
        } catch (_: Exception) {
            "Unable to update bookmark"
        }
    }

    // ---------------------------------------------------------------------
    // Settings, file chooser, host lifecycle
    // ---------------------------------------------------------------------

    fun applySettings(newSettings: BrowserSettings) {
        val desktopChanged = newSettings.desktopModeDefault != lastDefaultDesktopMode
        settings = newSettings
        lastDefaultDesktopMode = newSettings.desktopModeDefault
        try {
            CookieManager.getInstance().setAcceptCookie(newSettings.cookiesEnabled)
        } catch (_: Exception) {
        }
        if (desktopChanged) {
            tabs.forEach { it.desktopMode = newSettings.desktopModeDefault }
        }
        tabs.forEach { tab ->
            val wv = tab.webView ?: return@forEach
            applyWebSettings(tab, wv)
            if (desktopChanged && !tab.isHome && !tab.isLoading) {
                try {
                    wv.reload()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun onFileChooserResult(resultCode: Int, data: Intent?) {
        val callback = pendingFileChooser ?: return
        pendingFileChooser = null
        try {
            val uris = WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            callback.onReceiveValue(uris)
        } catch (_: Exception) {
            callback.onReceiveValue(null)
        }
    }

    fun onHostPause() {
        try {
            activeTab?.webView?.onPause()
        } catch (_: Exception) {
        }
    }

    fun onHostResume() {
        try {
            activeTab?.webView?.onResume()
        } catch (_: Exception) {
        }
    }

    /** Clear cookies, cache and site data for the current process and all live WebViews. */
    fun clearBrowsingData(clearCookies: Boolean, clearCache: Boolean, clearSiteData: Boolean) {
        try {
            tabs.forEach { tab ->
                val wv = tab.webView
                if (wv != null) {
                    if (clearCache) wv.clearCache(true)
                    if (clearSiteData) {
                        wv.clearHistory()
                        wv.clearFormData()
                        try {
                            WebStorage.getInstance().deleteAllData()
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            if (clearCookies) {
                val cm = CookieManager.getInstance()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    cm.removeAllCookies(null)
                }
                cm.flush()
            }
            if (clearCache) {
                try {
                    val probe = tabs.firstOrNull { it.webView != null }?.webView
                    probe?.clearCache(true)
                } catch (_: Exception) {
                }
            }
            if (clearSiteData) {
                try {
                    WebStorage.getInstance().deleteAllData()
                    android.webkit.WebViewDatabase.getInstance(activity).clearFormData()
                    android.webkit.WebViewDatabase.getInstance(activity).clearHttpAuthUsernamePassword()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun destroyWebView(tab: BrowserTab) {
        tab.destroyed = true
        val wv = tab.webView ?: return
        tab.webView = null
        try {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.clearHistory()
            wv.removeAllViews()
            wv.destroy()
        } catch (_: Exception) {
        }
    }

    fun destroy() {
        hideFullscreen(notifyCallback = false)
        try {
            pendingFileChooser?.onReceiveValue(null)
        } catch (_: Exception) {
        }
        pendingFileChooser = null
        cancelJsDialog()
        try {
            sitePermissionRequest?.request?.deny()
        } catch (_: Exception) {
        }
        sitePermissionRequest = null
        geolocationRequest?.let { req ->
            try {
                req.callback.invoke(req.origin, false, false)
            } catch (_: Exception) {
            }
        }
        geolocationRequest = null
        tabs.forEach { destroyWebView(it) }
        tabs.clear()
        activeTabId = null
        scope.cancel()
    }

    private fun saveSession() {
        if (isIncognito) return
        val store = sessionStore ?: return
        val snapshots = tabs.filter { !it.isHome && SecurityManager.isHttpUrl(it.url) }
            .map { TabSnapshot(it.url, it.title.ifBlank { SecurityManager.hostOf(it.url) }) }
        val activeUrl = activeTab?.takeIf { !it.isHome && SecurityManager.isHttpUrl(it.url) }?.url
        val activeIndex = snapshots.indexOfFirst { it.url == activeUrl }.coerceAtLeast(0)
        store.save(snapshots, activeIndex)
    }
}
