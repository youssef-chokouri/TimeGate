package com.timegate.platform.enforce

import android.content.Context
import android.content.pm.PackageManager
import android.text.format.DateFormat
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import java.time.Instant
import java.time.ZoneId
import java.util.Date

@Suppress("DEPRECATION") // the replacement needs Android 13
internal fun Context.appLabel(packageName: String): String = try {
    packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
} catch (ignored: PackageManager.NameNotFoundException) {
    packageName
}

/** "19:00", or "tomorrow at 07:00" when it is not today. */
internal fun Context.timeLabel(
    instant: Instant,
    now: Instant = (applicationContext as TimeGateHost).clock.instant()
): String {
    val time = DateFormat.getTimeFormat(this).format(Date.from(instant))
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    return if (instant.atZone(zone).toLocalDate() == today) time else getString(R.string.time_tomorrow, time)
}
