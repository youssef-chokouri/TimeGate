package com.timegate.platform.enforce

import android.app.AppOpsManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import com.timegate.platform.R
import java.time.Instant
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val NOTIFICATION_ID = 1
private const val POLL_MS = 1_000L

/** Fallback when the accessibility service is off: looks at new usage events once a second while the screen is on. */
class MonitorService : Service() {
    private val scope = MainScope()
    private val runner by lazy { EnforcementRunner(this, scope, { startActivity(BlockActivity.intent(this, it)) }, {}) }
    private var polling = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = notification(
            Channel.MONITOR,
            R.string.channel_monitor,
            getString(R.string.monitor_title),
            getString(R.string.monitor_body)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        if (!polling) {
            polling = true
            scope.launch { poll() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun poll() {
        val usage = getSystemService(UsageStatsManager::class.java)
        val power = getSystemService(PowerManager::class.java)
        var since = Instant.now().toEpochMilli() - POLL_MS
        while (!accessibilityEnabled(this)) {
            if (power.isInteractive) {
                val now = Instant.now().toEpochMilli()
                val foreground = lastResumed(usage.queryEvents(since, now))
                since = now
                val due = runner.nextCheckAt?.toEpochMilli()?.let { it <= now } == true
                if (foreground != null || due) runner.onForeground(foreground)
            }
            delay(POLL_MS)
        }
        stopSelf()
    }

    private fun lastResumed(events: UsageEvents): String? {
        val event = UsageEvents.Event()
        var last: String? = null
        while (events.getNextEvent(event)) {
            // MOVE_TO_FOREGROUND has the value of ACTIVITY_RESUMED and exists on every version.
            @Suppress("DEPRECATION")
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (resumed && event.packageName != packageName) last = event.packageName
        }
        return last
    }

    companion object {
        /** Call from a visible screen or after boot; Android refuses background starts at other times. */
        fun startIfNeeded(context: Context) {
            if (!accessibilityEnabled(context) && hasUsageAccess(context)) {
                context.startForegroundService(Intent(context, MonitorService::class.java))
            }
        }

        private fun accessibilityEnabled(context: Context): Boolean {
            val ours = ComponentName(context, GateAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            return enabled.orEmpty().split(':').any { it.equals(ours, ignoreCase = true) }
        }

        private fun hasUsageAccess(context: Context): Boolean {
            val ops = context.getSystemService(AppOpsManager::class.java)

            @Suppress("DEPRECATION")
            val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
