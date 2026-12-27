package com.timegate.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/* Instants are epoch ms UTC, gate times are local minutes of day, days are a bit mask (bit 0 = Monday). */

@Entity(tableName = "monitored_app")
data class MonitoredAppEntity(
    @PrimaryKey @ColumnInfo(name = "package_name") val packageName: String,
    val label: String,
    @ColumnInfo(name = "is_monitored") val isMonitored: Boolean,
    @ColumnInfo(name = "added_at") val addedAt: Long
)

@Entity(
    tableName = "app_rule",
    foreignKeys = [
        ForeignKey(
            entity = MonitoredAppEntity::class,
            parentColumns = ["package_name"],
            childColumns = ["package_name"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("package_name", unique = true)]
)
data class AppRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "daily_limit_ms") val dailyLimitMs: Long?,
    @ColumnInfo(name = "open_gate_cap_ms") val openGateCapMs: Long?,
    @ColumnInfo(name = "warn_before_ms") val warnBeforeMs: Long,
    @ColumnInfo(name = "extra_time_enabled") val extraTimeEnabled: Boolean,
    val enabled: Boolean,
    @ColumnInfo(name = "pending_json") val pendingJson: String?,
    @ColumnInfo(name = "pending_effective_at") val pendingEffectiveAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(
    tableName = "gate",
    foreignKeys = [
        ForeignKey(
            entity = AppRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["rule_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("rule_id", "type")]
)
data class GateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "rule_id") val ruleId: Long,
    /** `OPEN` or `CLOSED`. */
    val type: String,
    @ColumnInfo(name = "start_min") val startMin: Int,
    @ColumnInfo(name = "end_min") val endMin: Int,
    @ColumnInfo(name = "days_mask") val daysMask: Int,
    val label: String?
)

@Entity(
    tableName = "usage_session",
    indices = [Index("package_name", "start_at"), Index("start_at"), Index("end_at")]
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "start_at") val startAt: Long,
    /** NULL while the session is running. */
    @ColumnInfo(name = "end_at") val endAt: Long?,
    /** `EVENTS`, `LIVE` or `SHORTS` (time on YouTube's Shorts screen, from the accessibility service). */
    val source: String,
    @ColumnInfo(name = "end_reason") val endReason: String?,
    @ColumnInfo(name = "zone_id") val zoneId: String
)

@Entity(tableName = "daily_usage", primaryKeys = ["date", "package_name"], indices = [Index("date")])
data class DailyUsageEntity(
    /** ISO local date. */
    val date: String,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "total_ms") val totalMs: Long,
    @ColumnInfo(name = "counted_ms") val countedMs: Long,
    @ColumnInfo(name = "gate_ms") val gateMs: Long,
    val launches: Int,
    val notifications: Int
)

@Entity(tableName = "device_event", indices = [Index("type", "at")])
data class DeviceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val at: Long,
    @ColumnInfo(name = "elapsed_at") val elapsedAt: Long,
    val payload: String?
)

@Entity(tableName = "notification_event", indices = [Index("package_name", "posted_at")])
data class NotificationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    @ColumnInfo(name = "posted_at") val postedAt: Long
)

@Entity(tableName = "focus_schedule")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "days_mask") val daysMask: Int,
    @ColumnInfo(name = "start_min") val startMin: Int,
    @ColumnInfo(name = "end_min") val endMin: Int,
    val enabled: Boolean
)

/** `scheduleId = 0` is manual focus, so there is no foreign key to `focus_schedule`. */
@Entity(tableName = "focus_app", primaryKeys = ["schedule_id", "package_name"], indices = [Index("package_name")])
data class FocusAppEntity(
    @ColumnInfo(name = "schedule_id") val scheduleId: Long,
    @ColumnInfo(name = "package_name") val packageName: String
)

@Entity(tableName = "enforcement_log", indices = [Index("at")])
data class EnforcementLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "package_name") val packageName: String,
    val at: Long,
    /** `BLOCK`, `WARN`, `EXTEND` or `ALLOW_GATE`. */
    val action: String,
    val reason: String?,
    @ColumnInfo(name = "extra_ms") val extraMs: Long?
)

@Entity(tableName = "ingest_cursor")
data class IngestCursorEntity(@PrimaryKey val id: Int = 1, @ColumnInfo(name = "last_event_at") val lastEventAt: Long)
