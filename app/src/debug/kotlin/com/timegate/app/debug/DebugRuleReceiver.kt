package com.timegate.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.timegate.data.db.AppRuleEntity
import com.timegate.data.db.GateEntity
import com.timegate.data.db.MonitoredAppEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.model.DEFAULT_WARN_BEFORE
import com.timegate.platform.TimeGateHost
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val ALL_DAYS = 0b1111111
private const val MINUTES_PER_HOUR = 60

/**
 * Creates a test rule until the rule editor exists:
 * `adb shell am broadcast -n com.timegate.app/.debug.DebugRuleReceiver --es app com.android.chrome
 * --ei limit 2 --es open 19:00-20:00 --es closed 22:00-07:00` (limit in minutes; only `app` is required).
 */
class DebugRuleReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun database(): TimeGateDatabase
    }

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.getStringExtra("app") ?: return
        val application = context.applicationContext
        val dao = EntryPointAccessors.fromApplication(application, Dependencies::class.java).database().ruleDao()
        val limit = intent.getIntExtra("limit", -1).takeIf { it >= 0 }
        val gates = listOfNotNull(
            intent.getStringExtra("open")?.let { gate("OPEN", it) },
            intent.getStringExtra("closed")?.let { gate("CLOSED", it) }
        )
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = (context.applicationContext as TimeGateHost).clock.instant().toEpochMilli()
                val rule = AppRuleEntity(
                    id = dao.rule(packageName)?.rule?.id ?: 0,
                    packageName = packageName,
                    dailyLimitMs = limit?.let { Duration.ofMinutes(it.toLong()).toMillis() },
                    openGateCapMs = null,
                    warnBeforeMs = DEFAULT_WARN_BEFORE.toMillis(),
                    extraTimeEnabled = true,
                    enabled = true,
                    pendingJson = null,
                    pendingEffectiveAt = null,
                    updatedAt = now
                )
                dao.saveRule(MonitoredAppEntity(packageName, packageName, true, now), rule, gates)
                OpeningAlarm.schedule(application)
            } finally {
                result.finish()
            }
        }
    }

    /** "19:00-20:00" */
    private fun gate(type: String, range: String): GateEntity {
        val (start, end) = range.split('-').map { time ->
            val (hour, minute) = time.split(':').map(String::toInt)
            hour * MINUTES_PER_HOUR + minute
        }
        return GateEntity(ruleId = 0, type = type, startMin = start, endMin = end, daysMask = ALL_DAYS, label = null)
    }
}
