package com.timegate.data

import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.DeviceEventEntity
import com.timegate.data.db.EnforcementLogEntity
import com.timegate.data.db.NotificationEventEntity
import com.timegate.data.db.UsageSessionEntity
import com.timegate.engine.report.Cutoffs
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class MaintenanceRepositoryTest : DatabaseTest() {
    private val before: Instant = local(DAY, 0)
    private val cutoffs = Cutoffs(eventsBefore = before, dailyBefore = DAY.minusDays(365))

    private fun usageRow(start: Instant, end: Instant?) = UsageSessionEntity(
        packageName = PKG,
        startAt = ms(start),
        endAt = end?.let(::ms),
        source = "EVENTS",
        endReason = null,
        zoneId = "Europe/Paris"
    )

    private fun enforcement(at: Instant) = EnforcementLogEntity(
        packageName = PKG,
        at = ms(at),
        action = "BLOCK",
        reason = null,
        extraMs = null
    )

    private fun daily(date: String) = DailyUsageEntity(
        date = date,
        packageName = PKG,
        totalMs = 1,
        countedMs = 1,
        gateMs = 0,
        launches = 0,
        notifications = 0
    )

    @Test
    fun `prune deletes history that ended before the cutoff and keeps newer rows and running sessions`() = blocking {
        db.usageDao().upsertSessions(
            listOf(
                usageRow(before.minusSeconds(3600), before.minusMillis(1)), // ended before cutoff: deleted
                usageRow(before.minusSeconds(3600), before), // ends exactly at cutoff: kept
                usageRow(before.minusSeconds(2 * 86_400), null), // running, started long ago: kept
                usageRow(before.plusSeconds(60), before.plusSeconds(120)) // newer: kept
            )
        )
        db.eventDao().insertDeviceEvent(
            DeviceEventEntity(type = "UNLOCK", at = ms(before.minusMillis(1)), elapsedAt = 0, payload = null)
        )
        db.eventDao().insertDeviceEvent(
            DeviceEventEntity(type = "UNLOCK", at = ms(before), elapsedAt = 0, payload = null)
        )
        db.eventDao().insertDeviceEvent(
            DeviceEventEntity(type = "UNLOCK", at = ms(before.plusSeconds(60)), elapsedAt = 0, payload = null)
        )
        db.eventDao().insertNotification(
            NotificationEventEntity(packageName = PKG, postedAt = ms(before.minusMillis(1)))
        )
        db.eventDao().insertNotification(NotificationEventEntity(packageName = PKG, postedAt = ms(before)))
        db.eventDao().insertEnforcement(enforcement(before.minusMillis(1)))
        db.eventDao().insertEnforcement(enforcement(before))
        db.usageDao().upsertDaily(
            listOf(daily(DAY.minusDays(366).toString()), daily(cutoffs.dailyBefore.toString()), daily(DAY.toString()))
        )

        MaintenanceRepository(db).prune(cutoffs)

        assertEquals(3L, scalarLong("SELECT COUNT(*) FROM usage_session"))
        assertEquals(1, db.usageDao().openSessions().size)
        assertEquals(2L, scalarLong("SELECT COUNT(*) FROM device_event"))
        assertEquals(1L, scalarLong("SELECT COUNT(*) FROM notification_event"))
        assertEquals(1L, scalarLong("SELECT COUNT(*) FROM enforcement_log"))
        assertEquals(2L, scalarLong("SELECT COUNT(*) FROM daily_usage"))
    }
}
