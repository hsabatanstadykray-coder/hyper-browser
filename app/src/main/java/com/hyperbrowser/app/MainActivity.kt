package com.hyperbrowser.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.hyperbrowser.app.ui.HyperBrowserRoot

class MainActivity : ComponentActivity() {

    private var incomingUrl by mutableStateOf<String?>(null)
    private var openDownloads by mutableStateOf(false)
    private var ready by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !ready }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        handleIntent(intent)

        setContent {
            HyperBrowserRoot(
                activity = this,
                incomingUrl = incomingUrl,
                openDownloads = openDownloads,
                onUrlConsumed = { incomingUrl = null },
                onDownloadsConsumed = { openDownloads = false }
            )
        }

        // Let the system splash hand over once the settings flow has had a moment
        // to provide the first value; the in-app animated splash takes it from there.
        ready = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val data: Uri = intent.data ?: return
                if (data.scheme.equals("hyperbrowser", ignoreCase = true)) {
                    val target = data.getQueryParameter("url")
                    if (!target.isNullOrBlank()) incomingUrl = target
                } else {
                    incomingUrl = data.toString()
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    incomingUrl = extractUrl(text) ?: text.trim()
                }
            }
            else -> {
                if (intent.hasExtra(EXTRA_OPEN_DOWNLOAD_ID) ||
                    intent.hasExtra(com.hyperbrowser.app.manager.NotificationHelper.EXTRA_OPEN_DOWNLOAD_ID)
                ) {
                    openDownloads = true
                }
            }
        }
    }

    private fun extractUrl(text: String): String? {
        val match = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE).find(text) ?: return null
        return match.value.trimEnd('.', ',', ')', ']', '"', '\'')
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOAD_ID = "open_downloads"
    }
}
