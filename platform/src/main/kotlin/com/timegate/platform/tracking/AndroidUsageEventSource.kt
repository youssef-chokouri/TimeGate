package com.timegate.platform.tracking

import android.annotation.SuppressLint
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.timegate.engine.ingest.UsageEvent
import com.timegate.engine.ingest.UsageEventSource
import com.timegate.engine.ingest.UsageEventType
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidUsageEventSource(context: Context) : UsageEventSource {
    private val usageStats = context.getSystemService(UsageStatsManager::class.java)

    override suspend fun events(from: Instant, to: Instant): List<UsageEvent> = withContext(Dispatchers.IO) {
        val system = usageStats.queryEvents(from.toEpochMilli(), to.toEpochMilli())
        val event = UsageEvents.Event()
        buildList {
            while (system.getNextEvent(event)) {
                val type = typeOf(event.eventType) ?: continue
                add(UsageEvent(type, Instant.ofEpochMilli(event.timeStamp), event.packageName, event.className))
            }
        }
    }

    // The newer constants are plain ints that older versions simply never report.
    @SuppressLint("InlinedApi")
    private fun typeOf(systemType: Int): UsageEventType? = when (systemType) {
        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.PAUSED
        UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.STOPPED
        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventType.SCREEN_OFF
        UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventType.KEYGUARD_SHOWN
        UsageEvents.Event.KEYGUARD_HIDDEN -> UsageEventType.UNLOCK
        UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventType.SHUTDOWN
        UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
        else -> null
    }
}
