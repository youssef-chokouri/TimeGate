package com.timegate.app

import android.app.Application
import com.timegate.data.MaintenanceRepository
import com.timegate.data.SettingsStore
import com.timegate.data.StatsRepository
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.Enforcer
import com.timegate.engine.ingest.IngestUsage
import com.timegate.platform.TimeGateHost
import com.timegate.platform.tracking.IngestionWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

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
    override lateinit var settingsStore: SettingsStore

    @Inject
    override lateinit var maintenance: MaintenanceRepository

    override fun onCreate() {
        super.onCreate()
        IngestionWorker.schedule(this)
    }
}
