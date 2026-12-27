package com.timegate.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class PackageCount(@ColumnInfo(name = "package_name") val packageName: String, val total: Int)

data class RuleWithGates(
    @Embedded val rule: AppRuleEntity,
    @Relation(parentColumn = "id", entityColumn = "rule_id") val gates: List<GateEntity>
)

@Suppress("TooManyFunctions")
@Dao
interface RuleDao {
    @Upsert
    suspend fun upsertApp(app: MonitoredAppEntity)

    @Upsert
    suspend fun upsertRule(rule: AppRuleEntity): Long

    @Insert
    suspend fun insertGates(gates: List<GateEntity>)

    @Query("DELETE FROM gate WHERE rule_id = :ruleId")
    suspend fun deleteGates(ruleId: Long)

    @Query("DELETE FROM monitored_app WHERE package_name = :packageName")
    suspend fun deleteApp(packageName: String)

    @Transaction
    @Query("SELECT * FROM app_rule WHERE package_name = :packageName")
    suspend fun rule(packageName: String): RuleWithGates?

    @Transaction
    @Query("SELECT * FROM app_rule")
    fun rules(): Flow<List<RuleWithGates>>

    @Transaction
    @Query("SELECT * FROM app_rule")
    suspend fun allRules(): List<RuleWithGates>

    /** Returns the rule id. `rule.id` must be the existing id when the package already has a rule. */
    @Transaction
    suspend fun saveRule(app: MonitoredAppEntity, rule: AppRuleEntity, gates: List<GateEntity>): Long {
        upsertApp(app)
        // Upsert returns -1 when it updated an existing row.
        val inserted = upsertRule(rule)
        val ruleId = if (inserted == -1L) rule.id else inserted
        replaceGates(ruleId, gates)
        return ruleId
    }

    /** For a rule that already exists. */
    @Transaction
    suspend fun replaceRule(rule: AppRuleEntity, gates: List<GateEntity>) {
        upsertRule(rule)
        replaceGates(rule.id, gates)
    }

    @Transaction
    suspend fun replaceGates(ruleId: Long, gates: List<GateEntity>) {
        deleteGates(ruleId)
        insertGates(gates.map { it.copy(id = 0, ruleId = ruleId) })
    }

    @Query("DELETE FROM monitored_app")
    suspend fun deleteAllApps()

    /** Replaces every rule at once. */
    @Transaction
    suspend fun replaceAll(rules: List<Triple<MonitoredAppEntity, AppRuleEntity, List<GateEntity>>>) {
        deleteAllApps()
        rules.forEach { (app, rule, gates) -> saveRule(app, rule, gates) }
    }

    @Query("SELECT label FROM monitored_app WHERE package_name = :packageName")
    suspend fun label(packageName: String): String?
}

@Suppress("TooManyFunctions")
@Dao
interface UsageDao {
    @Upsert
    suspend fun upsertSessions(sessions: List<UsageSessionEntity>)

    /** Sessions overlapping `[from, to)`. */
    @Query("SELECT * FROM usage_session WHERE start_at < :to AND (end_at IS NULL OR end_at > :from) ORDER BY start_at")
    suspend fun sessionsBetween(from: Long, to: Long): List<UsageSessionEntity>

    @Query("SELECT * FROM usage_session WHERE end_at IS NULL")
    suspend fun openSessions(): List<UsageSessionEntity>

    @Query("UPDATE usage_session SET end_at = :at WHERE source = 'SHORTS' AND end_at IS NULL")
    suspend fun closeShorts(at: Long)

    @Upsert
    suspend fun upsertDaily(rows: List<DailyUsageEntity>)

    @Query("SELECT * FROM daily_usage WHERE date BETWEEN :fromDate AND :toDate ORDER BY date")
    fun daily(fromDate: String, toDate: String): Flow<List<DailyUsageEntity>>

    @Query("SELECT last_event_at FROM ingest_cursor WHERE id = 1")
    suspend fun cursor(): Long?

    @Upsert
    suspend fun setCursor(cursor: IngestCursorEntity)

    @Query("DELETE FROM usage_session WHERE source = 'EVENTS' AND start_at >= :from AND start_at < :to")
    suspend fun deleteEventSessions(from: Long, to: Long)

    @Query("DELETE FROM device_event WHERE type = 'UNLOCK' AND at >= :from AND at < :to")
    suspend fun deleteUnlocks(from: Long, to: Long)

    @Insert
    suspend fun insertDeviceEvents(events: List<DeviceEventEntity>)

    @Transaction
    suspend fun replaceFromEvents(
        from: Long,
        to: Long,
        sessions: List<UsageSessionEntity>,
        unlocks: List<DeviceEventEntity>,
        cursor: IngestCursorEntity
    ) {
        deleteEventSessions(from, to)
        deleteUnlocks(from, to)
        upsertSessions(sessions)
        insertDeviceEvents(unlocks)
        setCursor(cursor)
    }

    @Query("DELETE FROM usage_session WHERE end_at < :before")
    suspend fun pruneSessions(before: Long)

    @Query("DELETE FROM daily_usage WHERE date < :beforeDate")
    suspend fun pruneDaily(beforeDate: String)
}

@Suppress("TooManyFunctions")
@Dao
interface EventDao {
    @Insert
    suspend fun insertDeviceEvent(event: DeviceEventEntity)

    @Insert
    suspend fun insertNotification(event: NotificationEventEntity)

    @Insert
    suspend fun insertEnforcement(entry: EnforcementLogEntity)

    @Query("SELECT COUNT(*) FROM device_event WHERE type = :type AND at >= :from AND at < :to")
    suspend fun countDeviceEvents(type: String, from: Long, to: Long): Int

    @Query(
        "SELECT COUNT(*) FROM notification_event " +
            "WHERE package_name = :packageName AND posted_at >= :from AND posted_at < :to"
    )
    suspend fun countNotifications(packageName: String, from: Long, to: Long): Int

    @Query(
        "SELECT package_name, COUNT(*) AS total FROM notification_event " +
            "WHERE posted_at >= :from AND posted_at < :to GROUP BY package_name"
    )
    suspend fun notificationCounts(from: Long, to: Long): List<PackageCount>

    @Query("SELECT COUNT(*) FROM enforcement_log WHERE action = 'BLOCK' AND at >= :from AND at < :to")
    suspend fun countBlocks(from: Long, to: Long): Int

    @Query("SELECT MAX(at) FROM enforcement_log WHERE package_name = :packageName AND action = 'EXTEND'")
    suspend fun lastExtraTimeAt(packageName: String): Long?

    @Query(
        "SELECT COALESCE(SUM(extra_ms), 0) FROM enforcement_log " +
            "WHERE package_name = :packageName AND action = 'EXTEND' AND at >= :from AND at < :to"
    )
    suspend fun extraMs(packageName: String, from: Long, to: Long): Long

    @Query("DELETE FROM device_event WHERE at < :before")
    suspend fun pruneDeviceEvents(before: Long)

    @Query("DELETE FROM notification_event WHERE posted_at < :before")
    suspend fun pruneNotifications(before: Long)

    @Query("DELETE FROM enforcement_log WHERE at < :before")
    suspend fun pruneEnforcement(before: Long)
}

@Suppress("TooManyFunctions")
@Dao
interface FocusDao {
    @Upsert
    suspend fun upsertSchedule(schedule: FocusScheduleEntity): Long

    @Query("DELETE FROM focus_schedule WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("DELETE FROM focus_schedule")
    suspend fun deleteAllSchedules()

    @Transaction
    suspend fun replaceSchedules(schedules: List<FocusScheduleEntity>) {
        deleteAllSchedules()
        schedules.forEach { upsertSchedule(it) }
    }

    @Query("SELECT * FROM focus_schedule")
    fun schedules(): Flow<List<FocusScheduleEntity>>

    @Upsert
    suspend fun upsertFocusApps(apps: List<FocusAppEntity>)

    @Query("DELETE FROM focus_app WHERE schedule_id = :scheduleId")
    suspend fun deleteFocusApps(scheduleId: Long)

    @Query("SELECT * FROM focus_app")
    fun focusApps(): Flow<List<FocusAppEntity>>

    @Transaction
    suspend fun replaceFocusApps(scheduleId: Long, apps: List<FocusAppEntity>) {
        deleteFocusApps(scheduleId)
        upsertFocusApps(apps)
    }
}
