package com.hyperbrowser.app

import android.app.Application
import android.app.DownloadManager as SystemDownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.hyperbrowser.app.data.BrowserPreferences
import com.hyperbrowser.app.data.HyperDatabase
import com.hyperbrowser.app.manager.BookmarkManager
import com.hyperbrowser.app.manager.DownloadManager
import com.hyperbrowser.app.manager.HistoryManager
import com.hyperbrowser.app.manager.HyperAdBlocker
import com.hyperbrowser.app.manager.NotificationHelper
import com.hyperbrowser.app.manager.PermissionBridge
import com.hyperbrowser.app.manager.ShortcutManager
import com.hyperbrowser.app.manager.TabSessionStore
import com.hyperbrowser.app.manager.WebsitePermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HyperBrowserApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        val processName = try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                getProcessName()
            } else {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
                am?.runningAppProcesses?.firstOrNull { it.pid == android.os.Process.myPid() }?.processName
            }
        } catch (_: Exception) {
            null
        }
        // The Incognito process is fully isolated: it never touches DataStore,
        // Room or the download manager running in the main process.
        if (processName != null && processName.contains(":incognito")) {
            return
        }
        NotificationHelper.createChannels(this)
        val container = container
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == SystemDownloadManager.ACTION_DOWNLOAD_COMPLETE) {
                    container.downloads.syncNow()
                }
            }
        }
        try {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(SystemDownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (_: Exception) {
        }
    }
}

class AppContainer(app: Application) {
    val database: HyperDatabase = HyperDatabase.get(app)
    val preferences: BrowserPreferences = BrowserPreferences(app)
    val bookmarks: BookmarkManager = BookmarkManager(database.bookmarkDao(), database.folderDao())
    val history: HistoryManager = HistoryManager(database.historyDao())
    val shortcuts: ShortcutManager = ShortcutManager(database.shortcutDao())
    val permissionBridge: PermissionBridge = PermissionBridge()
    val websitePermissions: WebsitePermissionManager = WebsitePermissionManager(preferences)
    val adBlocker: HyperAdBlocker = HyperAdBlocker(app)
    val sessionStore: TabSessionStore = TabSessionStore(app)
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val downloads: DownloadManager = DownloadManager(
        app = app,
        dao = database.downloadDao(),
        preferences = preferences,
        permissionBridge = permissionBridge,
        scope = scope
    )

    init {
        scope.launch(Dispatchers.IO) {
            try {
                shortcuts.ensureDefaults()
            } catch (_: Exception) {
            }
        }
    }
}
