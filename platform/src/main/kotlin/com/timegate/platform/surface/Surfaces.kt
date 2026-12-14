package com.timegate.platform.surface

import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.timegate.engine.enforce.nextOpenings
import com.timegate.engine.quota.dailyTotals
import com.timegate.engine.report.topApps
import com.timegate.engine.stats.STREAK_WINDOW_DAYS
import com.timegate.engine.stats.streak
import com.timegate.engine.time.quotaDay
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import com.timegate.platform.enforce.Channel
import com.timegate.platform.enforce.appLabel
import com.timegate.platform.enforce.notification
import com.timegate.platform.enforce.post
import com.timegate.platform.enforce.timeLabel
import com.timegate.platform.inBackground
import java.time.Duration
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private const val ONGOING_ID = 2
private const val TOP = 3
private const val MINUTES_PER_HOUR = 60

/** The extra places that show today's numbers: the home screen widget and the ongoing notification. */
object Surfaces {
    suspend fun refresh(context: Context) {
        val host = context.applicationContext as TimeGateHost
        val ongoing = host.settingsStore.settings.first().ongoingNotification
        val manager = AppWidgetManager.getInstance(context)
        val widgets = manager.getAppWidgetIds(ComponentName(context, TimeGateWidget::class.java))
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!ongoing) notifications.cancel(ONGOING_ID)
        if (!ongoing && widgets.isEmpty()) return

        val today = todaySummary(context, host)
        if (ongoing) {
            val notification = context.notification(
                Channel.STATUS,
                R.string.channel_status,
                today.total,
                today.nextGate,
                open = context.appIntent(),
                ongoing = true
            )
            context.post(ONGOING_ID, notification)
        }
        if (widgets.isNotEmpty()) manager.updateAppWidget(widgets, widgetViews(context, today))
    }

    private suspend fun todaySummary(context: Context, host: TimeGateHost): Summary {
        val now = host.clock.instant()
        val zone = ZoneId.systemDefault()
        val date = now.atZone(zone).toLocalDate()
        val day = quotaDay(date, zone)
        val rules = host.enforcementStore.rules()
        val totals = dailyTotals(date, host.statsRepository.stats(day.start, day.end).sessions, rules, zone, now)
        val total = totals.fold(Duration.ZERO) { sum, app -> sum + app.usage.total }
        val apps = topApps(totals, TOP).joinToString("\n") {
            context.getString(R.string.widget_app, context.appLabel(it.packageName), context.duration(it.time))
        }
        val next = nextOpenings(rules, now, zone).firstOrNull()
        val gate = next?.let {
            context.getString(R.string.widget_next_gate, context.appLabel(it.packageName), context.timeLabel(it.at))
        }
        val from = quotaDay(date.minusDays(STREAK_WINDOW_DAYS), zone).start
        val history = host.statsRepository.stats(from, day.end).sessions
        val group = host.settingsStore.settings.first().group()
        val days = streak(date, history, rules, group, zone, now)?.takeIf { it > 0 }
        val good = days?.let { context.resources.getQuantityString(R.plurals.widget_streak, it, it) }
        val title = context.getString(R.string.widget_today, context.duration(total))
        return Summary(title, good.orEmpty(), apps, gate.orEmpty())
    }

    private fun widgetViews(context: Context, summary: Summary) =
        RemoteViews(context.packageName, R.layout.widget).apply {
            setTextViewText(R.id.widget_total, summary.total)
            setTextViewText(R.id.widget_streak, summary.streak)
            setTextViewText(R.id.widget_apps, summary.apps)
            setTextViewText(R.id.widget_gate, summary.nextGate)
            setOnClickPendingIntent(R.id.widget_root, context.appIntent())
        }

    private class Summary(val total: String, val streak: String, val apps: String, val nextGate: String)
}

class TimeGateWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        inBackground { Surfaces.refresh(context) }
}

internal fun Context.duration(value: Duration): String {
    val minutes = value.toMinutes().toInt()
    return if (minutes < MINUTES_PER_HOUR) {
        getString(R.string.duration_minutes, minutes)
    } else {
        getString(R.string.duration_hours, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    }
}

/** Opens the app; [screen] asks it to show a certain page. */
internal fun Context.appIntent(screen: String? = null): PendingIntent {
    val intent = checkNotNull(packageManager.getLaunchIntentForPackage(packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .putExtra(EXTRA_SCREEN, screen)
    return PendingIntent.getActivity(
        this,
        screen.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

const val EXTRA_SCREEN = "screen"
const val SCREEN_REPORT = "report"
