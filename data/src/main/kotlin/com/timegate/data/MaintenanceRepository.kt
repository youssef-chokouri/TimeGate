package com.timegate.data

import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.report.Cutoffs

class MaintenanceRepository(private val database: TimeGateDatabase) {
    /** Deletes history older than [cutoffs]. A running session is never deleted. */
    suspend fun prune(cutoffs: Cutoffs) {
        val before = cutoffs.eventsBefore.toEpochMilli()
        database.usageDao().pruneSessions(before)
        database.usageDao().pruneDaily(cutoffs.dailyBefore.toString())
        database.eventDao().pruneDeviceEvents(before)
        database.eventDao().pruneNotifications(before)
        database.eventDao().pruneEnforcement(before)
    }
}
