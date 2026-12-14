package com.timegate.platform.tracking

import android.content.Context
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import com.timegate.platform.device.PermissionStatus
import com.timegate.platform.enforce.Channel
import com.timegate.platform.enforce.GateAccessibilityService
import com.timegate.platform.enforce.notification
import com.timegate.platform.enforce.post
import com.timegate.platform.surface.appIntent
import kotlinx.coroutines.delay

private const val SERVICE_ID = 4
private const val CLOCK_ID = 5

// A process that was just started needs a moment until Android binds the service.
private const val BIND_WAIT_MS = 10_000L

/** Tells the user when blocking cannot be trusted: the service was stopped, or the clock was changed. */
internal suspend fun checkHealth(context: Context) {
    checkService(context)
    checkClock(context)
}

private suspend fun checkService(context: Context) {
    if (!serviceMissing(context)) return
    delay(BIND_WAIT_MS)
    if (serviceMissing(context)) {
        warn(context, SERVICE_ID, R.string.health_service_title, R.string.health_service_body)
    }
}

private fun serviceMissing(context: Context) =
    PermissionStatus.accessibility(context) && !GateAccessibilityService.isConnected

internal fun checkClock(context: Context) {
    val host = context.applicationContext as TimeGateHost
    if (host.clock.anomaly()) warn(context, CLOCK_ID, R.string.health_clock_title, R.string.health_clock_body)
}

private fun warn(context: Context, id: Int, title: Int, body: Int) {
    val notification = context.notification(
        Channel.WARNINGS,
        R.string.channel_warnings,
        context.getString(title),
        context.getString(body),
        open = context.appIntent()
    )
    context.post(id, notification)
}
