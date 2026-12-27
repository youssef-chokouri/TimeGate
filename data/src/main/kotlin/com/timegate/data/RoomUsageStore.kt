package com.timegate.data

import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.DeviceEventEntity
import com.timegate.data.db.EnforcementLogEntity
import com.timegate.data.db.IngestCursorEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.data.db.UsageSessionEntity
import com.timegate.engine.enforce.EnforcementAction
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.SHORTS
import com.timegate.engine.enforce.shortsView
import com.timegate.engine.ingest.UsageStore
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.time.quotaDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Sessions written from system events have `source = "EVENTS"`; `LIVE` rows are never replaced here. */
class RoomUsageStore(
    private val database: TimeGateDatabase,
    /** YouTube's "count only Shorts" switch. */
    private val shortsOnly: suspend () -> Boolean = { false },
    private val zone: () -> ZoneId
) : UsageStore,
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

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> = shortsView(
        usage.sessionsBetween(from.toEpochMilli(), to.toEpochMilli()).map(UsageSessionEntity::toModel),
        shortsOnly()
    )

    /** YouTube's Shorts screen came up: a running Shorts row starts. */
    suspend fun startShorts(at: Instant) {
        endShorts(at)
        usage.upsertSessions(
            listOf(UsageSessionEntity(0, SHORTS, at.toEpochMilli(), null, "SHORTS", null, zone().id))
        )
    }

    /** The Shorts screen is gone: the running Shorts row ends. */
    suspend fun endShorts(at: Instant) = usage.closeShorts(at.toEpochMilli())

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

internal fun UsageSessionEntity.toModel() =
    UsageSession(packageName, Instant.ofEpochMilli(startAt), endAt?.let(Instant::ofEpochMilli))
