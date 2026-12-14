package com.timegate.platform.device

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.timegate.engine.setup.Oem
import com.timegate.engine.setup.SetupStep

/** Opens the system screens where each step is granted. */
object GrantIntents {
    /** Notifications are asked with the system dialog first; this is the fallback when it was refused. */
    fun open(context: Context, step: SetupStep) {
        val ourPackage = Uri.fromParts("package", context.packageName, null)
        val intent = when (step) {
            SetupStep.USAGE_ACCESS -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            SetupStep.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            SetupStep.NOTIFICATIONS ->
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            SetupStep.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, ourPackage)
            SetupStep.EXACT_ALARM ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, ourPackage)
                } else {
                    appDetails(context)
                }
            // The list page, not the direct request: Google Play restricts that permission.
            SetupStep.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            SetupStep.AUTOSTART -> appDetails(context)
        }
        if (!tryStart(context, intent)) tryStart(context, appDetails(context))
    }

    /** The phone maker's own autostart screen, or the app's settings page when it has none we know. */
    fun openAutostart(context: Context, oem: Oem) {
        val opened = autostartScreens(oem).any { tryStart(context, Intent().setComponent(it)) }
        if (!opened) tryStart(context, appDetails(context))
    }

    fun openNotificationAccess(context: Context) {
        tryStart(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    fun openDndAccess(context: Context) {
        tryStart(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    fun openAppDetails(context: Context) {
        tryStart(context, appDetails(context))
    }

    private fun appDetails(context: Context) = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )

    // Trying to start is enough: resolving first would need each of these packages declared in <queries>.
    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (ignored: ActivityNotFoundException) {
        false
    } catch (ignored: SecurityException) {
        false
    }

    // Names differ between OS versions; to be verified on real devices (PLAN §8).
    private fun autostartScreens(oem: Oem): List<ComponentName> = when (oem) {
        Oem.XIAOMI -> listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity"
        )
        Oem.HUAWEI -> listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity"
        )
        Oem.OPPO -> listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity"
        )
        Oem.VIVO -> listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        )
        Oem.ONEPLUS -> listOf(
            "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"
        )
        // Samsung has no screen that can be opened directly.
        Oem.SAMSUNG, Oem.OTHER -> emptyList()
    }.map { (packageName, className) -> ComponentName(packageName, className) }
}
