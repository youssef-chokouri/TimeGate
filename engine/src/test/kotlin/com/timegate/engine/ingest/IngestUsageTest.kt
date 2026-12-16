package com.timegate.engine.ingest

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.Usage
import com.timegate.engine.session
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

private class FakeSource : UsageEventSource {
    var events: List<UsageEvent> = emptyList()
    val calls = mutableListOf<Pair<Instant, Instant>>()

    override suspend fun events(from: Instant, to: Instant): List<UsageEvent> {
        calls += (from to to)
        return events.filter { it.at >= from && it.at < to }
    }
}

private class FakeStore(var storedCursor: Instant? = null, var storedRules: List<AppRule> = emptyList()) : UsageStore {
    var storedSessions: List<UsageSession> = emptyList()
    var storedUnlocks: List<Instant> = emptyList()
    val replaceCalls = mutableListOf<Instant>()
    val savedDates = mutableListOf<LocalDate>()
    val saved = mutableMapOf<LocalDate, List<DailyTotals>>()

    override suspend fun cursor(): Instant? = storedCursor

    override suspend fun replace(
        from: Instant,
        to: Instant,
        sessions: List<UsageSession>,
        unlocks: List<Instant>,
        nextCursor: Instant
    ) {
        replaceCalls += nextCursor
        storedSessions = storedSessions.filterNot { it.start >= from && it.start < to } + sessions
        storedUnlocks = storedUnlocks.filterNot { it >= from && it < to } + unlocks
        storedCursor = nextCursor
    }

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> =
        storedSessions.filter { it.start < to && (it.end == null || it.end > from) }

    override suspend fun rules(): List<AppRule> = storedRules

    override suspend fun saveDaily(date: LocalDate, totals: List<DailyTotals>) {
        savedDates += date
        saved[date] = totals
    }
}

private fun resumed(at: Instant, pkg: String = PKG, activity: String = "Main") =
    UsageEvent(UsageEventType.RESUMED, at, pkg, activity)

private fun paused(at: Instant, pkg: String = PKG, activity: String = "Main") =
    UsageEvent(UsageEventType.PAUSED, at, pkg, activity)

private fun unlock(at: Instant) = UsageEvent(UsageEventType.UNLOCK, at)

private fun ingestAt(source: FakeSource, store: FakeStore, now: Instant, zone: ZoneId = PARIS) = runBlocking {
    IngestUsage(source, store, Clock.fixed(now, ZoneOffset.UTC)) { zone }.invoke()
}

class IngestUsageTest {
    @Test
    fun `first run without a cursor reads from 30 days before now`() {
        val source = FakeSource()
        val now = local(DAY, 12)
        ingestAt(source, FakeStore(), now)
        assertEquals(listOf((now.minus(Duration.ofDays(30)) to now)), source.calls)
    }

    @Test
    fun `an existing cursor in the past is the read start`() {
        val source = FakeSource()
        val now = local(DAY, 12)
        val cursor = local(DAY, 10)
        ingestAt(source, FakeStore(storedCursor = cursor), now)
        assertEquals(listOf(cursor to now), source.calls)
    }

    @Test
    fun `a cursor after now is clamped to now when the clock is set back`() {
        val source = FakeSource()
        val now = local(DAY, 11)
        ingestAt(source, FakeStore(storedCursor = local(DAY, 13)), now)
        assertEquals(listOf(now to now), source.calls)
    }

    @Test
    fun `empty events write nothing and keep the cursor and rows unchanged`() {
        val cursor = local(DAY, 9)
        val store = FakeStore(storedCursor = cursor)
        ingestAt(FakeSource(), store, local(DAY, 12))
        assertEquals(emptyList(), store.replaceCalls)
        assertEquals(emptyList(), store.savedDates)
        assertEquals(cursor, store.storedCursor)
    }

    @Test
    fun `nextCursor is the earliest start of the still running sessions`() {
        val source = FakeSource().apply {
            events = listOf(
                resumed(local(DAY, 10), activity = "a"),
                resumed(local(DAY, 10, 10), pkg = OTHER_PKG)
            )
        }
        val store = FakeStore()
        ingestAt(source, store, local(DAY, 11))
        assertEquals(listOf(local(DAY, 10)), store.replaceCalls)
        assertEquals(local(DAY, 10), store.storedCursor)
    }

    @Test
    fun `nextCursor is now when no session is still running`() {
        val source = FakeSource().apply {
            events = listOf(resumed(local(DAY, 10)), paused(local(DAY, 10, 30)))
        }
        val store = FakeStore()
        val now = local(DAY, 11)
        ingestAt(source, store, now)
        assertEquals(now, store.storedCursor)
    }

    @Test
    fun `running twice with the same events stores the same sessions without duplicates`() {
        val source = FakeSource().apply {
            events = listOf(resumed(local(DAY, 10)), paused(local(DAY, 10, 30)))
        }
        val store = FakeStore()
        val now = local(DAY, 11)
        ingestAt(source, store, now)
        val afterFirst = store.storedSessions
        ingestAt(source, store, now)
        assertEquals(afterFirst, store.storedSessions)

        // Force the same events to be read again: the replace must still leave one copy.
        store.storedCursor = local(DAY, 9)
        ingestAt(source, store, now)
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 30))), store.storedSessions)
    }

    @Test
    fun `a session still open at the first run is completed by the second run`() {
        val source = FakeSource().apply { events = listOf(resumed(local(DAY, 10))) }
        val store = FakeStore()
        ingestAt(source, store, local(DAY, 10, 20))
        assertEquals(listOf(session(local(DAY, 10), null)), store.storedSessions)
        assertEquals(local(DAY, 10), store.storedCursor)

        source.events = listOf(resumed(local(DAY, 10)), paused(local(DAY, 10, 30)))
        ingestAt(source, store, local(DAY, 11))
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 30))), store.storedSessions)
        assertEquals(mins(30), store.saved.getValue(DAY).single().usage.total)
    }

    @Test
    fun `unlock events are stored and never open or close a session`() {
        val source = FakeSource().apply {
            events = listOf(resumed(local(DAY, 10)), unlock(local(DAY, 10, 10)), paused(local(DAY, 10, 30)))
        }
        val store = FakeStore()
        ingestAt(source, store, local(DAY, 11))
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 30))), store.storedSessions)
        assertEquals(listOf(local(DAY, 10, 10)), store.storedUnlocks)
    }

    @Test
    fun `a clock set back does not delete stored sessions that start after now`() {
        // OTHER_PKG is still running since 10:00, so the cursor stays at 10:00 after the first run.
        val source = FakeSource().apply {
            events = listOf(
                resumed(local(DAY, 10), pkg = OTHER_PKG),
                resumed(local(DAY, 12)),
                paused(local(DAY, 13))
            )
        }
        val store = FakeStore()
        ingestAt(source, store, local(DAY, 13, 1))
        val stored = session(local(DAY, 12), local(DAY, 13))
        assertEquals(local(DAY, 10), store.storedCursor)

        // Clock set back to 11:00: the window [10:00, 11:00) is non-empty, so the run really writes.
        source.events = source.events + listOf(
            resumed(local(DAY, 10, 30)),
            paused(local(DAY, 10, 40))
        )
        ingestAt(source, store, local(DAY, 11))

        assertEquals(2, store.replaceCalls.size)
        assertEquals(
            listOf(
                session(local(DAY, 10), null, OTHER_PKG),
                session(local(DAY, 10, 30), local(DAY, 10, 40)),
                stored
            ),
            store.storedSessions.sortedBy { it.start }
        )
    }

    @Test
    fun `a run after the 07-00 day start refreshes yesterday and today`() {
        val source = FakeSource().apply { events = listOf(resumed(local(NEXT_DAY, 5))) }
        val store = FakeStore()
        ingestAt(source, store, local(NEXT_DAY, 6))

        source.events = listOf(resumed(local(NEXT_DAY, 5)), paused(local(NEXT_DAY, 7, 20)))
        store.savedDates.clear()
        ingestAt(source, store, local(NEXT_DAY, 7, 30))

        assertEquals(listOf(DAY, NEXT_DAY), store.savedDates)
        assertEquals(
            listOf(DailyTotals(PKG, Usage(mins(120), Duration.ZERO, Duration.ZERO), launches = 1)),
            store.saved.getValue(DAY)
        )
        assertEquals(
            listOf(DailyTotals(PKG, Usage(mins(20), Duration.ZERO, Duration.ZERO), launches = 0)),
            store.saved.getValue(NEXT_DAY)
        )
    }
}
