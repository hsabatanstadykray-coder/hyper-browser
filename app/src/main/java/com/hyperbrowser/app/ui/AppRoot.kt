package com.hyperbrowser.app.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hyperbrowser.app.AppContainer
import com.hyperbrowser.app.HyperBrowserApp
import com.hyperbrowser.app.MainActivity
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.DeveloperConfig
import com.hyperbrowser.app.data.HomepageOption
import com.hyperbrowser.app.data.StartupBehavior
import com.hyperbrowser.app.manager.BrowserTabManager
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.manager.TabSnapshot
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.HomeScreenShortcut
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

enum class AppDestination { HOME, TABS, DOWNLOADS, BOOKMARKS, MENU, HISTORY, SETTINGS, ABOUT }

@Composable
fun HyperBrowserRoot(
    activity: MainActivity,
    incomingUrl: String?,
    openDownloads: Boolean,
    onUrlConsumed: () -> Unit,
    onDownloadsConsumed: () -> Unit
) {
    val container = remember { (activity.application as HyperBrowserApp).container }
    val settingsOpt by container.preferences.settings.collectAsState(initial = null)
    val settings = settingsOpt
    if (settings == null) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050510)))
        return
    }
    HyperTheme(settings = settings) {
        var splashVisible by rememberSaveable { mutableStateOf(true) }
        if (splashVisible) {
            SplashScreen(onFinished = { splashVisible = false })
        } else {
            AppRoot(
                activity = activity,
                container = container,
                settings = settings,
                incomingUrl = incomingUrl,
                openDownloads = openDownloads,
                onUrlConsumed = onUrlConsumed,
                onDownloadsConsumed = onDownloadsConsumed
            )
        }
    }
}

@Composable
fun AppRoot(
    activity: MainActivity,
    container: AppContainer,
    settings: BrowserSettings,
    incomingUrl: String?,
    openDownloads: Boolean,
    onUrlConsumed: () -> Unit,
    onDownloadsConsumed: () -> Unit
) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun message(text: String) {
        scope.launch {
            try {
                snackbarHostState.showSnackbar(text)
            } catch (_: Exception) {
            }
        }
    }

    // ---------------------------------------------------------------------
    // Permission bridge + file chooser
    // ---------------------------------------------------------------------
    var pendingPermissionCallback by remember { mutableStateOf<((Map<String, Boolean>) -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val callback = pendingPermissionCallback
        pendingPermissionCallback = null
        callback?.invoke(result)
    }
    DisposableEffect(Unit) {
        container.permissionBridge.launcher = { permissions, callback ->
            pendingPermissionCallback = callback
            try {
                permissionLauncher.launch(permissions)
            } catch (_: Exception) {
                pendingPermissionCallback = null
                callback(emptyMap())
            }
        }
        onDispose {
            container.permissionBridge.launcher = null
        }
    }

    val tabManagerRef = remember { arrayOfNulls<BrowserTabManager>(1) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        tabManagerRef[0]?.onFileChooserResult(result.resultCode, result.data)
    }

    // ---------------------------------------------------------------------
    // Tab manager (created once per activity instance)
    // ---------------------------------------------------------------------
    val tabManager = remember {
        val sessions: List<TabSnapshot>
        val activeIndex: Int
        when (settings.startupBehavior) {
            StartupBehavior.RESTORE_TABS -> {
                sessions = container.sessionStore.load()
                activeIndex = container.sessionStore.loadActiveIndex()
            }
            StartupBehavior.LAST_PAGE -> {
                val url = container.sessionStore.loadActiveUrl()
                sessions = if (url != null) listOf(TabSnapshot(url, SecurityManager.hostOf(url))) else emptyList()
                activeIndex = 0
            }
            StartupBehavior.HOME -> {
                sessions = emptyList()
                activeIndex = 0
            }
        }
        BrowserTabManager(
            activity = activity,
            adBlocker = container.adBlocker,
            historyManager = container.history,
            downloadManager = container.downloads,
            bookmarkManager = container.bookmarks,
            websitePermissionManager = container.websitePermissions,
            permissionBridge = container.permissionBridge,
            sessionStore = container.sessionStore,
            isIncognito = false,
            initialSettings = settings,
            initialSessions = sessions,
            initialActiveIndex = activeIndex,
            openFileChooser = { intent ->
                try {
                    fileChooserLauncher.launch(intent)
                } catch (_: Exception) {
                    message("No file picker available")
                }
            }
        ).also { tabManagerRef[0] = it }
    }

    LaunchedEffect(settings) {
        tabManager.applySettings(settings)
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                tabManager.destroy()
            } catch (_: Exception) {
            }
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, tabManager) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> tabManager.onHostPause()
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> tabManager.onHostResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ---------------------------------------------------------------------
    // Flows
    // ---------------------------------------------------------------------
    val downloads by container.downloads.downloads.collectAsStateWithLifecycle(initialValue = emptyList())
    val downloadProgress by container.downloads.progress.collectAsStateWithLifecycle()
    val bookmarks by container.bookmarks.bookmarks.collectAsStateWithLifecycle(initialValue = emptyList())
    val folders by container.bookmarks.folders.collectAsStateWithLifecycle(initialValue = emptyList())
    val history by container.history.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val shortcuts by container.shortcuts.shortcuts.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(Unit) {
        launch {
            try {
                tabManager.events.collect { msg ->
                    try {
                        snackbarHostState.showSnackbar(msg)
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }
        launch {
            try {
                container.downloads.events.collect { msg ->
                    try {
                        snackbarHostState.showSnackbar(msg)
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    // ---------------------------------------------------------------------
    // Navigation state
    // ---------------------------------------------------------------------
    var destination by remember { mutableStateOf(AppDestination.HOME) }
    var detailReturn by remember { mutableStateOf(AppDestination.HOME) }

    fun openUrlInActiveTab(raw: String) {
        val url = raw.trim()
        if (url.isEmpty()) return
        if (!SecurityManager.isHttpUrl(url)) {
            message("This link can't be opened")
            return
        }
        val tab = tabManager.activeTab ?: tabManager.newTab(makeActive = true)
        if (tab == null) {
            message("Unable to open a tab")
            return
        }
        destination = AppDestination.HOME
        tabManager.loadUrl(tab, url)
    }

    fun openUrlInNewTab(raw: String) {
        val url = raw.trim()
        if (!SecurityManager.isHttpUrl(url)) {
            message("This link can't be opened")
            return
        }
        val tab = tabManager.newTab(makeActive = true) ?: return
        destination = AppDestination.HOME
        tabManager.loadUrl(tab, url)
    }

    fun newTabWithHomepage() {
        val tab = tabManager.newTab(makeActive = true) ?: return
        destination = AppDestination.HOME
        when (settings.homepageOption) {
            HomepageOption.GOOGLE -> tabManager.loadUrl(tab, "https://www.google.com")
            HomepageOption.CUSTOM -> {
                val url = settings.customHomepageUrl
                if (SecurityManager.isHttpUrl(url)) tabManager.loadUrl(tab, url)
            }
            HomepageOption.HYPER_HOME -> Unit
        }
    }

    fun launchIncognito() {
        try {
            val intent = Intent(activity, com.hyperbrowser.app.IncognitoActivity::class.java).apply {
                putExtra("theme_mode", settings.themeMode.name)
                putExtra("accent", settings.accent.name)
                putExtra("font_size", settings.fontSize.name)
                putExtra("block_screenshots", settings.incognitoBlockScreenshots)
            }
            activity.startActivity(intent)
        } catch (_: Exception) {
            message("Unable to start Incognito")
        }
    }

    // Incoming intents
    LaunchedEffect(incomingUrl) {
        val raw = incomingUrl?.trim()
        if (raw.isNullOrBlank()) return@LaunchedEffect
        val resolved = if (SecurityManager.isHttpUrl(raw)) raw
        else SecurityManager.resolveInput(raw, settings.searchEngine)
        if (SecurityManager.isHttpUrl(resolved)) {
            val tab = tabManager.newTab(makeActive = true) ?: tabManager.activeTab
            destination = AppDestination.HOME
            if (tab != null) tabManager.loadUrl(tab, resolved)
        } else {
            message("Unsupported link")
        }
        onUrlConsumed()
    }

    LaunchedEffect(openDownloads) {
        if (openDownloads) {
            destination = AppDestination.DOWNLOADS
            onDownloadsConsumed()
        }
    }

    // ---------------------------------------------------------------------
    // System bars + fullscreen
    // ---------------------------------------------------------------------
    val fullscreenView = tabManager.fullscreenView
    SideEffect {
        try {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, view)
            if (fullscreenView != null) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.isAppearanceLightStatusBars = !colors.isDark
                controller.isAppearanceLightNavigationBars = !colors.isDark
            }
        } catch (_: Exception) {
        }
    }

    // ---------------------------------------------------------------------
    // Back handling
    // ---------------------------------------------------------------------
    BackHandler(enabled = true) {
        when {
            container.downloads.pending.value != null -> container.downloads.cancelPending()
            tabManager.sitePermissionRequest != null -> tabManager.denySitePermission()
            tabManager.geolocationRequest != null -> tabManager.denyGeolocation()
            tabManager.contextMenu != null -> tabManager.dismissContextMenu()
            tabManager.jsDialog != null -> tabManager.cancelJsDialog()
            fullscreenView != null -> tabManager.exitFullscreen()
            tabManager.findState.active && destination == AppDestination.HOME -> tabManager.closeFind()
            destination == AppDestination.TABS || destination == AppDestination.DOWNLOADS ||
                destination == AppDestination.BOOKMARKS || destination == AppDestination.MENU -> {
                destination = AppDestination.HOME
            }
            destination == AppDestination.HISTORY || destination == AppDestination.SETTINGS ||
                destination == AppDestination.ABOUT -> {
                destination = detailReturn
            }
            else -> {
                val tab = tabManager.activeTab
                val handled = tab != null && !tab.isHome && tabManager.goBack(tab)
                if (!handled) {
                    if (tab != null && !tab.isHome) {
                        tabManager.goHome(tab)
                    } else {
                        activity.finish()
                    }
                }
            }
        }
    }

    if (fullscreenView != null) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            FullscreenHost(view = fullscreenView, modifier = Modifier.fillMaxSize())
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (destination) {
                        AppDestination.HOME -> {
                            val tab = tabManager.activeTab
                            if (tab == null) {
                                LaunchedEffect(Unit) { tabManager.newTab() }
                            } else if (tab.isHome) {
                                HomeScreen(
                                    tab = tab,
                                    settings = settings,
                                    tabCount = tabManager.tabs.size,
                                    isIncognito = false,
                                    shortcuts = shortcuts,
                                    favorites = bookmarks,
                                    historySearch = { q -> container.history.search(q) },
                                    onNavigate = { url -> openUrlInActiveTab(url) },
                                    onOpenTabs = { destination = AppDestination.TABS },
                                    onOpenSettings = {
                                        detailReturn = AppDestination.HOME
                                        destination = AppDestination.SETTINGS
                                    },
                                    onOpenBookmarks = { destination = AppDestination.BOOKMARKS },
                                    onOpenIncognito = { launchIncognito() },
                                    onLearnMore = { openUrlInNewTab(DeveloperConfig.LEARN_MORE_URL) },
                                    onDismissPromo = {
                                        scope.launch { container.preferences.setShowPromoBanner(false) }
                                    },
                                    onAddShortcut = { name, url, iconKey ->
                                        scope.launch {
                                            try {
                                                container.shortcuts.addShortcut(name, url, iconKey)
                                            } catch (_: Exception) {
                                                message("Unable to add shortcut")
                                            }
                                        }
                                    },
                                    onUpdateShortcut = { shortcut ->
                                        scope.launch {
                                            try {
                                                container.shortcuts.updateShortcut(shortcut)
                                            } catch (_: Exception) {
                                                message("Unable to update shortcut")
                                            }
                                        }
                                    },
                                    onDeleteShortcut = { shortcut ->
                                        scope.launch {
                                            try {
                                                container.shortcuts.deleteShortcut(shortcut)
                                            } catch (_: Exception) {
                                                message("Unable to delete shortcut")
                                            }
                                        }
                                    },
                                    onMoveShortcut = { shortcut, direction ->
                                        scope.launch {
                                            try {
                                                container.shortcuts.moveShortcut(shortcut, direction)
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    onRestoreShortcuts = {
                                        scope.launch {
                                            try {
                                                container.shortcuts.restoreDefaults()
                                                message("Default shortcuts restored")
                                            } catch (_: Exception) {
                                                message("Unable to restore shortcuts")
                                            }
                                        }
                                    },
                                    onMessage = { msg -> message(msg) }
                                )
                            } else {
                                BrowserScreen(
                                    tab = tab,
                                    tabManager = tabManager,
                                    settings = settings,
                                    isIncognito = false,
                                    onOpenMenu = { destination = AppDestination.MENU }
                                )
                            }
                        }

                        AppDestination.TABS -> {
                            TabsScreen(
                                tabs = tabManager.tabs,
                                activeTabId = tabManager.activeTabId,
                                isIncognito = false,
                                recentlyClosed = tabManager.recentlyClosed,
                                onSelect = { id ->
                                    tabManager.activateTab(id)
                                    destination = AppDestination.HOME
                                },
                                onClose = { id -> tabManager.closeTab(id) },
                                onNewTab = { newTabWithHomepage() },
                                onDuplicate = { id ->
                                    tabManager.duplicateTab(id)
                                    destination = AppDestination.HOME
                                },
                                onCloseAll = { tabManager.closeAllTabs() },
                                onRestore = { snapshot ->
                                    tabManager.restoreSnapshot(snapshot)
                                    destination = AppDestination.HOME
                                }
                            )
                        }

                        AppDestination.DOWNLOADS -> {
                            DownloadsScreen(
                                downloads = downloads,
                                progress = downloadProgress,
                                isIncognito = false,
                                onOpen = { record -> container.downloads.open(activity, record) },
                                onShare = { record -> container.downloads.share(activity, record) },
                                onRetry = { record -> container.downloads.retry(record) },
                                onCancel = { record -> container.downloads.cancel(record) },
                                onDelete = { record -> container.downloads.delete(record) },
                                onDeleteAll = { container.downloads.deleteAll() },
                                onOpenFolder = { container.downloads.openFolder(activity) },
                                onBack = { destination = AppDestination.HOME }
                            )
                        }

                        AppDestination.BOOKMARKS -> {
                            BookmarksScreen(
                                bookmarks = bookmarks,
                                folders = folders,
                                onBack = { destination = AppDestination.HOME },
                                onOpen = { bookmark -> openUrlInActiveTab(bookmark.url) },
                                onAdd = { title, url, folderId ->
                                    scope.launch {
                                        try {
                                            val favicon = com.hyperbrowser.app.manager.FaviconLoader
                                                .fetchFaviconBytes(activity, url)
                                            container.bookmarks.addBookmark(title, url, folderId, favicon)
                                            message("Bookmark added")
                                        } catch (_: Exception) {
                                            message("Unable to add bookmark")
                                        }
                                    }
                                },
                                onUpdate = { bookmark ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.updateBookmark(bookmark)
                                            message("Bookmark updated")
                                        } catch (_: Exception) {
                                            message("Unable to update bookmark")
                                        }
                                    }
                                },
                                onDelete = { bookmark ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.deleteBookmark(bookmark)
                                            message("Bookmark removed")
                                        } catch (_: Exception) {
                                            message("Unable to remove bookmark")
                                        }
                                    }
                                },
                                onMove = { bookmark, folderId ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.moveBookmark(bookmark, folderId)
                                            message("Bookmark moved")
                                        } catch (_: Exception) {
                                            message("Unable to move bookmark")
                                        }
                                    }
                                },
                                onAddFolder = { name ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.addFolder(name)
                                            message("Folder created")
                                        } catch (_: Exception) {
                                            message("Unable to create folder")
                                        }
                                    }
                                },
                                onRenameFolder = { folder, name ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.renameFolder(folder, name)
                                            message("Folder renamed")
                                        } catch (_: Exception) {
                                            message("Unable to rename folder")
                                        }
                                    }
                                },
                                onDeleteFolder = { folder ->
                                    scope.launch {
                                        try {
                                            container.bookmarks.deleteFolder(folder)
                                            message("Folder deleted")
                                        } catch (_: Exception) {
                                            message("Unable to delete folder")
                                        }
                                    }
                                }
                            )
                        }

                        AppDestination.MENU -> {
                            MenuScreen(
                                tab = tabManager.activeTab,
                                isIncognito = false,
                                onNewTab = { newTabWithHomepage() },
                                onNewIncognito = { launchIncognito() },
                                onBookmarks = { destination = AppDestination.BOOKMARKS },
                                onHistory = {
                                    detailReturn = AppDestination.MENU
                                    destination = AppDestination.HISTORY
                                },
                                onDownloads = { destination = AppDestination.DOWNLOADS },
                                onSharePage = {
                                    tabManager.shareCurrent()
                                    destination = AppDestination.HOME
                                },
                                onFindInPage = {
                                    destination = AppDestination.HOME
                                    tabManager.startFind()
                                },
                                onTranslatePage = {
                                    tabManager.translateCurrent()
                                    destination = AppDestination.HOME
                                },
                                onToggleDesktopSite = {
                                    tabManager.toggleDesktopMode()
                                    destination = AppDestination.HOME
                                },
                                onAddToHomeScreen = {
                                    val tab = tabManager.activeTab
                                    if (tab == null || tab.isHome || tab.url.isBlank()) {
                                        message("Open a page first")
                                    } else {
                                        val ok = HomeScreenShortcut.add(activity, tab.displayTitle, tab.url)
                                        message(
                                            if (ok) "Shortcut request sent to your launcher"
                                            else "This launcher doesn't support pinned shortcuts"
                                        )
                                    }
                                    destination = AppDestination.HOME
                                },
                                onPrintPage = {
                                    tabManager.printCurrent()
                                    destination = AppDestination.HOME
                                },
                                onSettings = {
                                    detailReturn = AppDestination.MENU
                                    destination = AppDestination.SETTINGS
                                },
                                onAbout = {
                                    detailReturn = AppDestination.MENU
                                    destination = AppDestination.ABOUT
                                }
                            )
                        }

                        AppDestination.HISTORY -> {
                            HistoryScreen(
                                history = history,
                                onBack = { destination = detailReturn },
                                onOpen = { entry -> openUrlInActiveTab(entry.url) },
                                onDelete = { entry ->
                                    scope.launch {
                                        try {
                                            container.history.deleteById(entry.id)
                                        } catch (_: Exception) {
                                        }
                                    }
                                },
                                onClearAll = {
                                    scope.launch {
                                        try {
                                            container.history.clearAll()
                                            message("History cleared")
                                        } catch (_: Exception) {
                                            message("Unable to clear history")
                                        }
                                    }
                                },
                                onClearSince = { since ->
                                    scope.launch {
                                        try {
                                            container.history.clearSince(since)
                                            message("History cleared")
                                        } catch (_: Exception) {
                                            message("Unable to clear history")
                                        }
                                    }
                                }
                            )
                        }

                        AppDestination.SETTINGS -> {
                            SettingsScreen(
                                container = container,
                                settings = settings,
                                onBack = { destination = detailReturn },
                                onClearBrowsingData = { cookies, cache, siteData ->
                                    tabManager.clearBrowsingData(cookies, cache, siteData)
                                    message("Browsing data cleared")
                                },
                                onOpenNotificationSettings = {
                                    try {
                                        val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(AndroidSettings.EXTRA_APP_PACKAGE, activity.packageName)
                                        }
                                        activity.startActivity(intent)
                                    } catch (_: Exception) {
                                        message("Unable to open notification settings")
                                    }
                                },
                                onMessage = { msg -> message(msg) }
                            )
                        }

                        AppDestination.ABOUT -> {
                            AboutScreen(
                                settings = settings,
                                onBack = { destination = detailReturn },
                                onOpenUrl = { url -> openUrlInNewTab(url) },
                                onMessage = { msg -> message(msg) }
                            )
                        }
                    }
                }

                val bottomItems = listOf(
                    BottomNavItem("Home", Icons.Default.Home),
                    BottomNavItem("Tabs", Icons.Default.Tab, tabManager.tabs.size),
                    BottomNavItem("Downloads", Icons.Default.Download),
                    BottomNavItem("Bookmarks", Icons.Default.Bookmark),
                    BottomNavItem("Menu", Icons.Default.Menu)
                )
                val selectedIndex = when (destination) {
                    AppDestination.HOME -> 0
                    AppDestination.TABS -> 1
                    AppDestination.DOWNLOADS -> 2
                    AppDestination.BOOKMARKS -> 3
                    else -> 4
                }
                HyperBottomBar(
                    items = bottomItems,
                    selectedIndex = selectedIndex,
                    onSelect = { index ->
                        when (index) {
                            0 -> {
                                if (destination != AppDestination.HOME) {
                                    destination = AppDestination.HOME
                                } else {
                                    val tab = tabManager.activeTab
                                    if (tab != null && !tab.isHome) tabManager.goHome(tab)
                                }
                            }
                            1 -> destination = AppDestination.TABS
                            2 -> destination = AppDestination.DOWNLOADS
                            3 -> destination = AppDestination.BOOKMARKS
                            4 -> destination = AppDestination.MENU
                        }
                    }
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 84.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    }

    // Global dialogs
    JsDialogHost(tabManager)
    SitePermissionDialogHost(tabManager)
    GeolocationDialogHost(tabManager)
    ContextMenuDialogHost(tabManager)
    PendingDownloadDialog(container)
}
