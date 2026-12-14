package com.timegate.platform.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.timegate.engine.enforce.nextOpenings
import com.timegate.engine.mode.nextPauseChange
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import com.timegate.platform.device.Bedtime
import com.timegate.platform.enforce.Channel
import com.timegate.platform.enforce.appLabel
import com.timegate.platform.enforce.notification
import com.timegate.platform.enforce.post
import com.timegate.platform.enforce.timeLabel
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val WINDOW_MS = 60_000L
private const val AT = "at"

/** One alarm for the next moment an Open Gate opens or bedtime starts or ends. */
object OpeningAlarm {
    suspend fun schedule(context: Context) {
        val host = context.applicationContext as TimeGateHost
        Bedtime.sync(context)
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val opening = nextOpenings(host.enforcementStore.rules(), now, zone).firstOrNull()?.at
        val bedtime = host.enforcementStore.modes().copy(focusWindows = emptyList(), breakUntil = null)
        val next = listOfNotNull(opening, nextPauseChange(bedtime, now, zone)).minOrNull()
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context, next)
        if (next == null) {
            alarms.cancel(pending)
            return
        }
        val at = next.toEpochMilli()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pending)
        }
    }

    /** [schedule] from a broadcast receiver. */
    fun reschedule(receiver: BroadcastReceiver, context: Context) = receiver.inBackground { schedule(context) }

    /** Announces the gates that opened at [at] and sets the next alarm. */
    internal suspend fun announce(context: Context, at: Instant) {
        val host = context.applicationContext as TimeGateHost
        // Asked from just before the alarm time, those openings are the "next" ones.
        nextOpenings(host.enforcementStore.rules(), at.minusMillis(1), ZoneId.systemDefault())
            .filter { it.at == at }
            .forEach {
                val title = context.getString(R.string.gate_open_title, context.appLabel(it.packageName))
                val body = context.getString(R.string.gate_open_body, context.timeLabel(it.until))
                val notification = context.notification(Channel.GATES, R.string.channel_gates, title, body)
                context.post(it.packageName.hashCode(), notification)
            }
        schedule(context)
    }

    internal fun timeOf(intent: Intent): Instant = Instant.ofEpochMilli(intent.getLongExtra(AT, 0))

    private fun pendingIntent(context: Context, at: Instant?): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, OpeningReceiver::class.java).putExtra(AT, at?.toEpochMilli() ?: 0),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class OpeningReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        inBackground { OpeningAlarm.announce(context, OpeningAlarm.timeOf(intent)) }
}

/** Keeps the process alive until [work] is done. */
private fun BroadcastReceiver.inBackground(work: suspend () -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try {
            work()
        } finally {
            result.finish()
        }
    }
}
