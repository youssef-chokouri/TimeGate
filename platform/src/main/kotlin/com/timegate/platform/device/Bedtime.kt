package com.timegate.platform.device

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import com.timegate.engine.mode.bedtimeActive
import com.timegate.platform.TimeGateHost
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private const val PREFS = "bedtime"
private const val DND = "dnd"
private const val GRAYSCALE = "grayscale"
private const val DALTONIZER_ON = "accessibility_display_daltonizer_enabled"
private const val DALTONIZER = "accessibility_display_daltonizer"
private const val MONOCHROMACY = 0

/** Do Not Disturb and grayscale during bedtime. Only undoes what it switched on itself. */
object Bedtime {
    fun canUseDnd(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    /** Granted only with adb, there is no dialog for it. */
    fun canUseGrayscale(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Safe to call at any time. */
    suspend fun sync(context: Context) {
        val host = context.applicationContext as TimeGateHost
        val settings = host.settingsStore.settings.first()
        val active = bedtimeActive(host.enforcementStore.modes(), Instant.now(), ZoneId.systemDefault())
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun apply(key: String, wanted: Boolean, allowed: Boolean, set: (Boolean) -> Unit) {
            if (!allowed || wanted == prefs.getBoolean(key, false)) return
            set(wanted)
            prefs.edit().putBoolean(key, wanted).apply()
        }
        apply(DND, active && settings.bedtimeDnd, canUseDnd(context)) { setDnd(context, it) }
        apply(GRAYSCALE, active && settings.bedtimeGrayscale, canUseGrayscale(context)) { setGrayscale(context, it) }
    }

    private fun setDnd(context: Context, on: Boolean) {
        val filter = if (on) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        context.getSystemService(NotificationManager::class.java).setInterruptionFilter(filter)
    }

    private fun setGrayscale(context: Context, on: Boolean) {
        val resolver = context.contentResolver
        Settings.Secure.putInt(resolver, DALTONIZER, MONOCHROMACY)
        Settings.Secure.putInt(resolver, DALTONIZER_ON, if (on) 1 else 0)
    }
}
