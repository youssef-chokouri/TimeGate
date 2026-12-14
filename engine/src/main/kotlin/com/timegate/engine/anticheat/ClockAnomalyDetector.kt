package com.timegate.engine.anticheat

import java.time.Duration
import java.time.Instant

private val MAX_DRIFT = Duration.ofMinutes(2)

/** A wall-clock reading paired with the monotonic time at which it was taken. */
data class ClockAnchor(val wall: Instant, val elapsed: Duration, val boot: Int = 0)

/** [now] is the time enforcement must use. */
data class TrustedTime(val now: Instant, val anomaly: Boolean)

/**
 * With automatic time off, a wall clock that drifts more than 2 minutes from the monotonic clock
 * is rejected. After a reboot ([elapsedNow] below the anchor) the wall clock is trusted again.
 */
fun trustedTime(anchor: ClockAnchor, wallNow: Instant, elapsedNow: Duration, autoTime: Boolean): TrustedTime {
    val expected = anchor.wall + (elapsedNow - anchor.elapsed)
    val tampered = !autoTime &&
        elapsedNow >= anchor.elapsed &&
        Duration.between(expected, wallNow).abs() > MAX_DRIFT
    return TrustedTime(if (tampered) expected else wallNow, tampered)
}
