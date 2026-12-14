package com.timegate.app

import android.app.Application
import com.timegate.engine.ingest.IngestUsage
import com.timegate.platform.tracking.IngestionHost
import com.timegate.platform.tracking.IngestionWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class TimeGateApp :
    Application(),
    IngestionHost {
    @Inject
    override lateinit var ingestUsage: IngestUsage

    override fun onCreate() {
        super.onCreate()
        IngestionWorker.schedule(this)
    }
}
