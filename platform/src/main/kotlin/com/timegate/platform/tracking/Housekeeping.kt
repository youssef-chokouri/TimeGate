package com.timegate.platform.tracking

import android.content.Context
import com.timegate.engine.report.retentionCutoffs
import com.timegate.engine.report.weekReport
import com.timegate.engine.report.weeklyReportDue
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import com.timegate.platform.enforce.Channel
import com.timegate.platform.enforce.notification
import com.timegate.platform.enforce.post
import com.timegate.platform.surface.SCREEN_REPORT
import com.timegate.platform.surface.Surfaces
import com.timegate.platform.surface.appIntent
import com.timegate.platform.surface.duration
import java.time.Duration
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private const val REPORT_ID = 3
private const val DAYS_IN_REPORT = 14L
private val PRUNE_EVERY = Duration.ofDays(1)

/** What runs after each ingestion: old history, the weekly report and the shown numbers. */
internal suspend fun housekeeping(context: Context) {
    val host = context.applicationContext as TimeGateHost
    val settings = host.settingsStore.settings.first()
    val now = host.clock.instant()
    val zone = ZoneId.systemDefault()

    val prunedAt = settings.prunedAt
    if (prunedAt == null || Duration.between(prunedAt, now).abs() >= PRUNE_EVERY) {
        host.maintenance.prune(retentionCutoffs(settings.retentionDays, now, zone))
        host.settingsStore.update { it.copy(prunedAt = now) }
    }

    if (settings.weeklyReport && weeklyReportDue(settings.reportShownAt, now, zone)) {
        val today = quotaDate(now, zone)
        val from = quotaDay(today.minusDays(DAYS_IN_REPORT), zone).start
        val report = weekReport(today, host.statsRepository.stats(from, now).sessions, zone, now)
        // Nothing to tell in the first week.
        if (!report.total.isZero) {
            val notification = context.notification(
                Channel.GATES,
                R.string.channel_gates,
                context.getString(R.string.report_title),
                context.getString(
                    R.string.report_body,
                    context.duration(report.total),
                    context.duration(report.previousTotal)
                ),
                open = context.appIntent(SCREEN_REPORT)
            )
            context.post(REPORT_ID, notification)
            host.settingsStore.update { it.copy(reportShownAt = now) }
        }
    }
    Surfaces.refresh(context)
}
