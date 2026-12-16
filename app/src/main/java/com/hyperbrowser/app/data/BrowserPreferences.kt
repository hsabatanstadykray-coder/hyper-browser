package com.hyperbrowser.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode(val label: String) { SYSTEM("System default"), DARK("Dark mode"), LIGHT("Light mode") }

enum class AccentStyle(val label: String) { PURPLE("Neon purple"), BLUE("Electric blue"), CYAN("Cyber cyan"), PINK("Magenta pink"), GREEN("Laser green") }

enum class SearchEngine(val label: String, val searchUrl: String, val suggestUrl: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s", "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s", "https://api.bing.com/osjson.aspx?query=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com/ac/?type=list&q=%s"),
    BRAVE("Brave", "https://search.brave.com/search?q=%s", "https://suggestqueries.google.com/complete/search?client=firefox&q=%s")
}

enum class HomepageOption(val label: String) { HYPER_HOME("Hyper Home"), GOOGLE("Google"), CUSTOM("Custom URL") }

enum class StartupBehavior(val label: String) { HOME("Open homepage"), RESTORE_TABS("Restore last tabs"), LAST_PAGE("Open last page") }

enum class DownloadLocation(val label: String) { PUBLIC_DOWNLOADS("Public Downloads folder"), APP_STORAGE("App storage"), CUSTOM_FOLDER("Custom folder (SAF)") }

enum class WallpaperStyle(val label: String) { NEBULA("Nebula"), AURORA("Aurora"), MIDNIGHT("Midnight"), SUNSET("Sunset") }

enum class FontSizeOption(val label: String, val zoom: Int) { SMALL("Small", 85), MEDIUM("Medium", 100), LARGE("Large", 115), XLARGE("Extra large", 130) }

data class BrowserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accent: AccentStyle = AccentStyle.PURPLE,
    val homepageOption: HomepageOption = HomepageOption.HYPER_HOME,
    val customHomepageUrl: String = "",
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val searchSuggestions: Boolean = true,
    val showFullUrl: Boolean = true,
    val showSecurityIndicator: Boolean = true,
    val startupBehavior: StartupBehavior = StartupBehavior.HOME,
    val javaScriptEnabled: Boolean = true,
    val cookiesEnabled: Boolean = true,
    val thirdPartyCookies: Boolean = true,
    val websiteStorage: Boolean = true,
    val hardwareAcceleration: Boolean = true,
    val doNotTrack: Boolean = false,
    val safeBrowsing: Boolean = true,
    val popupBlocking: Boolean = true,
    val adBlockEnabled: Boolean = true,
    val desktopModeDefault: Boolean = false,
    val fontSize: FontSizeOption = FontSizeOption.MEDIUM,
    val showPromoBanner: Boolean = true,
    val showShortcuts: Boolean = true,
    val showQuickAccess: Boolean = true,
    val wallpaper: WallpaperStyle = WallpaperStyle.NEBULA,
    val compactToolbar: Boolean = false,
    val askBeforeDownload: Boolean = true,
    val downloadNotifications: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val downloadLocation: DownloadLocation = DownloadLocation.PUBLIC_DOWNLOADS,
    val downloadTreeUri: String = "",
    val downloadTreeName: String = "",
    val incognitoBlockScreenshots: Boolean = true,
    val sitePermissionsJson: String = "{}"
)

private val Context.hyperDataStore: DataStore<Preferences> by preferencesDataStore(name = "hyper_settings")

class BrowserPreferences(context: Context) {
    private val store = context.applicationContext.hyperDataStore

    private object K {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_style")
        val HOMEPAGE = stringPreferencesKey("homepage_option")
        val CUSTOM_HOME = stringPreferencesKey("custom_homepage_url")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions")
        val SHOW_FULL_URL = booleanPreferencesKey("show_full_url")
        val SHOW_SECURITY = booleanPreferencesKey("show_security_indicator")
        val STARTUP = stringPreferencesKey("startup_behavior")
        val JS = booleanPreferencesKey("javascript_enabled")
        val COOKIES = booleanPreferencesKey("cookies_enabled")
        val THIRD_PARTY = booleanPreferencesKey("third_party_cookies")
        val STORAGE = booleanPreferencesKey("website_storage")
        val HW_ACCEL = booleanPreferencesKey("hardware_acceleration")
        val DNT = booleanPreferencesKey("do_not_track")
        val SAFE_BROWSING = booleanPreferencesKey("safe_browsing")
        val POPUP_BLOCK = booleanPreferencesKey("popup_blocking")
        val AD_BLOCK = booleanPreferencesKey("ad_block_enabled")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode_default")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val PROMO_BANNER = booleanPreferencesKey("show_promo_banner")
        val SHOW_SHORTCUTS = booleanPreferencesKey("show_shortcuts")
        val SHOW_QUICK_ACCESS = booleanPreferencesKey("show_quick_access")
        val WALLPAPER = stringPreferencesKey("wallpaper_style")
        val COMPACT_TOOLBAR = booleanPreferencesKey("compact_toolbar")
        val ASK_DOWNLOAD = booleanPreferencesKey("ask_before_download")
        val DOWNLOAD_NOTIFS = booleanPreferencesKey("download_notifications")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_downloads")
        val DOWNLOAD_LOCATION = stringPreferencesKey("download_location")
        val DOWNLOAD_TREE_URI = stringPreferencesKey("download_tree_uri")
        val DOWNLOAD_TREE_NAME = stringPreferencesKey("download_tree_name")
        val INCOGNITO_BLOCK_SHOTS = booleanPreferencesKey("incognito_block_screenshots")
        val SITE_PERMISSIONS = stringPreferencesKey("site_permissions_json")
    }

    val settings: Flow<BrowserSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p -> p.toSettings() }

    suspend fun current(): BrowserSettings = settings.first()

    private fun Preferences.stringOrNull(key: Preferences.Key<String>): String? =
        if (contains(key)) this[key] else null

    private fun Preferences.booleanOrNull(key: Preferences.Key<Boolean>): Boolean? =
        if (contains(key)) this[key] else null

    private fun Preferences.toSettings(): BrowserSettings = BrowserSettings(
        themeMode = enumOf(stringOrNull(K.THEME), ThemeMode.DARK),
        accent = enumOf(stringOrNull(K.ACCENT), AccentStyle.PURPLE),
        homepageOption = enumOf(stringOrNull(K.HOMEPAGE), HomepageOption.HYPER_HOME),
        customHomepageUrl = stringOrNull(K.CUSTOM_HOME) ?: "",
        searchEngine = enumOf(stringOrNull(K.SEARCH_ENGINE), SearchEngine.GOOGLE),
        searchSuggestions = booleanOrNull(K.SEARCH_SUGGESTIONS) ?: true,
        showFullUrl = booleanOrNull(K.SHOW_FULL_URL) ?: true,
        showSecurityIndicator = booleanOrNull(K.SHOW_SECURITY) ?: true,
        startupBehavior = enumOf(stringOrNull(K.STARTUP), StartupBehavior.HOME),
        javaScriptEnabled = booleanOrNull(K.JS) ?: true,
        cookiesEnabled = booleanOrNull(K.COOKIES) ?: true,
        thirdPartyCookies = booleanOrNull(K.THIRD_PARTY) ?: true,
        websiteStorage = booleanOrNull(K.STORAGE) ?: true,
        hardwareAcceleration = booleanOrNull(K.HW_ACCEL) ?: true,
        doNotTrack = booleanOrNull(K.DNT) ?: false,
        safeBrowsing = booleanOrNull(K.SAFE_BROWSING) ?: true,
        popupBlocking = booleanOrNull(K.POPUP_BLOCK) ?: true,
        adBlockEnabled = booleanOrNull(K.AD_BLOCK) ?: true,
        desktopModeDefault = booleanOrNull(K.DESKTOP_MODE) ?: false,
        fontSize = enumOf(stringOrNull(K.FONT_SIZE), FontSizeOption.MEDIUM),
        showPromoBanner = booleanOrNull(K.PROMO_BANNER) ?: true,
        showShortcuts = booleanOrNull(K.SHOW_SHORTCUTS) ?: true,
        showQuickAccess = booleanOrNull(K.SHOW_QUICK_ACCESS) ?: true,
        wallpaper = enumOf(stringOrNull(K.WALLPAPER), WallpaperStyle.NEBULA),
        compactToolbar = booleanOrNull(K.COMPACT_TOOLBAR) ?: false,
        askBeforeDownload = booleanOrNull(K.ASK_DOWNLOAD) ?: true,
        downloadNotifications = booleanOrNull(K.DOWNLOAD_NOTIFS) ?: true,
        wifiOnlyDownloads = booleanOrNull(K.WIFI_ONLY) ?: false,
        downloadLocation = enumOf(stringOrNull(K.DOWNLOAD_LOCATION), DownloadLocation.PUBLIC_DOWNLOADS),
        downloadTreeUri = stringOrNull(K.DOWNLOAD_TREE_URI) ?: "",
        downloadTreeName = stringOrNull(K.DOWNLOAD_TREE_NAME) ?: "",
        incognitoBlockScreenshots = booleanOrNull(K.INCOGNITO_BLOCK_SHOTS) ?: true,
        sitePermissionsJson = stringOrNull(K.SITE_PERMISSIONS) ?: "{}"
    )

    private inline fun <reified T : Enum<T>> enumOf(raw: String?, fallback: T): T =
        try { if (raw == null) fallback else enumValueOf<T>(raw) } catch (_: Exception) { fallback }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { prefs -> block(prefs) }
    }

    suspend fun setThemeMode(v: ThemeMode) = edit { it[K.THEME] = v.name }
    suspend fun setAccent(v: AccentStyle) = edit { it[K.ACCENT] = v.name }
    suspend fun setHomepageOption(v: HomepageOption) = edit { it[K.HOMEPAGE] = v.name }
    suspend fun setCustomHomepageUrl(v: String) = edit { it[K.CUSTOM_HOME] = v.trim() }
    suspend fun setSearchEngine(v: SearchEngine) = edit { it[K.SEARCH_ENGINE] = v.name }
    suspend fun setSearchSuggestions(v: Boolean) = edit { it[K.SEARCH_SUGGESTIONS] = v }
    suspend fun setShowFullUrl(v: Boolean) = edit { it[K.SHOW_FULL_URL] = v }
    suspend fun setShowSecurityIndicator(v: Boolean) = edit { it[K.SHOW_SECURITY] = v }
    suspend fun setStartupBehavior(v: StartupBehavior) = edit { it[K.STARTUP] = v.name }
    suspend fun setJavaScriptEnabled(v: Boolean) = edit { it[K.JS] = v }
    suspend fun setCookiesEnabled(v: Boolean) = edit { it[K.COOKIES] = v }
    suspend fun setThirdPartyCookies(v: Boolean) = edit { it[K.THIRD_PARTY] = v }
    suspend fun setWebsiteStorage(v: Boolean) = edit { it[K.STORAGE] = v }
    suspend fun setHardwareAcceleration(v: Boolean) = edit { it[K.HW_ACCEL] = v }
    suspend fun setDoNotTrack(v: Boolean) = edit { it[K.DNT] = v }
    suspend fun setSafeBrowsing(v: Boolean) = edit { it[K.SAFE_BROWSING] = v }
    suspend fun setPopupBlocking(v: Boolean) = edit { it[K.POPUP_BLOCK] = v }
    suspend fun setAdBlockEnabled(v: Boolean) = edit { it[K.AD_BLOCK] = v }
    suspend fun setDesktopModeDefault(v: Boolean) = edit { it[K.DESKTOP_MODE] = v }
    suspend fun setFontSize(v: FontSizeOption) = edit { it[K.FONT_SIZE] = v.name }
    suspend fun setShowPromoBanner(v: Boolean) = edit { it[K.PROMO_BANNER] = v }
    suspend fun setShowShortcuts(v: Boolean) = edit { it[K.SHOW_SHORTCUTS] = v }
    suspend fun setShowQuickAccess(v: Boolean) = edit { it[K.SHOW_QUICK_ACCESS] = v }
    suspend fun setWallpaper(v: WallpaperStyle) = edit { it[K.WALLPAPER] = v.name }
    suspend fun setCompactToolbar(v: Boolean) = edit { it[K.COMPACT_TOOLBAR] = v }
    suspend fun setAskBeforeDownload(v: Boolean) = edit { it[K.ASK_DOWNLOAD] = v }
    suspend fun setDownloadNotifications(v: Boolean) = edit { it[K.DOWNLOAD_NOTIFS] = v }
    suspend fun setWifiOnlyDownloads(v: Boolean) = edit { it[K.WIFI_ONLY] = v }
    suspend fun setDownloadLocation(v: DownloadLocation) = edit { it[K.DOWNLOAD_LOCATION] = v.name }
    suspend fun setDownloadTree(uri: String, name: String) = edit { it[K.DOWNLOAD_TREE_URI] = uri; it[K.DOWNLOAD_TREE_NAME] = name }
    suspend fun setIncognitoBlockScreenshots(v: Boolean) = edit { it[K.INCOGNITO_BLOCK_SHOTS] = v }
    suspend fun setSitePermissionsJson(v: String) = edit { it[K.SITE_PERMISSIONS] = v }

    suspend fun resetToDefaults() {
        store.edit { it.clear() }
    }
}
