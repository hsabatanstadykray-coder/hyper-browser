package com.hyperbrowser.app.util

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import com.hyperbrowser.app.MainActivity
import com.hyperbrowser.app.R

/** Pins a website shortcut to the device launcher ("Add to Home Screen"). */
object HomeScreenShortcut {
    fun add(activity: Activity, title: String, url: String): Boolean {
        return try {
            val manager = activity.getSystemService(Context.SHORTCUT_SERVICE) as ShortcutManager
            if (!manager.isRequestPinShortcutSupported) return false
            val intent = Intent(activity, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(url)
            }
            val info = ShortcutInfo.Builder(activity, "hyper_" + url.hashCode().toUInt().toString(16))
                .setShortLabel(title.take(24).ifBlank { "Hyper Browser" })
                .setLongLabel(title.take(48).ifBlank { "Hyper Browser" })
                .setIcon(Icon.createWithResource(activity, R.drawable.ic_hyper_logo))
                .setIntent(intent)
                .build()
            val callback = PendingIntent.getBroadcast(
                activity,
                4242,
                Intent(activity, ShortcutPinnedReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.requestPinShortcut(info, callback.intentSender)
        } catch (_: Exception) {
            false
        }
    }
}

class ShortcutPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        // Nothing to do: the launcher has handled the pinned shortcut.
    }
}
