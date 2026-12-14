package com.timegate.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.timegate.platform.enforce.MonitorService
import com.timegate.platform.schedule.OpeningAlarm
import com.timegate.platform.tracking.IngestionWorker

/** After a reboot, update, or clock change: catch up on usage and set the next alarm again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        IngestionWorker.schedule(context)
        OpeningAlarm.reschedule(this, context)
        MonitorService.startIfNeeded(context)
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
