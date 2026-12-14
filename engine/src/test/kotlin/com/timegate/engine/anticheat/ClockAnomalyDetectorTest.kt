package com.timegate.engine.anticheat

import com.timegate.engine.DAY
import com.timegate.engine.local
import com.timegate.engine.mins
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

private val ANCHOR_WALL = local(DAY, 10)
private val ANCHOR = ClockAnchor(wall = ANCHOR_WALL, elapsed = Duration.ofSeconds(1_000))

class ClockAnomalyDetectorTest {
    @Test
    fun `Q25 forward wall-clock jump with auto time off uses trusted time and flags an anomaly`() {
        val result = trustedTime(
            ANCHOR,
            wallNow = ANCHOR_WALL.plus(Duration.ofDays(1)).plus(mins(1)),
            elapsedNow = Duration.ofSeconds(1_000).plus(mins(1)),
            autoTime = false
        )
        assertEquals(TrustedTime(now = ANCHOR_WALL.plus(mins(1)), anomaly = true), result)
    }

    @Test
    fun `Q26 backward wall-clock jump of 2 h with auto time off uses trusted time and flags an anomaly`() {
        val result = trustedTime(
            ANCHOR,
            wallNow = ANCHOR_WALL.minus(Duration.ofHours(2)),
            elapsedNow = Duration.ofSeconds(1_000).plus(mins(1)),
            autoTime = false
        )
        assertEquals(TrustedTime(now = ANCHOR_WALL.plus(mins(1)), anomaly = true), result)
    }

    @Test
    fun `drift of exactly 2 min is not an anomaly and drift of 2 min plus 1 ms is`() {
        val elapsed = Duration.ofSeconds(1_000).plus(mins(1))
        assertEquals(
            TrustedTime(now = ANCHOR_WALL.plus(mins(3)), anomaly = false),
            trustedTime(ANCHOR, ANCHOR_WALL.plus(mins(3)), elapsed, autoTime = false)
        )
        assertEquals(
            TrustedTime(now = ANCHOR_WALL.plus(mins(1)), anomaly = true),
            trustedTime(ANCHOR, ANCHOR_WALL.plus(mins(3)).plusMillis(1), elapsed, autoTime = false)
        )
    }

    @Test
    fun `automatic time on trusts the wall clock even after a large jump`() {
        val wall = ANCHOR_WALL.plus(Duration.ofDays(1))
        assertEquals(
            TrustedTime(now = wall, anomaly = false),
            trustedTime(ANCHOR, wall, Duration.ofSeconds(1_060), autoTime = true)
        )
    }

    @Test
    fun `after a reboot elapsed is below the anchor so the wall clock is trusted without an anomaly`() {
        val wall = ANCHOR_WALL.plus(mins(5))
        assertEquals(
            TrustedTime(now = wall, anomaly = false),
            trustedTime(ANCHOR, wall, Duration.ofSeconds(10), autoTime = false)
        )
    }
}
