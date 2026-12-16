package com.timegate.engine.quota

import com.timegate.engine.DAY
import com.timegate.engine.NEW_YORK
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.openGate
import com.timegate.engine.rule
import com.timegate.engine.session
import com.timegate.engine.time.quotaDay
import com.timegate.engine.utc
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

private fun usage(
    sessions: List<UsageSession>,
    now: Instant,
    date: LocalDate = DAY,
    r: AppRule = rule(),
    zone: ZoneId = PARIS
): Usage = usageOn(date, sessions, r, zone, now)

class QuotaCalculatorTest {
    @Test
    fun `Q1 fully outside gate counts as quota`() {
        val u = usage(listOf(session(local(DAY, 10), local(DAY, 10, 30))), now = local(DAY, 12))
        assertEquals(mins(30), u.counted)
        assertEquals(Duration.ZERO, u.inOpenGate)
        assertEquals(Duration.ZERO, u.inClosedGate)
    }

    @Test
    fun `Q2 fully inside gate counts nothing against quota`() {
        val u = usage(listOf(session(local(DAY, 19, 10), local(DAY, 19, 40))), now = local(DAY, 20))
        assertEquals(Duration.ZERO, u.counted)
        assertEquals(mins(30), u.inOpenGate)
    }

    @Test
    fun `Q3 crossing gate start splits 10 min quota and 10 min gate`() {
        val u = usage(listOf(session(local(DAY, 18, 50, 0), local(DAY, 19, 10, 0))), now = local(DAY, 20))
        assertEquals(mins(10), u.counted)
        assertEquals(mins(10), u.inOpenGate)
    }

    @Test
    fun `Q4 crossing gate end at second precision splits 45 s quota and 30 s gate`() {
        val u = usage(listOf(session(local(DAY, 19, 59, 30), local(DAY, 20, 0, 45))), now = local(DAY, 21))
        assertEquals(Duration.ofSeconds(45), u.counted)
        assertEquals(Duration.ofSeconds(30), u.inOpenGate)
        assertEquals(Duration.ofMillis(45_000), u.counted)
    }

    @Test
    fun `Q5 session spanning the whole gate counts 60 min quota and 60 min gate`() {
        val u = usage(listOf(session(local(DAY, 18, 30), local(DAY, 20, 30))), now = local(DAY, 21))
        assertEquals(mins(60), u.counted)
        assertEquals(mins(60), u.inOpenGate)
    }

    @Test
    fun `Q10 session split at the 07-00 day start counts 30 min on each day`() {
        val s = listOf(session(local(NEXT_DAY, 6, 30), local(NEXT_DAY, 7, 30)))
        val now = local(NEXT_DAY, 12)
        assertEquals(mins(30), usage(s, now, DAY).counted)
        assertEquals(mins(30), usage(s, now, NEXT_DAY).counted)
    }

    @Test
    fun `Q11 overnight gate session after midnight is not counted`() {
        val overnight = rule(gates = listOf(openGate(1, minuteOfDay(23), minuteOfDay(1))))
        val s = listOf(session(local(NEXT_DAY, 0, 10), local(NEXT_DAY, 0, 40)))
        // 00:10 is before 07:00, so it is still the quota day that started on DAY.
        val u = usage(s, now = local(NEXT_DAY, 1), date = DAY, r = overnight)
        assertEquals(Duration.ZERO, u.counted)
        assertEquals(mins(30), u.inOpenGate)
    }

    @Test
    fun `Q12 overnight gate started on Friday covers Saturday 00-30 and is not counted`() {
        val friday = DAY.plusDays(4)
        val saturday = DAY.plusDays(5)
        val fridayOnly = rule(gates = listOf(openGate(1, minuteOfDay(23), minuteOfDay(1), setOf(DayOfWeek.FRIDAY))))
        val s = listOf(session(local(saturday, 0, 30), local(saturday, 1, 0)))
        val u = usage(s, now = local(saturday, 2), date = friday, r = fridayOnly)
        assertEquals(Duration.ZERO, u.counted)
        assertEquals(mins(30), u.inOpenGate)
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)
    }

    @Test
    fun `Q13 overnight gate day mask negative Friday 00-30 is counted because Thursday is not in the mask`() {
        val friday = DAY.plusDays(4)
        val fridayOnly = rule(gates = listOf(openGate(1, minuteOfDay(23), minuteOfDay(1), setOf(DayOfWeek.FRIDAY))))
        val s = listOf(session(local(friday, 0, 30), local(friday, 1, 0)))
        val u = usage(s, now = local(friday, 2), date = friday.minusDays(1), r = fridayOnly)
        assertEquals(mins(30), u.counted)
        assertEquals(Duration.ZERO, u.inOpenGate)
    }

    @Test
    fun `Q23 DST fall-back quota day session 07-00 to 07-00 totals 25 h`() {
        // The clocks go back in the night of 24 to 25 October, inside the quota day of the 24th.
        val day = LocalDate.of(2026, 10, 24)
        val s = listOf(session(local(day, 7), local(day.plusDays(1), 7)))
        val u = usage(s, now = local(day.plusDays(1), 12), date = day)
        assertEquals(Duration.ofHours(25), u.total)
        assertEquals(Duration.ofHours(25), quotaDay(day, PARIS).duration)
        assertEquals(Duration.ofHours(1), u.inOpenGate)
        assertEquals(Duration.ofHours(24), u.counted)
    }

    @Test
    fun `Q24 timezone change recomputes today in the new zone without double counting`() {
        // UTC 09:00-13:00 on 2026-06-02 is NY 05:00-09:00: 05-07 is the NY quota day of 06-01, 07-09 of 06-02.
        // In Paris it is 11:00-15:00, all on 06-02.
        val s = listOf(session(utc("2026-06-02T09:00:00Z"), utc("2026-06-02T13:00:00Z")))
        val now = utc("2026-06-02T18:00:00Z")
        val jun1 = LocalDate.of(2026, 6, 1)
        val jun2 = LocalDate.of(2026, 6, 2)

        val nyJun1 = usage(s, now, jun1, zone = NEW_YORK).counted
        val nyJun2 = usage(s, now, jun2, zone = NEW_YORK).counted
        assertEquals(mins(120), nyJun1)
        assertEquals(mins(120), nyJun2)
        assertEquals(Duration.ZERO, usage(s, now, jun1, zone = PARIS).counted)
        assertEquals(mins(240), usage(s, now, jun2, zone = PARIS).counted)
        // Same session split across two NY days still adds up to its real length, exactly once.
        assertEquals(Duration.ofHours(4), nyJun1 + nyJun2)
    }

    @Test
    fun `usage of other packages is ignored`() {
        val s = listOf(
            session(local(DAY, 10), local(DAY, 10, 30)),
            session(local(DAY, 10), local(DAY, 10, 20), OTHER_PKG)
        )
        assertEquals(mins(30), usage(s, now = local(DAY, 12)).counted)
    }

    @Test
    fun `a session whose end is before its start counts as zero`() {
        val backwards = listOf(session(local(DAY, 10, 30), local(DAY, 10)))
        val u = usage(backwards, now = local(DAY, 12))
        assertEquals(Duration.ZERO, u.counted)
        assertEquals(Duration.ZERO, u.inOpenGate)
        assertEquals(Duration.ZERO, u.inClosedGate)
    }

    @Test
    fun `overlapping duplicate sessions of the same package are not double counted`() {
        val overlapping = listOf(
            session(local(DAY, 10), local(DAY, 10, 30)),
            session(local(DAY, 10, 10), local(DAY, 10, 40))
        )
        assertEquals(mins(40), usage(overlapping, now = local(DAY, 12)).counted)

        val identical = listOf(session(local(DAY, 10), local(DAY, 10, 30)), session(local(DAY, 10), local(DAY, 10, 30)))
        assertEquals(mins(30), usage(identical, now = local(DAY, 12)).counted)
    }
}
