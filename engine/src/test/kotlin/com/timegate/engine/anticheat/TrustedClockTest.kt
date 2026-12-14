package com.timegate.engine.anticheat

import com.timegate.engine.mins
import com.timegate.engine.time.ElapsedClock
import com.timegate.engine.utc
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val START: Instant = utc("2026-06-15T08:00:00Z")
private val ELAPSED0: Duration = Duration.ofSeconds(1_000)

private class MemoryAnchors(var stored: ClockAnchor? = null) : AnchorStore {
    val saves = mutableListOf<ClockAnchor>()

    override fun load(): ClockAnchor? = stored

    override fun save(anchor: ClockAnchor) {
        stored = anchor
        saves += anchor
    }
}

/** A fake device: the test changes [wall], [elapsed], [boot] and [auto] between calls. */
private class Phone(
    var wall: Instant = START,
    var elapsed: Duration = ELAPSED0,
    var boot: Int = 1,
    var auto: Boolean = false,
    anchor: ClockAnchor? = null
) {
    val anchors = MemoryAnchors(anchor)
    val clock = TrustedClock(
        wall = object : Clock() {
            override fun instant(): Instant = this@Phone.wall

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId): Clock = this
        },
        elapsed = ElapsedClock { this@Phone.elapsed },
        anchors = anchors,
        boot = { this@Phone.boot },
        autoTime = { this@Phone.auto }
    )
}

class TrustedClockTest {
    private val anchor = ClockAnchor(wall = START, elapsed = ELAPSED0, boot = 1)

    @Test
    fun `without a stored anchor the wall clock is used and saved as the anchor`() {
        val phone = Phone()
        assertEquals(START, phone.clock.instant())
        assertEquals(listOf(ClockAnchor(START, ELAPSED0, 1)), phone.anchors.saves)
        assertEquals(Duration.ZERO, phone.clock.offset())
        assertFalse(phone.clock.anomaly())
    }

    @Test
    fun `with automatic time on the wall clock is used and a new anchor is saved`() {
        val wall = START.plus(Duration.ofDays(1))
        val elapsed = ELAPSED0.plus(mins(1))
        val phone = Phone(wall = wall, elapsed = elapsed, auto = true, anchor = anchor)

        assertEquals(wall, phone.clock.instant())
        assertEquals(listOf(ClockAnchor(wall, elapsed, 1)), phone.anchors.saves)
        assertEquals(Duration.ZERO, phone.clock.offset())
        assertFalse(phone.clock.anomaly())
    }

    @Test
    fun `after a reboot the wall clock is used even with automatic time off, and a new anchor is saved`() {
        val wall = START.plus(Duration.ofDays(1))
        val phone = Phone(wall = wall, elapsed = Duration.ofSeconds(10), boot = 2, auto = false, anchor = anchor)

        assertEquals(wall, phone.clock.instant())
        assertEquals(listOf(ClockAnchor(wall, Duration.ofSeconds(10), 2)), phone.anchors.saves)
        assertFalse(phone.clock.anomaly())
    }

    @Test
    fun `with automatic time off a drift of exactly 2 min is accepted, and 2 min plus 1 ms is rejected`() {
        val accepted = Phone(wall = START.plus(mins(3)), elapsed = ELAPSED0.plus(mins(1)), anchor = anchor)
        assertEquals(START.plus(mins(3)), accepted.clock.instant())
        assertEquals(Duration.ZERO, accepted.clock.offset())
        assertFalse(accepted.clock.anomaly())

        val rejected =
            Phone(wall = START.plus(mins(3)).plusMillis(1), elapsed = ELAPSED0.plus(mins(1)), anchor = anchor)
        assertEquals(START.plus(mins(1)), rejected.clock.instant())
        assertEquals(mins(2).plusMillis(1), rejected.clock.offset())
        assertTrue(rejected.clock.anomaly())
    }

    @Test
    fun `with automatic time off a forward jump of one day is rejected, no anchor is saved`() {
        val phone = Phone(
            wall = START.plus(Duration.ofDays(1)).plus(mins(1)),
            elapsed = ELAPSED0.plus(mins(1)),
            anchor = anchor
        )

        assertEquals(START.plus(mins(1)), phone.clock.instant())
        assertEquals(Duration.ofDays(1), phone.clock.offset())
        assertTrue(phone.clock.anomaly())
        assertTrue(phone.anchors.saves.isEmpty())
    }

    @Test
    fun `with automatic time off a backward jump of 2 h is rejected, the trusted time is returned`() {
        val phone = Phone(wall = START.minus(Duration.ofHours(2)), elapsed = ELAPSED0.plus(mins(1)), anchor = anchor)

        assertEquals(START.plus(mins(1)), phone.clock.instant())
        assertEquals(Duration.ofHours(2).plus(mins(1)).negated(), phone.clock.offset())
        assertTrue(phone.clock.anomaly())
        assertTrue(phone.anchors.saves.isEmpty())
    }

    @Test
    fun `repeated 1-minute forward steps with automatic time off never add more than 2 min`() {
        val phone = Phone(anchor = anchor)
        val returned = (1..5).map { step ->
            phone.wall = START.plus(mins(step.toLong()))
            phone.clock.instant()
        }

        // Steps 1 and 2 are within 2 min and accepted. From step 3 on, the trusted time is used
        // (no elapsed time passed).
        assertEquals(listOf(START.plus(mins(1)), START.plus(mins(2)), START, START, START), returned)
        assertTrue(phone.clock.anomaly())
        assertTrue(phone.anchors.saves.isEmpty())
    }
}
