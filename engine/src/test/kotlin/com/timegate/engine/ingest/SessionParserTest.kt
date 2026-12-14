package com.timegate.engine.ingest

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.session
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

private fun resumed(at: Instant, pkg: String = PKG, activity: String = "Main") =
    UsageEvent(UsageEventType.RESUMED, at, pkg, activity)

private fun paused(at: Instant, pkg: String = PKG, activity: String = "Main") =
    UsageEvent(UsageEventType.PAUSED, at, pkg, activity)

private fun stopped(at: Instant, pkg: String = PKG, activity: String = "Main") =
    UsageEvent(UsageEventType.STOPPED, at, pkg, activity)

private fun marker(type: UsageEventType, at: Instant) = UsageEvent(type, at)

class SessionParserTest {
    @Test
    fun `Q27 reboot mid session closes the session at shutdown`() {
        val events = listOf(
            resumed(local(DAY, 10)),
            marker(UsageEventType.SHUTDOWN, local(DAY, 10, 20)),
            marker(UsageEventType.STARTUP, local(DAY, 10, 25))
        )
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 20))), parseSessions(events))
    }

    @Test
    fun `Q28 killed mid session with no shutdown closes at the last event before startup`() {
        val events = listOf(
            resumed(local(DAY, 10)),
            resumed(local(DAY, 10, 40), pkg = OTHER_PKG),
            marker(UsageEventType.STARTUP, local(DAY, 11))
        )
        val ours = parseSessions(events).filter { it.packageName == PKG }
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 40))), ours)
    }

    @Test
    fun `Q29 split screen gives each package its own session`() {
        val events = listOf(
            resumed(local(DAY, 10), activity = "a"),
            resumed(local(DAY, 10, 10), pkg = OTHER_PKG, activity = "b"),
            paused(local(DAY, 10, 20), pkg = OTHER_PKG, activity = "b"),
            paused(local(DAY, 10, 30), activity = "a")
        )
        assertEquals(
            listOf(
                session(local(DAY, 10), local(DAY, 10, 30)),
                session(local(DAY, 10, 10), local(DAY, 10, 20), OTHER_PKG)
            ),
            parseSessions(events)
        )
    }

    @Test
    fun `Q30 activity hop with a 300 ms gap is one session`() {
        val events = listOf(
            resumed(local(DAY, 10), activity = "Main"),
            paused(local(DAY, 10, 5), activity = "Main"),
            resumed(local(DAY, 10, 5).plusMillis(300), activity = "Detail"),
            stopped(local(DAY, 10, 10), activity = "Detail")
        )
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 10))), parseSessions(events))
    }

    @Test
    fun `Q31 screen off ends the session`() {
        val events = listOf(resumed(local(DAY, 10)), marker(UsageEventType.SCREEN_OFF, local(DAY, 10, 10)))
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 10))), parseSessions(events))
    }

    @Test
    fun `unsorted events give the same sessions as sorted events`() {
        val ordered = listOf(
            resumed(local(DAY, 10), activity = "a"),
            resumed(local(DAY, 10, 10), pkg = OTHER_PKG, activity = "b"),
            paused(local(DAY, 10, 20), pkg = OTHER_PKG, activity = "b"),
            paused(local(DAY, 10, 30), activity = "a")
        )
        val expected = listOf(
            session(local(DAY, 10), local(DAY, 10, 30)),
            session(local(DAY, 10, 10), local(DAY, 10, 20), OTHER_PKG)
        )
        assertEquals(expected, parseSessions(ordered.reversed()))
    }

    @Test
    fun `screen off, keyguard and shutdown each close every open session`() {
        for (type in listOf(UsageEventType.SCREEN_OFF, UsageEventType.KEYGUARD_SHOWN, UsageEventType.SHUTDOWN)) {
            val events = listOf(
                resumed(local(DAY, 10)),
                resumed(local(DAY, 10, 5), pkg = OTHER_PKG),
                marker(type, local(DAY, 10, 10))
            )
            val expected = listOf(
                session(local(DAY, 10), local(DAY, 10, 10)),
                session(local(DAY, 10, 5), local(DAY, 10, 10), OTHER_PKG)
            )
            assertEquals(expected, parseSessions(events), "closed by $type")
        }
    }

    @Test
    fun `hop gap of exactly 2 s merges and 2001 ms does not`() {
        fun hop(gap: Duration): List<com.timegate.engine.model.UsageSession> {
            val resumeAt = local(DAY, 10, 5).plus(gap)
            return parseSessions(
                listOf(
                    resumed(local(DAY, 10), activity = "Main"),
                    paused(local(DAY, 10, 5), activity = "Main"),
                    resumed(resumeAt, activity = "Detail"),
                    stopped(local(DAY, 10, 10), activity = "Detail")
                )
            )
        }
        assertEquals(listOf(session(local(DAY, 10), local(DAY, 10, 10))), hop(Duration.ofMillis(2000)))
        assertEquals(
            listOf(
                session(local(DAY, 10), local(DAY, 10, 5)),
                session(local(DAY, 10, 5).plusMillis(2001), local(DAY, 10, 10))
            ),
            hop(Duration.ofMillis(2001))
        )
    }

    @Test
    fun `a still running session has no end`() {
        assertEquals(listOf(session(local(DAY, 10), null)), parseSessions(listOf(resumed(local(DAY, 10)))))
    }
}
