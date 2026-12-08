package com.peter.status_saver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object StatusNotifications {
    const val CHANNEL_ID = "new_statuses"
    private const val NOTIFICATION_ID = 7301

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "New statuses", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "New media found in the folder you selected." },
        )
    }

    fun hasPermission(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun showNewStatuses(context: Context, statuses: List<Map<String, Any?>>) {
        if (statuses.isEmpty() || !hasPermission(context)) return
        createChannel(context)
        val count = statuses.size
        val title = if (count == 1) "New status found" else "$count new statuses found"
        val body = if (count == 1) statuses.first()["fileName"]?.toString() ?: "Open Status Saver to view it." else "Open Status Saver to view the new images and videos."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(context.applicationInfo.icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setGroup("status_saver_new_statuses")
            .setContentIntent(StatusNotificationIntents.openApp(context))
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
