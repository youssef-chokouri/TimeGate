package com.timegate.platform.device

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import com.timegate.engine.setup.SetupStep
import com.timegate.platform.enforce.GateAccessibilityService

/** Reads from the system which setup steps are done. Nothing is cached: the user can revoke at any time. */
object PermissionStatus {
    fun granted(context: Context): Set<SetupStep> = buildSet {
        if (usageAccess(context)) add(SetupStep.USAGE_ACCESS)
        if (accessibility(context)) add(SetupStep.ACCESSIBILITY)
        if (context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            add(SetupStep.NOTIFICATIONS)
        }
        if (Settings.canDrawOverlays(context)) add(SetupStep.OVERLAY)
        if (exactAlarms(context)) add(SetupStep.EXACT_ALARM)
        val power = context.getSystemService(PowerManager::class.java)
        if (power.isIgnoringBatteryOptimizations(context.packageName)) add(SetupStep.BATTERY)
    }

    fun notificationAccess(context: Context): Boolean {
        val listeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        val ours = ComponentName(context, NotificationCounter::class.java).flattenToString()
        return listeners.orEmpty().split(':').any { it.equals(ours, ignoreCase = true) }
    }

    fun usageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)

        @Suppress("DEPRECATION") // unsafeCheckOpNoThrow needs Android 10
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun accessibility(context: Context): Boolean {
        val ours = ComponentName(context, GateAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return enabled.orEmpty().split(':').any { it.equals(ours, ignoreCase = true) }
    }

    private fun exactAlarms(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}
