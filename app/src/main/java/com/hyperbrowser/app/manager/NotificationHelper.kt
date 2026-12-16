package com.hyperbrowser.app.manager

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.hyperbrowser.app.MainActivity
import com.hyperbrowser.app.R

object NotificationHelper {
    const val CHANNEL_DOWNLOADS = "hyper_downloads"
    const val CHANNEL_GENERAL = "hyper_general"
    const val EXTRA_OPEN_DOWNLOAD_ID = "open_download_id"

    fun createChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val downloads = NotificationChannel(
            CHANNEL_DOWNLOADS,
            "Downloads",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Download progress, completed and failed downloads" }
        val general = NotificationChannel(
            CHANNEL_GENERAL,
            "Browser",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Browser notifications" }
        manager.createNotificationChannel(downloads)
        manager.createNotificationChannel(general)
    }

    @Suppress("MissingPermission")
    fun notifyDownloadComplete(context: Context, id: Long, fileName: String, success: Boolean, error: String? = null) {
        try {
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_OPEN_DOWNLOAD_ID, id)
            }
            val pending = PendingIntent.getActivity(
                context,
                (1000 + id).toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val title = if (success) "Download complete" else "Download failed"
            val text = if (success) fileName else "$fileName — ${error ?: "Download failed"}"
            val notification = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
                .setSmallIcon(R.drawable.ic_stat_hyper)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()
            manager.notify((2000 + id).toInt(), notification)
        } catch (_: Exception) {
        }
    }

    @Suppress("MissingPermission")
    fun notifySimple(context: Context, title: String, text: String) {
        try {
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pending = PendingIntent.getActivity(
                context,
                77,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_GENERAL)
                .setSmallIcon(R.drawable.ic_stat_hyper)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            manager.notify(77, notification)
        } catch (_: Exception) {
        }
    }
}
