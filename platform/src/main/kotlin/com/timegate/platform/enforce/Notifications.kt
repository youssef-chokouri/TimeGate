package com.timegate.platform.enforce

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

internal enum class Channel(val id: String, val importance: Int) {
    WARNINGS("warnings", NotificationManager.IMPORTANCE_HIGH),
    GATES("gates", NotificationManager.IMPORTANCE_DEFAULT),
    MONITOR("monitor", NotificationManager.IMPORTANCE_MIN)
}

internal fun Context.notification(channel: Channel, name: Int, title: String, body: String? = null): Notification {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel(channel.id, getString(name), channel.importance))
    return Notification.Builder(this, channel.id)
        .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(title)
        .setContentText(body)
        .build()
}

/** Does nothing without the notification permission. */
internal fun Context.post(id: Int, notification: Notification) {
    val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (allowed) getSystemService(NotificationManager::class.java).notify(id, notification)
}
