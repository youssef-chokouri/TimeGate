package com.timegate.data

import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.DeviceEventEntity
import com.timegate.data.db.IngestCursorEntity
import com.timegate.data.db.NotificationEventEntity
import com.timegate.data.db.UsageSessionEntity
import com.timegate.engine.enforce.SHORTS
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.Usage
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first

private const val MIN_MS = Long.MIN_VALUE
private const val MAX_MS = Long.MAX_VALUE

class RoomUsageStoreTest : DatabaseTest() {
    private val store: RoomUsageStore get() = RoomUsageStore(db) { PARIS }

    private fun usageRow(pkg: String, start: Instant, source: String, end: Instant? = null) = UsageSessionEntity(
        packageName = pkg,
        startAt = ms(start),
        endAt = end?.let(::ms),
        source = source,
        endReason = null,
        zoneId = "Europe/Paris"
    )

    @Test
    fun `cursor is null before the first ingestion`() = blocking {
        assertNull(store.cursor())
    }

    @Test
    fun `cursor reads the ingest_cursor row`() = blocking {
        db.usageDao().setCursor(IngestCursorEntity(lastEventAt = ms(local(DAY, 10))))
        assertEquals(local(DAY, 10), store.cursor())
    }

    @Test
    fun `replace stores event sessions with the zone id, null end for running ones, and sets the cursor`() = blocking {
        val nextCursor = local(DAY, 11)
        store.replace(
            from = local(DAY, 0),
            to = local(NEXT_DAY, 0),
            sessions = listOf(
                UsageSession(PKG, local(DAY, 10), local(DAY, 10, 30)),
                UsageSession(OTHER_PKG, nextCursor, null)
            ),
            unlocks = emptyList(),
            nextCursor = nextCursor
        )
        val rows = db.usageDao().sessionsBetween(MIN_MS, MAX_MS)
        assertEquals(
            listOf(
                listOf(PKG, ms(local(DAY, 10)), ms(local(DAY, 10, 30)), "EVENTS", "Europe/Paris"),
                listOf(OTHER_PKG, ms(nextCursor), null, "EVENTS", "Europe/Paris")
            ),
            rows.map { listOf(it.packageName, it.startAt, it.endAt, it.source, it.zoneId) }
        )
        assertEquals(nextCursor, store.cursor())
    }

    @Test
    fun `replace deletes only EVENTS sessions starting in the window and keeps LIVE and outside rows`() = blocking {
        val from = local(DAY, 10)
        val to = local(DAY, 12)
        db.usageDao().upsertSessions(
            listOf(
                usageRow(PKG, from.minusMillis(1), "EVENTS", from),
                usageRow(PKG, from, "EVENTS", from.plusSeconds(60)),
                usageRow(PKG, to.minusMillis(1), "EVENTS", to),
                usageRow(PKG, to, "EVENTS", to.plusSeconds(60)),
                usageRow(PKG, from.plusSeconds(60), "LIVE", from.plusSeconds(120))
            )
        )
        store.replace(from, to, emptyList(), emptyList(), nextCursor = to)
        val remaining = db.usageDao().sessionsBetween(MIN_MS, MAX_MS).map { it.source to it.startAt }
        assertEquals(
            listOf(
                "EVENTS" to ms(from.minusMillis(1)),
                "LIVE" to ms(from.plusSeconds(60)),
                "EVENTS" to ms(to)
            ),
            remaining
        )
    }

    @Test
    fun `replace swaps UNLOCK events in the window, sets elapsed 0 and keeps other device events`() = blocking {
        val from = local(DAY, 10)
        val to = local(DAY, 12)
        db.eventDao().insertDeviceEvent(
            DeviceEventEntity(type = "UNLOCK", at = ms(from), elapsedAt = 5, payload = null)
        )
        db.eventDao().insertDeviceEvent(DeviceEventEntity(type = "UNLOCK", at = ms(to), elapsedAt = 5, payload = null))
        db.eventDao().insertDeviceEvent(
            DeviceEventEntity(type = "SCREEN_OFF", at = ms(from), elapsedAt = 5, payload = null)
        )

        store.replace(from, to, emptyList(), listOf(local(DAY, 11)), nextCursor = to)

        // The UNLOCK at `from` was deleted; the one at `to` is outside the window and kept; one new one inserted.
        assertEquals(2, db.eventDao().countDeviceEvents("UNLOCK", MIN_MS, MAX_MS))
        assertEquals(1, db.eventDao().countDeviceEvents("SCREEN_OFF", MIN_MS, MAX_MS))
        assertEquals(
            0L,
            scalarLong("SELECT elapsed_at FROM device_event WHERE type = 'UNLOCK' AND at = ?", ms(local(DAY, 11)))
        )
    }

    @Test
    fun `sessions returns overlapping sessions, including open ones and excluding touching boundaries`() = blocking {
        val from = local(DAY, 10)
        val to = local(DAY, 11)
        db.usageDao().upsertSessions(
            listOf(
                usageRow(PKG, local(DAY, 9), "EVENTS", from), // ends exactly at from: excluded
                usageRow(PKG, local(DAY, 9), "EVENTS", local(DAY, 10, 1)), // overlaps from: included
                usageRow(PKG, local(DAY, 10, 30), "LIVE", local(DAY, 10, 45)), // inside: included
                usageRow(PKG, to, "EVENTS", local(DAY, 11, 30)), // starts exactly at to: excluded
                usageRow(PKG, local(DAY, 10, 50), "EVENTS"), // open, starts inside: included
                usageRow(PKG, local(DAY, 8), "EVENTS"), // open, starts before from: included
                usageRow(PKG, to, "EVENTS") // open, starts at to: excluded
            )
        )
        assertEquals(
            listOf(
                UsageSession(PKG, local(DAY, 8), null),
                UsageSession(PKG, local(DAY, 9), local(DAY, 10, 1)),
                UsageSession(PKG, local(DAY, 10, 30), local(DAY, 10, 45)),
                UsageSession(PKG, local(DAY, 10, 50), null)
            ),
            store.sessions(from, to).sortedBy { it.start }
        )
    }

    @Test
    fun `rules returns enabled rules only, with gates mapped to engine types and Monday as bit 0`() = blocking {
        val rules = db.ruleDao()
        rules.saveRule(
            monitoredApp(PKG),
            appRule(PKG, dailyLimitMs = mins(60).toMillis(), enabled = true),
            listOf(
                gate(type = "OPEN", startMin = 19 * 60, endMin = 20 * 60, daysMask = 0b0011111),
                gate(type = "CLOSED", startMin = 22 * 60, endMin = 7 * 60, daysMask = 0b1111111)
            )
        )
        rules.saveRule(monitoredApp(OTHER_PKG), appRule(OTHER_PKG, dailyLimitMs = null, enabled = false), emptyList())

        // Gate order from the relation query is not part of the contract, so compare sorted by start.
        val mapped = store.rules().map { rule ->
            rule.copy(gates = rule.gates.map { it.copy(id = 0) }.sortedBy { it.startMin })
        }
        val weekdays =
            setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        assertEquals(
            listOf(
                AppRule(
                    packageName = PKG,
                    dailyLimit = mins(60),
                    openGateCap = null,
                    warnBefore = mins(5),
                    gates = listOf(
                        Gate(0, GateType.OPEN, 19 * 60, 20 * 60, weekdays),
                        Gate(0, GateType.CLOSED, 22 * 60, 7 * 60, DayOfWeek.entries.toSet())
                    ),
                    extraTimeEnabled = false
                )
            ),
            mapped
        )
    }

    @Test
    fun `saveDaily writes totals, gate time, launches and notifications of the local day`() = blocking {
        db.eventDao().insertNotification(NotificationEventEntity(packageName = PKG, postedAt = ms(local(DAY, 0, 30))))
        db.eventDao().insertNotification(NotificationEventEntity(packageName = PKG, postedAt = ms(local(DAY, 10))))
        db.eventDao().insertNotification(
            NotificationEventEntity(packageName = PKG, postedAt = ms(local(DAY, 0).minusMillis(1)))
        )
        db.eventDao().insertNotification(NotificationEventEntity(packageName = PKG, postedAt = ms(local(NEXT_DAY, 0))))
        db.eventDao().insertNotification(
            NotificationEventEntity(packageName = OTHER_PKG, postedAt = ms(local(DAY, 12)))
        )

        store.saveDaily(
            DAY,
            listOf(
                DailyTotals(PKG, Usage(counted = mins(30), inOpenGate = mins(10), inClosedGate = mins(5)), launches = 2)
            )
        )

        assertEquals(
            listOf(
                DailyUsageEntity(
                    date = "2026-06-15",
                    packageName = PKG,
                    totalMs = mins(45).toMillis(),
                    countedMs = mins(30).toMillis(),
                    gateMs = mins(10).toMillis(),
                    launches = 2,
                    notifications = 2
                )
            ),
            db.usageDao().daily("2026-06-15", "2026-06-15").first()
        )
    }

    @Test
    fun `saveDaily overwrites the row for the same date and package`() = blocking {
        store.saveDaily(DAY, listOf(DailyTotals(PKG, Usage(mins(30), Duration.ZERO, Duration.ZERO), launches = 1)))
        store.saveDaily(DAY, listOf(DailyTotals(PKG, Usage(mins(50), Duration.ZERO, Duration.ZERO), launches = 3)))

        val rows = db.usageDao().daily("2026-06-15", "2026-06-15").first()
        assertEquals(listOf(mins(50).toMillis() to 3), rows.map { it.countedMs to it.launches })
    }

    @Test
    fun `Shorts rows open and close, and a new ingestion leaves them alone`() = blocking {
        store.startShorts(local(DAY, 10, 20))
        store.endShorts(local(DAY, 10, 30))
        store.startShorts(local(DAY, 10, 40))
        store.replace(local(DAY, 0), local(NEXT_DAY, 0), emptyList(), emptyList(), local(DAY, 11))

        assertEquals(
            listOf(
                UsageSession(SHORTS, local(DAY, 10, 20), local(DAY, 10, 30)),
                UsageSession(SHORTS, local(DAY, 10, 40), null)
            ),
            db.usageDao().sessionsBetween(MIN_MS, MAX_MS).map {
                UsageSession(it.packageName, Instant.ofEpochMilli(it.startAt), it.endAt?.let(Instant::ofEpochMilli))
            }
        )
    }

    @Test
    fun `with count only Shorts on, YouTube sessions are its Shorts time`() = blocking {
        db.usageDao().upsertSessions(listOf(usageRow(YOUTUBE, local(DAY, 10), "EVENTS", local(DAY, 11))))
        val shortsOnly = RoomUsageStore(db, shortsOnly = { true }) { PARIS }
        shortsOnly.startShorts(local(DAY, 10, 20))
        shortsOnly.endShorts(local(DAY, 10, 30))

        assertEquals(
            listOf(UsageSession(YOUTUBE, local(DAY, 10, 20), local(DAY, 10, 30))),
            shortsOnly.sessions(local(DAY, 0), local(NEXT_DAY, 0))
        )
        assertEquals(
            listOf(UsageSession(YOUTUBE, local(DAY, 10), local(DAY, 11))),
            store.sessions(local(DAY, 0), local(NEXT_DAY, 0))
        )
    }
}
