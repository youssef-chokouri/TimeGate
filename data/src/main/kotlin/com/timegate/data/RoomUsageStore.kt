package com.timegate.data

import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.DeviceEventEntity
import com.timegate.data.db.EnforcementLogEntity
import com.timegate.data.db.IngestCursorEntity
import com.timegate.data.db.RuleWithGates
import com.timegate.data.db.TimeGateDatabase
import com.timegate.data.db.UsageSessionEntity
import com.timegate.engine.enforce.EnforcementAction
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.ingest.UsageStore
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import com.timegate.engine.model.daysFromMask
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.time.quotaDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Sessions written from system events have `source = "EVENTS"`; `LIVE` rows are never replaced here. */
class RoomUsageStore(private val database: TimeGateDatabase, private val zone: () -> ZoneId) :
    UsageStore,
    EnforcementStore {
    private val usage = database.usageDao()
    private val events = database.eventDao()

    override suspend fun cursor(): Instant? = usage.cursor()?.let(Instant::ofEpochMilli)

    override suspend fun replace(
        from: Instant,
        to: Instant,
        sessions: List<UsageSession>,
        unlocks: List<Instant>,
        nextCursor: Instant
    ) {
        val zoneId = zone().id
        usage.replaceFromEvents(
            from = from.toEpochMilli(),
            to = to.toEpochMilli(),
            sessions = sessions.map {
                UsageSessionEntity(
                    packageName = it.packageName,
                    startAt = it.start.toEpochMilli(),
                    endAt = it.end?.toEpochMilli(),
                    source = "EVENTS",
                    endReason = null,
                    zoneId = zoneId
                )
            },
            unlocks = unlocks.map {
                DeviceEventEntity(type = "UNLOCK", at = it.toEpochMilli(), elapsedAt = 0, payload = null)
            },
            cursor = IngestCursorEntity(lastEventAt = nextCursor.toEpochMilli())
        )
    }

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> =
        usage.sessionsBetween(from.toEpochMilli(), to.toEpochMilli()).map {
            UsageSession(it.packageName, Instant.ofEpochMilli(it.startAt), it.endAt?.let(Instant::ofEpochMilli))
        }

    override suspend fun rules(): List<AppRule> =
        database.ruleDao().allRules().filter { it.rule.enabled }.map { it.toModel() }

    override suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration =
        Duration.ofMillis(events.extraMs(packageName, from.toEpochMilli(), to.toEpochMilli()))

    override suspend fun lastExtraTimeAt(packageName: String): Instant? =
        events.lastExtraTimeAt(packageName)?.let(Instant::ofEpochMilli)

    override suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration?) {
        events.insertEnforcement(
            EnforcementLogEntity(
                packageName = packageName,
                at = at.toEpochMilli(),
                action = action.name,
                reason = null,
                extraMs = extra?.toMillis()
            )
        )
    }

    override suspend fun saveDaily(date: LocalDate, totals: List<DailyTotals>) {
        val day = quotaDay(date, zone())
        usage.upsertDaily(
            totals.map {
                DailyUsageEntity(
                    date = date.toString(),
                    packageName = it.packageName,
                    totalMs = it.usage.total.toMillis(),
                    countedMs = it.usage.counted.toMillis(),
                    gateMs = it.usage.inOpenGate.toMillis(),
                    launches = it.launches,
                    notifications = events.countNotifications(
                        it.packageName,
                        day.start.toEpochMilli(),
                        day.end.toEpochMilli()
                    )
                )
            }
        )
    }
}

private fun RuleWithGates.toModel() = AppRule(
    packageName = rule.packageName,
    dailyLimit = rule.dailyLimitMs?.let(Duration::ofMillis),
    openGateCap = rule.openGateCapMs?.let(Duration::ofMillis),
    warnBefore = Duration.ofMillis(rule.warnBeforeMs),
    extraTimeEnabled = rule.extraTimeEnabled,
    gates = gates.map { Gate(it.id, GateType.valueOf(it.type), it.startMin, it.endMin, daysFromMask(it.daysMask)) }
)
