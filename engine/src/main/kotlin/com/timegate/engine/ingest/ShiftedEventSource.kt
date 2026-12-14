package com.timegate.engine.ingest

import java.time.Duration
import java.time.Instant

/**
 * The system stamps usage events with the wall clock. While that clock is [offset] ahead of the trusted
 * time, ask for the shifted range and move the events back.
 */
class ShiftedEventSource(private val source: UsageEventSource, private val offset: () -> Duration) : UsageEventSource {
    override suspend fun events(from: Instant, to: Instant): List<UsageEvent> {
        val shift = offset()
        return source.events(from + shift, to + shift).map { it.copy(at = it.at - shift) }
    }
}
