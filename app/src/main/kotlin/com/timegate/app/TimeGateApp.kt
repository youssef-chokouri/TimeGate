package com.timegate.app

import android.app.Application
import com.timegate.data.MaintenanceRepository
import com.timegate.data.RoomUsageStore
import com.timegate.data.SettingsStore
import com.timegate.data.StatsRepository
import com.timegate.engine.anticheat.TrustedClock
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.Enforcer
import com.timegate.engine.ingest.IngestUsage
import com.timegate.platform.TimeGateHost
import com.timegate.platform.schedule.OpeningAlarm
import com.timegate.platform.tracking.IngestionWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class TimeGateApp :
    Application(),
    TimeGateHost {
    @Inject
    override lateinit var ingestUsage: IngestUsage

    @Inject
    override lateinit var enforcer: Enforcer

    @Inject
    override lateinit var enforcementStore: EnforcementStore

    @Inject
    override lateinit var statsRepository: StatsRepository

    @Inject
    override lateinit var usageStore: RoomUsageStore

    @Inject
    override lateinit var settingsStore: SettingsStore

    @Inject
    override lateinit var maintenance: MaintenanceRepository

    @Inject
    override lateinit var clock: TrustedClock

    override fun onCreate() {
        super.onCreate()
        IngestionWorker.schedule(this)
        // A force stop drops alarms; any later start of the process sets the next one again.
        MainScope().launch { OpeningAlarm.schedule(this@TimeGateApp) }
    }
}
