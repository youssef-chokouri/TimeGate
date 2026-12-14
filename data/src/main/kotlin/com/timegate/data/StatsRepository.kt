package com.timegate.data

import com.timegate.data.db.NotificationEventEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.model.UsageSession
import java.time.Instant

/** What the screens show about `[from, to)`. */
data class Stats(
    val sessions: List<UsageSession>,
    val unlocks: Int,
    /** Per app; apps without any are absent. */
    val notifications: Map<String, Int>,
    val blocks: Int
)

class StatsRepository(private val database: TimeGateDatabase) {
    private val usage = database.usageDao()
    private val events = database.eventDao()

    suspend fun stats(from: Instant, to: Instant): Stats {
        val start = from.toEpochMilli()
        val end = to.toEpochMilli()
        return Stats(
            sessions = usage.sessionsBetween(start, end).map {
                UsageSession(it.packageName, Instant.ofEpochMilli(it.startAt), it.endAt?.let(Instant::ofEpochMilli))
            },
            unlocks = events.countDeviceEvents("UNLOCK", start, end),
            notifications = events.notificationCounts(start, end).associate { it.packageName to it.total },
            blocks = events.countBlocks(start, end)
        )
    }

    suspend fun addNotification(packageName: String, at: Instant) {
        events.insertNotification(NotificationEventEntity(packageName = packageName, postedAt = at.toEpochMilli()))
    }
}
