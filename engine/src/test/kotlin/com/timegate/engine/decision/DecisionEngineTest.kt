package com.timegate.engine.decision

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OPEN_EVENING
import com.timegate.engine.PARIS
import com.timegate.engine.calendarDay
import com.timegate.engine.closedGate
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.openGate
import com.timegate.engine.quota.usageOn
import com.timegate.engine.rule
import com.timegate.engine.session
import com.timegate.engine.time.Interval
import com.timegate.engine.time.expandGates
import com.timegate.engine.validate.GateIssue
import com.timegate.engine.validate.validate
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun decide(r: AppRule, sessions: List<UsageSession>, now: Instant, extra: Duration = Duration.ZERO): Decision =
    evaluate(r, sessions, now, PARIS, extra)

class DecisionEngineTest {
    @Test
    fun `Q6 quota exhausted but inside open gate is allowed until gate end`() {
        val sessions = listOf(session(local(DAY, 10), local(DAY, 11)), session(local(DAY, 19, 5)))
        val d = assertIs<Decision.Allow>(decide(rule(), sessions, local(DAY, 19, 15)))
        assertTrue(d.inOpenGate)
        assertEquals(local(DAY, 20), d.validUntil)
        assertEquals(local(DAY, 19, 55), d.warnAt)
    }

    @Test
    fun `Q7 quota exhausted when gate closes blocks until the next 07-00 day start with nextOpen tomorrow`() {
        val sessions = listOf(session(local(DAY, 10), local(DAY, 11)), session(local(DAY, 19, 5), local(DAY, 20)))
        val d = assertIs<Decision.Block>(decide(rule(), sessions, local(DAY, 20)))
        assertEquals(BlockReason.QUOTA_REACHED, d.reason)
        assertEquals(local(NEXT_DAY, 7), d.until)
        assertEquals(local(NEXT_DAY, 19), d.nextOpen)
    }

    @Test
    fun `Q8 quota exhausted before the gate blocks until the gate opens`() {
        val sessions = listOf(session(local(DAY, 14), local(DAY, 15)))
        val d = assertIs<Decision.Block>(decide(rule(), sessions, local(DAY, 15)))
        assertEquals(BlockReason.QUOTA_REACHED, d.reason)
        assertEquals(local(DAY, 19), d.until)
        assertEquals(local(DAY, 19), d.nextOpen)
    }

    @Test
    fun `Q9 open session with 15 min used and 45 min left is capped at gate start with no warning`() {
        val sessions = listOf(session(local(DAY, 18, 30)))
        val d = assertIs<Decision.Allow>(decide(rule(), sessions, local(DAY, 18, 45)))
        assertEquals(false, d.inOpenGate)
        assertEquals(local(DAY, 19), d.validUntil)
        assertNull(d.warnAt)
    }

    @Test
    fun `Q14 quota exhausted on day D is lifted inside an overnight gate, and the new day starts fresh at 07-00`() {
        val overnight = rule(gates = listOf(openGate(1, minuteOfDay(23), minuteOfDay(1))))
        val sessions = listOf(session(local(DAY, 10), local(DAY, 11)))

        val blocked = assertIs<Decision.Block>(decide(overnight, sessions, local(DAY, 15)))
        assertEquals(BlockReason.QUOTA_REACHED, blocked.reason)
        assertEquals(local(DAY, 23), blocked.until)

        val inGate = assertIs<Decision.Allow>(decide(overnight, sessions, local(NEXT_DAY, 0, 5)))
        assertTrue(inGate.inOpenGate)
        assertEquals(local(NEXT_DAY, 1), inGate.validUntil)
        assertEquals(local(NEXT_DAY, 0, 55), inGate.warnAt)

        // Gate over at 01:00, but the quota day of D runs to 07:00.
        val after = assertIs<Decision.Block>(decide(overnight, sessions, local(NEXT_DAY, 1)))
        assertEquals(local(NEXT_DAY, 7), after.until)

        // New quota day: 0 counted, so 60 min from 07:00 runs out at 08:00.
        val fresh = assertIs<Decision.Allow>(decide(overnight, sessions, local(NEXT_DAY, 7)))
        assertEquals(false, fresh.inOpenGate)
        assertEquals(local(NEXT_DAY, 8), fresh.validUntil)
    }

    @Test
    fun `Q15 overnight cap spans midnight and blocks at 00-05 with gate end as until`() {
        val overnight = rule(cap = mins(45), gates = listOf(openGate(1, minuteOfDay(23), minuteOfDay(1))))
        val sessions = listOf(session(local(DAY, 23), local(DAY, 23, 40)), session(local(NEXT_DAY, 0)))

        val blocked = assertIs<Decision.Block>(decide(overnight, sessions, local(NEXT_DAY, 0, 5)))
        assertEquals(BlockReason.GATE_CAP_REACHED, blocked.reason)
        assertEquals(local(NEXT_DAY, 1), blocked.until)

        // At 00:04 only 1 min of cap is left; the warning would be 00:00, which is before now, so it is clamped.
        val almost = assertIs<Decision.Allow>(decide(overnight, sessions, local(NEXT_DAY, 0, 4)))
        assertTrue(almost.inOpenGate)
        assertEquals(local(NEXT_DAY, 0, 5), almost.validUntil)
        assertEquals(local(NEXT_DAY, 0, 4), almost.warnAt)
    }

    @Test
    fun `Q16 gate cap of 45 min blocks at 19-45 until 20-00`() {
        val capped = rule(cap = mins(45))
        val used45 = listOf(session(local(DAY, 19), local(DAY, 19, 45)))
        val blocked = assertIs<Decision.Block>(decide(capped, used45, local(DAY, 19, 45)))
        assertEquals(BlockReason.GATE_CAP_REACHED, blocked.reason)
        assertEquals(local(DAY, 20), blocked.until)

        val used44 = listOf(session(local(DAY, 19), local(DAY, 19, 44)))
        val allowed = assertIs<Decision.Allow>(decide(capped, used44, local(DAY, 19, 44)))
        assertTrue(allowed.inOpenGate)
        assertEquals(local(DAY, 19, 45), allowed.validUntil)
        // The warning would be 19:40, which is before now (19:44), so it is clamped to now.
        assertEquals(local(DAY, 19, 44), allowed.warnAt)
    }

    @Test
    fun `Q17 closed gate blocks until its end even with quota left`() {
        val r = rule(gates = listOf(OPEN_EVENING, closedGate(2, minuteOfDay(21), minuteOfDay(23))))
        val d = assertIs<Decision.Block>(decide(r, emptyList(), local(DAY, 21, 30)))
        assertEquals(BlockReason.CLOSED_GATE, d.reason)
        assertEquals(local(DAY, 23), d.until)
        assertEquals(local(NEXT_DAY, 19), d.nextOpen)
    }

    @Test
    fun `Q18 closed overlapping open removes the overlap from the open gate and blocks inside it`() {
        val r = rule(
            gates = listOf(
                openGate(1, minuteOfDay(19), minuteOfDay(21)),
                closedGate(2, minuteOfDay(20), minuteOfDay(22))
            )
        )
        val finished = listOf(session(local(DAY, 19, 30), local(DAY, 20, 30)))
        val u = usageOn(DAY, finished, r, PARIS, local(DAY, 20, 30))
        assertEquals(mins(30), u.inOpenGate)
        assertEquals(mins(30), u.inClosedGate)
        assertEquals(Duration.ZERO, u.counted)

        val running = listOf(session(local(DAY, 19, 30)))
        val d = assertIs<Decision.Block>(decide(r, running, local(DAY, 20, 10)))
        assertEquals(BlockReason.CLOSED_GATE, d.reason)
        assertEquals(local(DAY, 22), d.until)
    }

    @Test
    fun `Q32 warning time at 55 of 60 min used is due now and the block comes at 11-00`() {
        val sessions = listOf(session(local(DAY, 10), local(DAY, 10, 55)))
        val now = local(DAY, 10, 55)
        val d = assertIs<Decision.Allow>(decide(rule(), sessions, now))
        assertEquals(local(DAY, 11), d.validUntil)
        assertEquals(now, d.warnAt)
    }

    @Test
    fun `Q33 closed-only rule allows outside the closed window and blocks inside it, across midnight`() {
        val r = rule(limit = null, gates = listOf(closedGate(1, minuteOfDay(22), minuteOfDay(7))))

        val before = assertIs<Decision.Allow>(decide(r, emptyList(), local(DAY, 12)))
        assertEquals(local(DAY, 22), before.validUntil)
        assertEquals(local(DAY, 21, 55), before.warnAt)

        val lateNight = assertIs<Decision.Block>(decide(r, emptyList(), local(DAY, 23)))
        assertEquals(BlockReason.CLOSED_GATE, lateNight.reason)
        assertEquals(local(NEXT_DAY, 7), lateNight.until)
        assertNull(lateNight.nextOpen)

        val afterMidnight = assertIs<Decision.Block>(decide(r, emptyList(), local(NEXT_DAY, 0, 30)))
        assertEquals(local(NEXT_DAY, 7), afterMidnight.until)

        assertIs<Decision.Allow>(decide(r, emptyList(), local(NEXT_DAY, 8)))

        // No limit and no gates: the decision can still only change when the quota day ends at 07:00.
        val noGates = rule(limit = null, gates = emptyList())
        val free = assertIs<Decision.Allow>(decide(noGates, emptyList(), local(DAY, 12)))
        assertEquals(local(NEXT_DAY, 7), free.validUntil)
    }

    @Test
    fun `Q34 extra time of 1, 5 or 10 min lifts the limit for that long, then blocks again`() {
        val used60 = listOf(session(local(DAY, 10), local(DAY, 11)))
        for (extra in listOf(mins(1), mins(5), mins(10))) {
            val d = assertIs<Decision.Allow>(decide(rule(), used60, local(DAY, 11), extra))
            assertEquals(local(DAY, 11).plus(extra), d.validUntil, "extra $extra")
        }

        val noExtra = assertIs<Decision.Block>(decide(rule(), used60, local(DAY, 11)))
        assertEquals(local(DAY, 19), noExtra.until)

        val used65 = listOf(session(local(DAY, 10), local(DAY, 11, 5)))
        val afterExtra = assertIs<Decision.Block>(decide(rule(), used65, local(DAY, 11, 5), mins(5)))
        assertEquals(BlockReason.QUOTA_REACHED, afterExtra.reason)
        assertEquals(local(DAY, 19), afterExtra.until)

        // Once per app per day; available again the next day.
        assertEquals(false, canRequestExtraTime(DAY, DAY, strictMode = false))
        assertEquals(true, canRequestExtraTime(DAY.minusDays(1), DAY, strictMode = false))
    }

    @Test
    fun `quota exhausted with a closed gate ahead blocks until the closed gate ends, not midnight`() {
        val r = rule(limit = mins(60), gates = listOf(closedGate(1, minuteOfDay(22), minuteOfDay(7))))
        val used60 = listOf(session(local(DAY, 10), local(DAY, 11)))

        val blocked = assertIs<Decision.Block>(decide(r, used60, local(DAY, 15)))
        assertEquals(BlockReason.QUOTA_REACHED, blocked.reason)
        // The app is still closed at midnight, so the block lasts until the closed gate ends at 07:00.
        assertEquals(local(NEXT_DAY, 7), blocked.until)

        assertIs<Decision.Allow>(decide(r, used60, blocked.until))
    }

    @Test
    fun `Q35 full-day open gate 00-00 to 24-00 leaves everything uncounted`() {
        val r = rule(gates = listOf(openGate(1, 0, 1440)))
        val sessions = listOf(session(local(DAY, 10), local(DAY, 10, 30)))
        val now = local(DAY, 10, 30)

        val u = usageOn(DAY, sessions, r, PARIS, now)
        assertEquals(Duration.ZERO, u.counted)
        assertEquals(mins(30), u.inOpenGate)

        val instance = expandGates(r.gates, calendarDay(DAY), PARIS).single().interval
        assertEquals(Interval(local(DAY, 0), local(NEXT_DAY, 0)), instance)

        val d = assertIs<Decision.Allow>(decide(r, sessions, now))
        assertTrue(d.inOpenGate)
        // Every-day gate never closes, so validUntil only has to be no earlier than the next midnight.
        assertTrue(!d.validUntil.isBefore(local(NEXT_DAY, 0)), "validUntil ${d.validUntil} before next midnight")
        // Every-day gate: the next gate starts at midnight, so the open gate never closes and no warning is due.
        assertNull(d.warnAt)
        assertTrue(validate(r).none { it is GateIssue.InvalidTimes })

        // Monday-only gate: nothing follows it at midnight, so the close warning is due 5 min before.
        val mondayOnly = rule(gates = listOf(openGate(1, 0, 1440, setOf(DayOfWeek.MONDAY))))
        val m = assertIs<Decision.Allow>(decide(mondayOnly, sessions, now))
        assertTrue(m.inOpenGate)
        assertEquals(local(NEXT_DAY, 0), m.validUntil)
        assertEquals(local(NEXT_DAY, 0).minus(mins(5)), m.warnAt)
    }
}
