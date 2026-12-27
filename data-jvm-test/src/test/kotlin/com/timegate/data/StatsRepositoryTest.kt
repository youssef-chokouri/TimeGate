package com.timegate.data

import com.timegate.data.db.DeviceEventEntity
import com.timegate.data.db.EnforcementLogEntity
import com.timegate.data.db.UsageSessionEntity
import com.timegate.engine.enforce.SHORTS
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.engine.model.UsageSession
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class StatsRepositoryTest : DatabaseTest() {
    private val repo: StatsRepository get() = StatsRepository(db)
    private val from: Instant = local(DAY, 10)
    private val to: Instant = local(DAY, 13)

    private fun sessionRow(session: UsageSession) = UsageSessionEntity(
        packageName = session.packageName,
        startAt = ms(session.start),
        endAt = session.end?.let(::ms),
        source = "EVENTS",
        endReason = null,
        zoneId = "Europe/Paris"
    )

    private fun device(type: String, at: Instant) =
        DeviceEventEntity(type = type, at = ms(at), elapsedAt = 0, payload = null)

    private fun log(action: String, at: Instant) =
        EnforcementLogEntity(packageName = PKG, at = ms(at), action = action, reason = null, extraMs = null)

    @Test
    fun `sessions that overlap the range come back in start order`() = blocking {
        val before = UsageSession(PKG, local(DAY, 8), local(DAY, 10)) // ends exactly at from: out
        val first = UsageSession(PKG, local(DAY, 9), local(DAY, 10, 30)) // overlaps from: in
        val second = UsageSession(PKG, local(DAY, 11), local(DAY, 11, 30)) // inside: in
        val running = UsageSession(OTHER_PKG, local(DAY, 12), null) // still running: in
        val after = UsageSession(PKG, local(DAY, 13), local(DAY, 13, 30)) // starts exactly at to: out
        db.usageDao().upsertSessions(listOf(before, first, second, running, after).map(::sessionRow))

        assertEquals(listOf(first, second, running), repo.stats(from, to).sessions)
    }

    @Test
    fun `unlocks count UNLOCK events in the half-open range only`() = blocking {
        db.eventDao().insertDeviceEvent(device("UNLOCK", from.minusMillis(1))) // out
        db.eventDao().insertDeviceEvent(device("UNLOCK", from)) // in
        db.eventDao().insertDeviceEvent(device("UNLOCK", to.minusMillis(1))) // in
        db.eventDao().insertDeviceEvent(device("UNLOCK", to)) // out
        db.eventDao().insertDeviceEvent(device("SCREEN_OFF", local(DAY, 11))) // other type: out

        assertEquals(2, repo.stats(from, to).unlocks)
    }

    @Test
    fun `notifications are counted per app, and addNotification adds to the count`() = blocking {
        repo.addNotification(PKG, local(DAY, 10)) // in
        repo.addNotification(PKG, local(DAY, 12, 59)) // in
        repo.addNotification(PKG, to) // out
        repo.addNotification(OTHER_PKG, local(DAY, 11)) // in

        assertEquals(mapOf(PKG to 2, OTHER_PKG to 1), repo.stats(from, to).notifications)
    }

    @Test
    fun `blocks counts BLOCK log rows in the range only`() = blocking {
        db.eventDao().insertEnforcement(log("BLOCK", from)) // in
        db.eventDao().insertEnforcement(log("BLOCK", local(DAY, 11))) // in
        db.eventDao().insertEnforcement(log("BLOCK", to)) // out
        db.eventDao().insertEnforcement(log("WARN", local(DAY, 11))) // other action: out
        db.eventDao().insertEnforcement(log("EXTEND", local(DAY, 11))) // other action: out

        assertEquals(2, repo.stats(from, to).blocks)
    }

    @Test
    fun `with count only Shorts on, stats show YouTube's Shorts time only`() = blocking {
        val youtube = UsageSession(YOUTUBE, local(DAY, 10), local(DAY, 11))
        val shorts = UsageSession(SHORTS, local(DAY, 10, 20), local(DAY, 10, 30))
        db.usageDao().upsertSessions(listOf(sessionRow(youtube), sessionRow(shorts).copy(source = "SHORTS")))

        assertEquals(listOf(youtube), repo.stats(from, to).sessions)
        assertEquals(
            listOf(UsageSession(YOUTUBE, local(DAY, 10, 20), local(DAY, 10, 30))),
            StatsRepository(db) { true }.stats(from, to).sessions
        )
    }
}
