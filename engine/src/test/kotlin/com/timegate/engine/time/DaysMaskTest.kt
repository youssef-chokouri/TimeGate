package com.timegate.engine.time

import com.timegate.engine.model.daysFromMask
import com.timegate.engine.model.toMask
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals

class DaysMaskTest {
    @Test
    fun `daysFromMask and toMask round trip every 7-bit mask`() {
        for (mask in 0..127) {
            assertEquals(mask, daysFromMask(mask).toMask(), "mask $mask")
        }
        assertEquals(emptySet(), daysFromMask(0))
    }

    @Test
    fun `Monday is bit 0 and Sunday is bit 6`() {
        assertEquals(1, setOf(DayOfWeek.MONDAY).toMask())
        assertEquals(64, setOf(DayOfWeek.SUNDAY).toMask())
        assertEquals(setOf(DayOfWeek.SUNDAY), daysFromMask(64))
    }
}
