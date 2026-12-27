package com.timegate.platform

import com.timegate.data.MaintenanceRepository
import com.timegate.data.RoomUsageStore
import com.timegate.data.SettingsStore
import com.timegate.data.StatsRepository
import com.timegate.engine.anticheat.TrustedClock
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.Enforcer
import com.timegate.engine.ingest.IngestUsage

/** Implemented by the Application, so this module needs no dependency injection library. */
interface TimeGateHost {
    val ingestUsage: IngestUsage
    val enforcer: Enforcer
    val enforcementStore: EnforcementStore
    val statsRepository: StatsRepository
    val usageStore: RoomUsageStore
    val settingsStore: SettingsStore
    val maintenance: MaintenanceRepository
    val clock: TrustedClock
}
