package com.timegate.platform.enforce

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.timegate.platform.R

internal enum class Channel(val id: String, val importance: Int) {
    WARNINGS("warnings", NotificationManager.IMPORTANCE_HIGH),
    GATES("gates", NotificationManager.IMPORTANCE_DEFAULT),
    MONITOR("monitor", NotificationManager.IMPORTANCE_MIN),
    STATUS("status", NotificationManager.IMPORTANCE_LOW)
}

@Suppress("LongParameterList")
internal fun Context.notification(
    channel: Channel,
    name: Int,
    title: String,
    body: String? = null,
    open: PendingIntent? = null,
    ongoing: Boolean = false
): Notification {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(channel.id, getString(name), channel.importance))
    return Notification.Builder(this, channel.id)
        .setSmallIcon(R.drawable.ic_stat_timegate)
        .setColor(getColor(R.color.tg_primary))
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(open)
        .setAutoCancel(!ongoing)
        .setOngoing(ongoing)
        .setOnlyAlertOnce(true)
        .build()
}

/** Does nothing without the notification permission. */
internal fun Context.post(id: Int, notification: Notification) {
    val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (allowed) getSystemService(NotificationManager::class.java).notify(id, notification)
}
