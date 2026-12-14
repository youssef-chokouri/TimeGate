package com.timegate.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/** Schema version 1. Every later version needs a migration; destructive fallback is not allowed. */
@Database(
    entities = [
        MonitoredAppEntity::class,
        AppRuleEntity::class,
        GateEntity::class,
        UsageSessionEntity::class,
        DailyUsageEntity::class,
        DeviceEventEntity::class,
        NotificationEventEntity::class,
        FocusScheduleEntity::class,
        FocusAppEntity::class,
        EnforcementLogEntity::class,
        IngestCursorEntity::class,
    ],
    version = 1,
)
abstract class TimeGateDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao

    abstract fun usageDao(): UsageDao

    abstract fun eventDao(): EventDao

    abstract fun focusDao(): FocusDao
}
