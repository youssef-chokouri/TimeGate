package com.timegate.engine.stats

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NearLimitTest {
    private val hour = Duration.ofMinutes(60)

    private fun near(used: Long) = isNearLimit(Duration.ofMinutes(used), hour)

    @Test
    fun `near from four fifths of the limit`() {
        assertFalse(near(47))
        assertTrue(near(48))
        assertTrue(near(59))
    }

    @Test
    fun `a used-up limit is not near, it is reached`() {
        assertFalse(near(60))
        assertFalse(near(75))
    }

    @Test
    fun `no time allowed is never near`() {
        assertFalse(isNearLimit(Duration.ZERO, Duration.ZERO))
    }
}
