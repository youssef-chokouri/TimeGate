package com.timegate.platform.device

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.timegate.platform.TimeGateHost
import java.time.Instant
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Counts notifications per app. Their content is never read or stored. */
class NotificationCounter : NotificationListenerService() {
    private val scope = MainScope()

    override fun onNotificationPosted(notification: StatusBarNotification) {
        val silent = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_GROUP_SUMMARY
        if (notification.packageName == packageName || notification.notification.flags and silent != 0) return
        val host = applicationContext as TimeGateHost
        scope.launch { host.statsRepository.addNotification(notification.packageName, Instant.now()) }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
