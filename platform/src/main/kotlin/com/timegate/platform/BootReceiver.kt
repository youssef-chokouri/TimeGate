package com.timegate.platform

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.timegate.platform.enforce.MonitorService
import com.timegate.platform.schedule.OpeningAlarm
import com.timegate.platform.tracking.IngestionWorker
import com.timegate.platform.tracking.checkClock

/** After a reboot, update, or clock change: catch up on usage and set the next alarm again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        IngestionWorker.schedule(context)
        OpeningAlarm.reschedule(this, context)
        MonitorService.startIfNeeded(context)
        // A clock moved by hand is told at once.
        checkClock(context)
    }

    private companion object {
        @SuppressLint("InlinedApi") // a plain string that older versions never send
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            // Exact alarms were just allowed: set the alarm again, precisely.
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}
