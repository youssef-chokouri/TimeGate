package com.timegate.engine.ingest

import com.timegate.engine.model.UsageSession
import java.time.Duration
import java.time.Instant

enum class UsageEventType { RESUMED, PAUSED, STOPPED, SCREEN_OFF, KEYGUARD_SHOWN, UNLOCK, SHUTDOWN, STARTUP }

/** [packageName] and [activity] are set for RESUMED, PAUSED and STOPPED. */
data class UsageEvent(
    val type: UsageEventType,
    val at: Instant,
    val packageName: String? = null,
    val activity: String? = null
)

/**
 * Turns raw events into sessions, sorted by start. Sessions of one package separated by at most
 * [mergeGap] are one session. A still-running session has `end == null`.
 */
fun parseSessions(events: List<UsageEvent>, mergeGap: Duration = Duration.ofSeconds(2)): List<UsageSession> {
    val tracker = ForegroundTracker()
    events.sortedBy { it.at }.forEach(tracker::accept)
    return tracker.sessions()
        .groupBy { it.packageName }
        .values
        .flatMap { merge(it, mergeGap) }
        .sortedBy { it.start }
}

private class ForegroundTracker {
    private val resumed = mutableMapOf<String, MutableSet<String>>()
    private val openSince = mutableMapOf<String, Instant>()
    private val closed = mutableListOf<UsageSession>()
    private var lastAt: Instant? = null

    fun accept(event: UsageEvent) {
        when (event.type) {
            UsageEventType.RESUMED -> resume(event)
            UsageEventType.PAUSED, UsageEventType.STOPPED -> pause(event)
            UsageEventType.SCREEN_OFF, UsageEventType.KEYGUARD_SHOWN, UsageEventType.SHUTDOWN -> closeAll(event.at)
            // No shutdown event (crash, dead battery): end at the last thing we saw.
            UsageEventType.STARTUP -> closeAll(lastAt ?: event.at)
            UsageEventType.UNLOCK -> Unit
        }
        lastAt = event.at
    }

    fun sessions(): List<UsageSession> = closed + openSince.map { (pkg, start) -> UsageSession(pkg, start, null) }

    private fun resume(event: UsageEvent) {
        val pkg = requireNotNull(event.packageName)
        resumed.getOrPut(pkg, ::mutableSetOf) += event.activity.orEmpty()
        openSince.getOrPut(pkg) { event.at }
    }

    private fun pause(event: UsageEvent) {
        val pkg = requireNotNull(event.packageName)
        val activities = resumed[pkg] ?: return
        activities -= event.activity.orEmpty()
        if (activities.isEmpty()) close(pkg, event.at)
    }

    private fun close(pkg: String, at: Instant) {
        val start = openSince.remove(pkg) ?: return
        resumed.remove(pkg)
        closed += UsageSession(pkg, start, at)
    }

    private fun closeAll(at: Instant) = openSince.keys.toList().forEach { close(it, at) }
}

private fun merge(sessions: List<UsageSession>, mergeGap: Duration): List<UsageSession> {
    val merged = mutableListOf<UsageSession>()
    for (next in sessions.sortedBy { it.start }) {
        val last = merged.lastOrNull()
        val lastEnd = last?.end
        if (last != null && lastEnd != null && Duration.between(lastEnd, next.start) <= mergeGap) {
            merged[merged.lastIndex] = last.copy(end = next.end)
        } else {
            merged += next
        }
    }
    return merged.filter { it.end == null || it.end > it.start }
}
