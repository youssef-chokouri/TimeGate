package com.timegate.engine.time

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.PARIS
import com.timegate.engine.local
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class QuotaDayTest {
    @Test
    fun `a quota day runs from 07 00 to 07 00 the next morning`() {
        assertEquals(Interval(local(DAY, 7), local(NEXT_DAY, 7)), quotaDay(DAY, PARIS))
    }

    @Test
    fun `before 07 00 the time still belongs to the day before`() {
        assertEquals(DAY.minusDays(1), quotaDate(local(DAY, 6, 59), PARIS))
        assertEquals(DAY, quotaDate(local(DAY, 7), PARIS))
        assertEquals(DAY, quotaDate(local(NEXT_DAY, 1), PARIS))
    }

    @Test
    fun `a day with a clock change in the night is 23 or 25 hours long`() {
        assertEquals(Duration.ofHours(23), quotaDay(LocalDate.of(2026, 3, 28), PARIS).duration)
        assertEquals(Duration.ofHours(25), quotaDay(LocalDate.of(2026, 10, 24), PARIS).duration)
    }
}
