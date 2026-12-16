package com.hyperbrowser.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.hyperbrowser.app.data.AccentStyle
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.FontSizeOption
import com.hyperbrowser.app.data.ThemeMode
import com.hyperbrowser.app.manager.BrowserTabManager
import com.hyperbrowser.app.manager.IncognitoManager
import com.hyperbrowser.app.manager.PermissionBridge
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.AppDestination
import com.hyperbrowser.app.ui.AppRoot
import com.hyperbrowser.app.ui.BookmarksScreen
import com.hyperbrowser.app.ui.BottomNavItem
import com.hyperbrowser.app.ui.BrowserScreen
import com.hyperbrowser.app.ui.ContextMenuDialogHost
import com.hyperbrowser.app.ui.DownloadsScreen
import com.hyperbrowser.app.ui.EmptyState
import com.hyperbrowser.app.ui.FullscreenHost
import com.hyperbrowser.app.ui.GeolocationDialogHost
import com.hyperbrowser.app.ui.HyperBottomBar
import com.hyperbrowser.app.ui.HyperTopBar
import com.hyperbrowser.app.ui.HomeScreen
import com.hyperbrowser.app.ui.JsDialogHost
import com.hyperbrowser.app.ui.MenuScreen
import com.hyperbrowser.app.ui.SitePermissionDialogHost
import com.hyperbrowser.app.ui.TabsScreen
import com.hyperbrowser.app.ui.AboutScreen
import com.hyperbrowser.app.ui.theme.HyperTheme
import com.hyperbrowser.app.util.HomeScreenShortcut
import com.hyperbrowser.app.util.defaultShortcutList
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class IncognitoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        IncognitoManager.prepareProcess(applicationContext)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val accent = runCatching {
            AccentStyle.valueOf(intent.getStringExtra("accent") ?: "")
        }.getOrDefault(AccentStyle.PURPLE)
        val themeMode = runCatching {
            ThemeMode.valueOf(intent.getStringExtra("theme_mode") ?: "")
        }.getOrDefault(ThemeMode.DARK)
        val fontSize = runCatching {
            FontSizeOption.valueOf(intent.getStringExtra("font_size") ?: "")
        }.getOrDefault(FontSizeOption.MEDIUM)
        val blockScreenshots = intent.getBooleanExtra("block_screenshots", true)

        if (blockScreenshots) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        val settings = BrowserSettings(
            themeMode = themeMode,
            accent = accent,
            fontSize = fontSize,
            incognitoBlockScreenshots = blockScreenshots
        )

        setContent {
            HyperTheme(settings = settings) {
                IncognitoRoot(activity = this, settings = settings)
            }
        }
    }
}

@Composable
private fun IncognitoRoot(activity: IncognitoActivity, settings: BrowserSettings) {
    var showOnboarding by rememberSaveable { mutableStateOf(true) }
    if (showOnboarding) {
        IncognitoOnboarding(
            onStart = { showOnboarding = false },
            onCancel = { activity.finish() }
        )
    } else {
        IncognitoSession(activity = activity, settings = settings)
    }
}

@Composable
private fun IncognitoOnboarding(onStart: () -> Unit, onCancel: () -> Unit) {
    val colors = HyperTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF050510), Color(0xFF170A2E), Color(0xFF050510)))
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(26.dp))
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF8B20FF).copy(alpha = 0.45f), Color(0xFF176BFF).copy(alpha = 0.12f))
                        )
                    )
                    .border(1.dp, Color(0xFF8B20FF).copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_incognito),
                    contentDescription = null,
                    modifier = Modifier.size(82.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Hyper Incognito",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "A private session that leaves no history on this device.",
                color = Color(0xFFA9A9C4),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(22.dp))

            IncognitoFeatureRow(
                icon = Icons.Default.VisibilityOff,
                title = "History stays off",
                text = "Pages you visit in Incognito never appear in your history, and form data isn't saved."
            )
            Spacer(Modifier.height(10.dp))
            IncognitoFeatureRow(
                icon = Icons.Default.Lock,
                title = "Wiped when you leave",
                text = "Cookies, cache and site data from this session are cleared the moment you close it."
            )
            Spacer(Modifier.height(10.dp))
            IncognitoFeatureRow(
                icon = Icons.Default.Download,
                title = "Downloads are disabled",
                text = "Private tabs don't save files to your device or download history."
            )

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFFFF426A).copy(alpha = 0.11f))
                    .border(1.dp, Color(0xFFFF426A).copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFF426A),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Incognito is not anonymity",
                        color = Color(0xFFFF6B8A),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Websites you visit, your employer, your school and your internet provider can still see your activity. Incognito only prevents this device from saving your session.",
                        color = Color(0xFFD7B6C4),
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            com.hyperbrowser.app.ui.GradientButton(
                text = "Start Incognito Browsing",
                onClick = onStart,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onCancel) {
                Text("Cancel", color = Color(0xFFA9A9C4), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@Composable
private fun IncognitoFeatureRow(icon: ImageVector, title: String, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF191936).copy(alpha = 0.92f))
            .border(1.dp, Color(0x1FFFFFFF), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF8B20FF).copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFC58BFF),
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(text = text, color = Color(0xFFA9A9C4), fontSize = 11.5.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun IncognitoNoticeScreen(
    title: String,
    icon: ImageVector,
    heading: String,
    message: String,
    onBack: () -> Unit
) {
    val colors = HyperTheme.colors
    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        HyperTopBar(title = title, onBack = onBack)
        EmptyState(
            icon = icon,
            title = heading,
            message = message,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun IncognitoSession(activity: IncognitoActivity, settings: BrowserSettings) {
    val colors = HyperTheme.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var closing by remember { mutableStateOf(false) }

    fun message(text: String) {
        scope.launch {
            try {
                snackbarHostState.showSnackbar(text)
            } catch (_: Exception) {
            }
        }
    }

    // Permission bridge for camera / microphone / location in this process
    var pendingPermissionCallback by remember { mutableStateOf<((Map<String, Boolean>) -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val callback = pendingPermissionCallback
        pendingPermissionCallback = null
        callback?.invoke(result)
    }
    val bridge = remember { PermissionBridge() }
    DisposableEffect(Unit) {
        bridge.launcher = { permissions, callback ->
            pendingPermissionCallback = callback
            try {
                permissionLauncher.launch(permissions)
            } catch (_: Exception) {
                pendingPermissionCallback = null
                callback(emptyMap())
            }
        }
        onDispose { bridge.launcher = null }
    }

    val tabManagerRef = remember { arrayOfNulls<BrowserTabManager>(1) }
    val closeRef = remember { arrayOfNulls<() -> Unit>(1) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        tabManagerRef[0]?.onFileChooserResult(result.resultCode, result.data)
    }

    val tabManager = remember {
        BrowserTabManager(
            activity = activity,
            preferences = null,
            adBlocker = null,
            historyManager = null,
            downloadManager = null,
            bookmarkManager = null,
            websitePermissionManager = null,
            permissionBridge = bridge,
            sessionStore = null,
            isIncognito = true,
            initialSettings = settings,
            openFileChooser = { intent ->
                try {
                    fileChooserLauncher.launch(intent)
                } catch (_: Exception) {
                    message("No file picker available")
                }
            },
            onSessionEnded = {
                closeRef[0]?.invoke()
            }
        ).also { tabManagerRef[0] = it }
    }

    fun closeSession() {
        if (closing) return
        closing = true
        try {
            tabManager.destroy()
        } catch (_: Exception) {
        }
        scope.launch {
            try {
                IncognitoManager.clearSession(activity)
            } catch (_: Exception) {
            }
            activity.finish()
        }
    }
    closeRef[0] = { closeSession() }

    DisposableEffect(Unit) {
        onDispose {
            try {
                if (!closing) {
                    tabManager.destroy()
                }
            } catch (_: Exception) {
            }
        }
    }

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
    }

    val defaultShortcuts = remember { defaultShortcutList() }
    var destination by remember { mutableStateOf(AppDestination.HOME) }

    fun openUrl(raw: String, newTab: Boolean) {
        val url = raw.trim()
        if (!SecurityManager.isHttpUrl(url)) {
            message("This link can't be opened")
            return
        }
        val tab = if (newTab) tabManager.newTab(makeActive = true) else (tabManager.activeTab ?: tabManager.newTab(makeActive = true))
        if (tab == null) {
            message("Unable to open a tab")
            return
        }
        destination = AppDestination.HOME
        tabManager.loadUrl(tab, url)
    }

    val fullscreenView = tabManager.fullscreenView
    SideEffect {
        try {
            val controller = WindowCompat.getInsetsController(activity.window, view)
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

    BackHandler(enabled = true) {
        when {
            closing -> Unit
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
            destination == AppDestination.ABOUT || destination == AppDestination.HISTORY -> {
                destination = AppDestination.MENU
            }
            else -> {
                val tab = tabManager.activeTab
                val handled = tab != null && !tab.isHome && tabManager.goBack(tab)
                if (handled) {
                    // stayed in page
                } else if (tab != null && !tab.isHome) {
                    tabManager.goHome(tab)
                } else {
                    closeSession()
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
                                    isIncognito = true,
                                    shortcuts = defaultShortcuts,
                                    favorites = emptyList(),
                                    historySearch = { emptyList() },
                                    onNavigate = { url -> openUrl(url, newTab = false) },
                                    onOpenTabs = { destination = AppDestination.TABS },
                                    onOpenSettings = {},
                                    onOpenBookmarks = {},
                                    onOpenIncognito = {},
                                    onLearnMore = {},
                                    onDismissPromo = {},
                                    onAddShortcut = { _, _, _ -> message("Shortcuts can't be changed in Incognito mode") },
                                    onUpdateShortcut = { message("Shortcuts can't be changed in Incognito mode") },
                                    onDeleteShortcut = { message("Shortcuts can't be changed in Incognito mode") },
                                    onMoveShortcut = { _, _ -> message("Shortcuts can't be changed in Incognito mode") },
                                    onRestoreShortcuts = { message("Shortcuts can't be changed in Incognito mode") },
                                    onMessage = { msg -> message(msg) }
                                )
                            } else {
                                BrowserScreen(
                                    tab = tab,
                                    tabManager = tabManager,
                                    settings = settings,
                                    isIncognito = true,
                                    onOpenMenu = { destination = AppDestination.MENU }
                                )
                            }
                        }

                        AppDestination.TABS -> {
                            TabsScreen(
                                tabs = tabManager.tabs,
                                activeTabId = tabManager.activeTabId,
                                isIncognito = true,
                                recentlyClosed = emptyList(),
                                onSelect = { id ->
                                    tabManager.activateTab(id)
                                    destination = AppDestination.HOME
                                },
                                onClose = { id -> tabManager.closeTab(id) },
                                onNewTab = {
                                    tabManager.newTab(makeActive = true)
                                    destination = AppDestination.HOME
                                },
                                onDuplicate = { id ->
                                    tabManager.duplicateTab(id)
                                    destination = AppDestination.HOME
                                },
                                onCloseAll = { tabManager.closeAllTabs() },
                                onRestore = {},
                                onCloseIncognito = { closeSession() }
                            )
                        }

                        AppDestination.DOWNLOADS -> {
                            DownloadsScreen(
                                downloads = emptyList(),
                                progress = emptyMap(),
                                isIncognito = true,
                                onOpen = {},
                                onShare = {},
                                onRetry = {},
                                onCancel = {},
                                onDelete = {},
                                onDeleteAll = {},
                                onOpenFolder = {},
                                onBack = { destination = AppDestination.HOME }
                            )
                        }

                        AppDestination.BOOKMARKS -> {
                            IncognitoNoticeScreen(
                                title = "Bookmarks",
                                icon = Icons.Default.Bookmark,
                                heading = "Bookmarks are off in Incognito",
                                message = "Incognito keeps no bookmarks and doesn't change your saved pages. Leave Incognito to view or edit bookmarks.",
                                onBack = { destination = AppDestination.HOME }
                            )
                        }

                        AppDestination.HISTORY -> {
                            IncognitoNoticeScreen(
                                title = "History",
                                icon = Icons.Default.History,
                                heading = "No history in Incognito",
                                message = "Pages you visit in Incognito are never added to history. Your normal browsing history is untouched.",
                                onBack = { destination = AppDestination.MENU }
                            )
                        }

                        AppDestination.MENU -> {
                            MenuScreen(
                                tab = tabManager.activeTab,
                                isIncognito = true,
                                onNewTab = {
                                    tabManager.newTab(makeActive = true)
                                    destination = AppDestination.HOME
                                },
                                onNewIncognito = {
                                    tabManager.newTab(makeActive = true)
                                    destination = AppDestination.HOME
                                },
                                onBookmarks = { destination = AppDestination.BOOKMARKS },
                                onHistory = { destination = AppDestination.HISTORY },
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
                                onSettings = { message("Settings are unavailable in Incognito") },
                                onAbout = { destination = AppDestination.ABOUT },
                                onCloseIncognito = { closeSession() }
                            )
                        }

                        AppDestination.ABOUT -> {
                            AboutScreen(
                                settings = settings,
                                onBack = { destination = AppDestination.MENU },
                                onOpenUrl = { url -> openUrl(url, newTab = true) },
                                onMessage = { msg -> message(msg) }
                            )
                        }

                        AppDestination.SETTINGS -> {
                            destination = AppDestination.HOME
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

    JsDialogHost(tabManager)
    SitePermissionDialogHost(tabManager)
    GeolocationDialogHost(tabManager)
    ContextMenuDialogHost(tabManager)
}
