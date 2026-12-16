package com.hyperbrowser.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.hyperbrowser.app.AppContainer
import com.hyperbrowser.app.data.AccentStyle
import com.hyperbrowser.app.data.BrowserSettings
import com.hyperbrowser.app.data.DownloadLocation
import com.hyperbrowser.app.data.FontSizeOption
import com.hyperbrowser.app.data.HomepageOption
import com.hyperbrowser.app.data.SearchEngine
import com.hyperbrowser.app.data.StartupBehavior
import com.hyperbrowser.app.data.ThemeMode
import com.hyperbrowser.app.data.WallpaperStyle
import com.hyperbrowser.app.manager.SecurityManager
import com.hyperbrowser.app.ui.theme.HyperTheme
import kotlinx.coroutines.launch

data class PickerState(
    val title: String,
    val options: List<Pair<String, String>>,
    val selected: String?,
    val onPick: (String) -> Unit
)

data class TextInputState(
    val title: String,
    val initial: String,
    val hint: String,
    val onSave: (String) -> Unit
)

@Composable
fun SettingsScreen(
    container: AppContainer,
    settings: BrowserSettings,
    onBack: () -> Unit,
    onClearBrowsingData: (cookies: Boolean, cache: Boolean, siteData: Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onMessage: (String) -> Unit
) {
    val colors = HyperTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = container.preferences

    var picker by remember { mutableStateOf<PickerState?>(null) }
    var textInput by remember { mutableStateOf<TextInputState?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var showPermissions by remember { mutableStateOf(false) }
    var confirmClearData by remember { mutableStateOf(false) }

    val blockedCount by container.adBlocker.blockedCount.collectAsState()
    val permissionEntries by container.websitePermissions.entries.collectAsState(initial = emptyList())

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            val name = try {
                DocumentFile.fromTreeUri(context, uri)?.name
            } catch (_: Exception) {
                null
            } ?: "Selected folder"
            scope.launch {
                prefs.setDownloadTree(uri.toString(), name)
                prefs.setDownloadLocation(DownloadLocation.CUSTOM_FOLDER)
            }
            onMessage("Download folder set to $name")
        }
    }

    fun pick(
        title: String,
        options: List<Pair<String, String>>,
        selected: String?,
        onPick: (String) -> Unit
    ) {
        picker = PickerState(title, options, selected, onPick)
    }

    val webViewLabel = remember {
        try {
            val ua = android.webkit.WebSettings.getDefaultUserAgent(context)
            Regex("Chrome/([0-9.]+)").find(ua)?.groupValues?.getOrNull(1)?.let { "Chrome $it" }
                ?: "System WebView"
        } catch (_: Exception) {
            "System WebView"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            HyperTopBar(
                title = "Settings",
                subtitle = "Personalise and secure Hyper Browser",
                onBack = onBack
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                // -----------------------------------------------------------------
                SectionLabel("General")
                SettingsCard {
                    SettingChoiceRow(
                        title = "Search engine",
                        subtitle = "Used for searches and suggestions",
                        value = settings.searchEngine.label,
                        icon = Icons.Default.Search,
                        onClick = {
                            pick(
                                "Search engine",
                                SearchEngine.values().map { it.name to it.label },
                                settings.searchEngine.name
                            ) { key ->
                                runCatching { SearchEngine.valueOf(key) }.getOrNull()?.let { engine ->
                                    scope.launch { prefs.setSearchEngine(engine) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Search suggestions",
                        subtitle = "Live suggestions as you type",
                        checked = settings.searchSuggestions,
                        onChange = { v -> scope.launch { prefs.setSearchSuggestions(v) } }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Homepage",
                        subtitle = "What a new tab opens with",
                        value = settings.homepageOption.label,
                        icon = Icons.Default.Home,
                        onClick = {
                            pick(
                                "Homepage",
                                HomepageOption.values().map { it.name to it.label },
                                settings.homepageOption.name
                            ) { key ->
                                runCatching { HomepageOption.valueOf(key) }.getOrNull()?.let { option ->
                                    scope.launch { prefs.setHomepageOption(option) }
                                }
                            }
                        }
                    )
                    if (settings.homepageOption == HomepageOption.CUSTOM) {
                        SettingsDivider()
                        SettingChoiceRow(
                            title = "Custom homepage URL",
                            subtitle = "Address opened by new tabs",
                            value = settings.customHomepageUrl.ifBlank { "Not set" },
                            icon = Icons.Default.Language,
                            onClick = {
                                textInput = TextInputState(
                                    title = "Custom homepage URL",
                                    initial = settings.customHomepageUrl,
                                    hint = "https://example.com"
                                ) { raw ->
                                    val url = normalizeSettingUrl(raw)
                                    if (url == null) {
                                        onMessage("Enter a valid website address")
                                    } else {
                                        scope.launch { prefs.setCustomHomepageUrl(url) }
                                        onMessage("Homepage updated")
                                    }
                                }
                            }
                        )
                    }
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "On startup",
                        subtitle = "What Hyper Browser opens when launched",
                        value = settings.startupBehavior.label,
                        onClick = {
                            pick(
                                "On startup",
                                StartupBehavior.values().map { it.name to it.label },
                                settings.startupBehavior.name
                            ) { key ->
                                runCatching { StartupBehavior.valueOf(key) }.getOrNull()?.let { option ->
                                    scope.launch { prefs.setStartupBehavior(option) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Show full URL",
                        subtitle = "Display the complete address in the address bar",
                        checked = settings.showFullUrl,
                        onChange = { v -> scope.launch { prefs.setShowFullUrl(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Show security indicator",
                        subtitle = "Lock icon for HTTPS and site icon otherwise",
                        checked = settings.showSecurityIndicator,
                        onChange = { v -> scope.launch { prefs.setShowSecurityIndicator(v) } }
                    )
                }

                // -----------------------------------------------------------------
                SectionLabel("Appearance")
                SettingsCard {
                    SettingChoiceRow(
                        title = "Theme",
                        subtitle = "Dark, light or follow your system",
                        value = settings.themeMode.label,
                        icon = Icons.Default.Palette,
                        onClick = {
                            pick(
                                "Theme",
                                ThemeMode.values().map { it.name to it.label },
                                settings.themeMode.name
                            ) { key ->
                                runCatching { ThemeMode.valueOf(key) }.getOrNull()?.let { mode ->
                                    scope.launch { prefs.setThemeMode(mode) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Accent color",
                        subtitle = "Neon glow used across the interface",
                        value = settings.accent.label,
                        onClick = {
                            pick(
                                "Accent color",
                                AccentStyle.values().map { it.name to it.label },
                                settings.accent.name
                            ) { key ->
                                runCatching { AccentStyle.valueOf(key) }.getOrNull()?.let { accent ->
                                    scope.launch { prefs.setAccent(accent) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Wallpaper",
                        subtitle = "Home screen background",
                        value = settings.wallpaper.label,
                        onClick = {
                            pick(
                                "Wallpaper",
                                WallpaperStyle.values().map { it.name to it.label },
                                settings.wallpaper.name
                            ) { key ->
                                runCatching { WallpaperStyle.valueOf(key) }.getOrNull()?.let { wallpaper ->
                                    scope.launch { prefs.setWallpaper(wallpaper) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Font size",
                        subtitle = "Text zoom for web pages",
                        value = settings.fontSize.label,
                        onClick = {
                            pick(
                                "Font size",
                                FontSizeOption.values().map { it.name to "${it.label} (${it.zoom}%)" },
                                settings.fontSize.name
                            ) { key ->
                                runCatching { FontSizeOption.valueOf(key) }.getOrNull()?.let { size ->
                                    scope.launch { prefs.setFontSize(size) }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Show shortcuts",
                        subtitle = "Quick site shortcuts on the home screen",
                        checked = settings.showShortcuts,
                        onChange = { v -> scope.launch { prefs.setShowShortcuts(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Show Quick Access",
                        subtitle = "Your bookmarked favorites on the home screen",
                        checked = settings.showQuickAccess,
                        onChange = { v -> scope.launch { prefs.setShowQuickAccess(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Show promo banner",
                        subtitle = "Feature banner on the home screen",
                        checked = settings.showPromoBanner,
                        onChange = { v -> scope.launch { prefs.setShowPromoBanner(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Compact toolbar",
                        subtitle = "Slimmer browser toolbar for more page space",
                        checked = settings.compactToolbar,
                        onChange = { v -> scope.launch { prefs.setCompactToolbar(v) } }
                    )
                }

                // -----------------------------------------------------------------
                SectionLabel("Privacy & Security")
                SettingsCard {
                    SettingToggleRow(
                        title = "JavaScript",
                        subtitle = "Allow websites to run scripts",
                        checked = settings.javaScriptEnabled,
                        icon = Icons.Default.Lock,
                        onChange = { v -> scope.launch { prefs.setJavaScriptEnabled(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Cookies",
                        subtitle = "Allow sites to store cookies",
                        checked = settings.cookiesEnabled,
                        onChange = { v -> scope.launch { prefs.setCookiesEnabled(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Third-party cookies",
                        subtitle = "Cookies from embedded content",
                        checked = settings.thirdPartyCookies,
                        onChange = { v -> scope.launch { prefs.setThirdPartyCookies(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Website storage",
                        subtitle = "Local storage and databases for sites",
                        checked = settings.websiteStorage,
                        onChange = { v -> scope.launch { prefs.setWebsiteStorage(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Do Not Track",
                        subtitle = "Ask sites not to track your browsing",
                        checked = settings.doNotTrack,
                        onChange = { v -> scope.launch { prefs.setDoNotTrack(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Safe Browsing",
                        subtitle = "Warn about dangerous websites",
                        checked = settings.safeBrowsing,
                        onChange = { v -> scope.launch { prefs.setSafeBrowsing(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Block pop-ups",
                        subtitle = "Stop sites opening windows automatically",
                        checked = settings.popupBlocking,
                        onChange = { v -> scope.launch { prefs.setPopupBlocking(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Block Incognito screenshots",
                        subtitle = "Hide Incognito previews in the recent apps switcher",
                        checked = settings.incognitoBlockScreenshots,
                        onChange = { v -> scope.launch { prefs.setIncognitoBlockScreenshots(v) } }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Website permissions",
                        subtitle = "Camera, microphone and location decisions",
                        value = if (permissionEntries.isEmpty()) "No sites" else "${permissionEntries.size} sites",
                        icon = Icons.Default.Shield,
                        onClick = { showPermissions = true }
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clear browsing data",
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        NeonOutlineButton(
                            text = "Clear…",
                            onClick = { confirmClearData = true },
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }

                // -----------------------------------------------------------------
                SectionLabel("Ad Blocker")
                SettingsCard {
                    SettingToggleRow(
                        title = "Block ads & trackers",
                        subtitle = "Stops requests to known advertising and tracking hosts",
                        checked = settings.adBlockEnabled,
                        icon = Icons.Default.Shield,
                        onChange = { v -> scope.launch { prefs.setAdBlockEnabled(v) } }
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blocked this session",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "$blockedCount requests stopped",
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        NeonOutlineButton(
                            text = "Reset",
                            onClick = {
                                container.adBlocker.resetCounter()
                                onMessage("Ad blocker counter reset")
                            },
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }

                // -----------------------------------------------------------------
                SectionLabel("Notifications")
                SettingsCard {
                    SettingToggleRow(
                        title = "Download notifications",
                        subtitle = "Notify me when downloads finish or fail",
                        checked = settings.downloadNotifications,
                        icon = Icons.Default.Notifications,
                        onChange = { v -> scope.launch { prefs.setDownloadNotifications(v) } }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "System notification settings",
                        subtitle = "Manage Android notification permission and channels",
                        value = "Open",
                        onClick = onOpenNotificationSettings
                    )
                }

                // -----------------------------------------------------------------
                SectionLabel("Downloads")
                SettingsCard {
                    SettingToggleRow(
                        title = "Ask before downloading",
                        subtitle = "Confirm file name and location before each download",
                        checked = settings.askBeforeDownload,
                        icon = Icons.Default.Download,
                        onChange = { v -> scope.launch { prefs.setAskBeforeDownload(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Wi-Fi only downloads",
                        subtitle = "Wait for an unmetered connection before downloading",
                        checked = settings.wifiOnlyDownloads,
                        onChange = { v -> scope.launch { prefs.setWifiOnlyDownloads(v) } }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Download location",
                        subtitle = "Where downloaded files are saved",
                        value = settings.downloadLocation.label,
                        onClick = {
                            pick(
                                "Download location",
                                DownloadLocation.values().map { it.name to it.label },
                                settings.downloadLocation.name
                            ) { key ->
                                runCatching { DownloadLocation.valueOf(key) }.getOrNull()?.let { location ->
                                    if (location == DownloadLocation.CUSTOM_FOLDER && settings.downloadTreeUri.isBlank()) {
                                        onMessage("Choose a custom folder first")
                                        folderPicker.launch(null)
                                    } else {
                                        scope.launch { prefs.setDownloadLocation(location) }
                                    }
                                }
                            }
                        }
                    )
                    SettingsDivider()
                    SettingChoiceRow(
                        title = "Custom folder",
                        subtitle = "Pick a folder using Android's file picker (SAF)",
                        value = settings.downloadTreeName.ifBlank { "Choose folder" },
                        onClick = { folderPicker.launch(null) }
                    )
                }

                // -----------------------------------------------------------------
                SectionLabel("Advanced")
                SettingsCard {
                    SettingToggleRow(
                        title = "Hardware acceleration",
                        subtitle = "Use the GPU for smoother browsing (applies after reload)",
                        checked = settings.hardwareAcceleration,
                        icon = Icons.Default.Tune,
                        onChange = { v -> scope.launch { prefs.setHardwareAcceleration(v) } }
                    )
                    SettingsDivider()
                    SettingToggleRow(
                        title = "Desktop site by default",
                        subtitle = "New tabs request desktop versions of websites",
                        checked = settings.desktopModeDefault,
                        onChange = { v -> scope.launch { prefs.setDesktopModeDefault(v) } }
                    )
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WebView engine",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Provided and security-updated by Android",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Text(
                            text = webViewLabel,
                            color = colors.primary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    SettingsDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Version",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Hyper Browser 1.0.0",
                                color = colors.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                NeonOutlineButton(
                    text = "Reset settings to defaults",
                    onClick = { confirmReset = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    picker?.let { state ->
        ChoiceDialog(
            title = state.title,
            options = state.options,
            selectedKey = state.selected,
            onSelect = { key ->
                state.onPick(key)
                picker = null
            },
            onDismiss = { picker = null }
        )
    }

    textInput?.let { state ->
        var value by remember(state) { mutableStateOf(state.initial) }
        AlertDialog(
            onDismissRequest = { textInput = null },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(state.title, color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    placeholder = { Text(state.hint, color = colors.textSecondary) },
                    singleLine = true,
                    colors = dialogFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.onSave(value)
                    textInput = null
                }) {
                    Text("Save", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { textInput = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (showPermissions) {
        AlertDialog(
            onDismissRequest = { showPermissions = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Website permissions", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (permissionEntries.isEmpty()) {
                        Text(
                            text = "No websites have camera, microphone or location permissions yet. Sites will ask the first time they need access.",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    } else {
                        permissionEntries.forEach { entry ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.secondaryBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = entry.origin,
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Reset",
                                        color = colors.error,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                scope.launch { container.websitePermissions.removeOrigin(entry.origin) }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = entry.summary,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        NeonOutlineButton(
                            text = "Clear all permissions",
                            onClick = {
                                scope.launch {
                                    container.websitePermissions.clearAll()
                                    onMessage("Website permissions cleared")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPermissions = false }) {
                    Text("Close", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Reset all settings?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    text = "Every preference will return to its default value. Bookmarks, history, downloads, shortcuts and website permissions are not deleted.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    scope.launch {
                        prefs.resetToDefaults()
                        onMessage("Settings restored to defaults")
                    }
                }) {
                    Text("Reset", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (confirmClearData) {
        AlertDialog(
            onDismissRequest = { confirmClearData = false },
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("Clear browsing data", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column {
                    Text(
                        text = "Choose what to remove. Open tabs, bookmarks and downloads are kept.",
                        color = colors.textSecondary,
                        fontSize = 12.5.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    ClearDataRow("Cookies") {
                        confirmClearData = false
                        onClearBrowsingData(true, false, false)
                    }
                    ClearDataRow("Cached files") {
                        confirmClearData = false
                        onClearBrowsingData(false, true, false)
                    }
                    ClearDataRow("Site data") {
                        confirmClearData = false
                        onClearBrowsingData(false, false, true)
                    }
                    ClearDataRow("Cookies, cache & site data", danger = true) {
                        confirmClearData = false
                        onClearBrowsingData(true, true, true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmClearData = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = HyperTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
    ) {
        content()
    }
}

@Composable
private fun SettingsDivider() {
    val colors = HyperTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(colors.border)
    )
}

@Composable
private fun ClearDataRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.secondaryBg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (danger) colors.error else colors.textPrimary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (danger) {
            Text(
                text = "Clear all",
                color = colors.error,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun normalizeSettingUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
        trimmed
    } else {
        "https://$trimmed"
    }
    val host = SecurityManager.hostOf(withScheme)
    return if (SecurityManager.isHttpUrl(withScheme) && (host.contains('.') || host == "localhost")) withScheme else null
}
