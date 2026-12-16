package com.timegate.engine.report

import com.timegate.engine.DAY
import com.timegate.engine.NEW_YORK
import com.timegate.engine.PARIS
import com.timegate.engine.local
import com.timegate.engine.utc
import kotlin.test.Test
import kotlin.test.assertEquals

class RetentionTest {
    private val now = local(DAY, 10)

    @Test
    fun `retention choices are 30, 90 and 365 days, with 90 as the default`() {
        assertEquals(listOf(30, 90, 365), RETENTION_CHOICES)
        assertEquals(90, DEFAULT_RETENTION_DAYS)
    }

    @Test
    fun `events from the start of the day today minus the kept days are the cutoff`() {
        listOf(30, 90, 365).forEach { days ->
            assertEquals(
                local(DAY.minusDays(days.toLong()), 7),
                retentionCutoffs(days, now, PARIS).eventsBefore,
                "days=$days"
            )
        }
    }

    @Test
    fun `daily totals are kept for at least 365 days`() {
        assertEquals(DAY.minusDays(365), retentionCutoffs(30, now, PARIS).dailyBefore)
        assertEquals(DAY.minusDays(365), retentionCutoffs(90, now, PARIS).dailyBefore)
        assertEquals(DAY.minusDays(365), retentionCutoffs(365, now, PARIS).dailyBefore)
        assertEquals(DAY.minusDays(400), retentionCutoffs(400, now, PARIS).dailyBefore)
    }

    @Test
    fun `today is the local day in the given zone`() {
        // 05:30 UTC on 15 June is 07:30 in Paris (day of the 15th), but 01:30 in New York (still the 14th).
        val instant = utc("2026-06-15T05:30:00Z")
        val paris = retentionCutoffs(30, instant, PARIS)
        val newYork = retentionCutoffs(30, instant, NEW_YORK)

        assertEquals(local(DAY.minusDays(30), 7), paris.eventsBefore)
        assertEquals(local(DAY.minusDays(31), 7, zone = NEW_YORK), newYork.eventsBefore)
        assertEquals(DAY.minusDays(366), newYork.dailyBefore)
    }
}
