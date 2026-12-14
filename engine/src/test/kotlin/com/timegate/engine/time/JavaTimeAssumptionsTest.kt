package com.timegate.engine.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins the java.time behaviour that docs/PLAN.md section 4 relies on, zone Europe/Paris, 2026 DST.
 * If any of these fail, the JVM tzdb or java.time semantics changed and the plan's DST rules must be revisited.
 */
class JavaTimeAssumptionsTest {
    private val paris: ZoneId = ZoneId.of("Europe/Paris")
    private val springDay = LocalDate.of(2026, 3, 29)
    private val fallDay = LocalDate.of(2026, 10, 25)

    private fun zdt(date: LocalDate, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)), paris)

    private fun epochMs(z: ZonedDateTime): Long = z.toInstant().toEpochMilli()

    @Test
    fun `02-30 inside the spring-forward gap on spring day shifts forward to 03-30 at plus 02-00`() {
        // 02:30 does not exist on 2026-03-29 in Paris; ZonedDateTime.of moves it forward by the gap length.
        val resolved = zdt(springDay, 2, 30)
        assertEquals(LocalDateTime.of(springDay, java.time.LocalTime.of(3, 30)), resolved.toLocalDateTime())
        assertEquals(java.time.ZoneOffset.ofHours(2), resolved.offset)
        // 03:30 CEST = 01:30 UTC
        assertEquals(Instant.parse("2026-03-29T01:30:00Z").toEpochMilli(), epochMs(resolved))
    }

    @Test
    fun `02-00 on spring day resolves to the same instant as 03-00, so a 02-00 to 03-00 gate has zero length`() {
        val start = zdt(springDay, 2, 0)
        val end = zdt(springDay, 3, 0)
        assertEquals(epochMs(end), epochMs(start))
        assertEquals(0L, epochMs(end) - epochMs(start))
        // Both are 01:00 UTC
        assertEquals(Instant.parse("2026-03-29T01:00:00Z").toEpochMilli(), epochMs(start))
    }

    @Test
    fun `overlapped time 02-30 on fall day picks the earlier offset plus 02-00`() {
        // 02:30 occurs twice on 2026-10-25; ZonedDateTime.of picks the earlier (CEST, +02:00) occurrence.
        val resolved = zdt(fallDay, 2, 30)
        assertEquals(java.time.ZoneOffset.ofHours(2), resolved.offset)
        assertEquals(Instant.parse("2026-10-25T00:30:00Z").toEpochMilli(), epochMs(resolved))
    }

    @Test
    fun `quota day from atStartOfDay is 23h on spring day and 25h on fall day`() {
        data class Case(val date: LocalDate, val expectedMs: Long)

        val cases = listOf(
            // 2026-03-29 00:00 CET -> 2026-03-30 00:00 CEST: 23 h
            Case(springDay, 23L * 3_600_000L),
            // 2026-10-25 00:00 CEST -> 2026-10-26 00:00 CET: 25 h
            Case(fallDay, 25L * 3_600_000L)
        )

        for (case in cases) {
            val start = case.date.atStartOfDay(paris)
            val next = case.date.plusDays(1).atStartOfDay(paris)
            assertEquals(case.expectedMs, epochMs(next) - epochMs(start), "quota day length for ${case.date}")
        }
    }
}
