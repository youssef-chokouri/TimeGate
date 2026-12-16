package com.timegate.engine.ingest

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.dailyTotals
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The system's usage event log. Returns nothing without the usage-access permission. */
fun interface UsageEventSource {
    suspend fun events(from: Instant, to: Instant): List<UsageEvent>
}

/** Storage port, implemented with Room in `:data`. */
interface UsageStore {
    /** Where the next ingestion starts reading; null before the first one. */
    suspend fun cursor(): Instant?

    /**
     * Atomically replaces the event-derived sessions that start in `[from, to)` and the unlocks
     * in `[from, to)`, and saves [nextCursor].
     */
    suspend fun replace(
        from: Instant,
        to: Instant,
        sessions: List<UsageSession>,
        unlocks: List<Instant>,
        nextCursor: Instant
    )

    /** Every stored session overlapping `[from, to)`. */
    suspend fun sessions(from: Instant, to: Instant): List<UsageSession>

    /** Enabled rules only. */
    suspend fun rules(): List<AppRule>

    /** Inserts or overwrites the rows for [date]. */
    suspend fun saveDaily(date: LocalDate, totals: List<DailyTotals>)
}

// The system keeps raw events for a few days only; asking for more costs nothing.
private val FIRST_RUN_LOOK_BACK = Duration.ofDays(30)

/**
 * Copies new system usage events into the store and refreshes the daily totals of every day touched.
 * Running it again with the same events changes nothing.
 */
class IngestUsage(
    private val source: UsageEventSource,
    private val store: UsageStore,
    private val clock: Clock,
    private val zone: () -> ZoneId
) {
    private val mutex = Mutex()

    suspend operator fun invoke(): Unit = mutex.withLock {
        val now = clock.instant()
        // A cursor in the future means the clock was set back; rows after `now` are left alone.
        val from = minOf(store.cursor() ?: (now - FIRST_RUN_LOOK_BACK), now)
        val events = source.events(from, now)
        // No events can also mean the permission is gone: never erase stored usage for that.
        if (events.isEmpty()) return@withLock
        val sessions = parseSessions(events)
        val unlocks = events.filter { it.type == UsageEventType.UNLOCK }.map { it.at }
        // Read a running session again next time, from its start, until it ends.
        val nextCursor = sessions.filter { it.end == null }.minOfOrNull { it.start } ?: now
        store.replace(from, now, sessions, unlocks, nextCursor)
        refreshDailyTotals(from, now)
    }

    private suspend fun refreshDailyTotals(from: Instant, now: Instant) {
        val zoneId = zone()
        val rules = store.rules()
        val today = quotaDate(now, zoneId)
        var date = quotaDate(from, zoneId)
        while (date <= today) {
            val day = quotaDay(date, zoneId)
            val totals = dailyTotals(date, store.sessions(day.start, day.end), rules, zoneId, now)
            // Days before the system's oldest event have nothing to add and must not erase history.
            if (totals.isNotEmpty()) store.saveDaily(date, totals)
            date = date.plusDays(1)
        }
    }
}
