package com.timegate.engine.anticheat

import com.timegate.engine.time.ElapsedClock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Keeps the last trusted anchor across process death. */
interface AnchorStore {
    fun load(): ClockAnchor?

    fun save(anchor: ClockAnchor)
}

/**
 * The clock the whole app uses: [wall], except when it was moved by hand (see [trustedTime]).
 * The anchor is renewed while [autoTime] is on, after a reboot ([boot] changed) and when there is none.
 * With automatic time off it is kept, so many small changes cannot add up.
 */
class TrustedClock(
    private val wall: Clock,
    private val elapsed: ElapsedClock,
    private val anchors: AnchorStore,
    private val boot: () -> Int,
    private val autoTime: () -> Boolean
) : Clock() {
    override fun instant(): Instant = read().second.now

    /** How far the wall clock is ahead of the trusted time; zero when nothing was rejected. */
    fun offset(): Duration {
        val (wallNow, trusted) = read()
        return Duration.between(trusted.now, wallNow).takeIf { trusted.anomaly } ?: Duration.ZERO
    }

    /** True while the wall clock is being rejected. */
    fun anomaly(): Boolean = read().second.anomaly

    /** The wall clock reading and what to make of it. */
    @Synchronized
    private fun read(): Pair<Instant, TrustedTime> {
        val wallNow = wall.instant()
        val elapsedNow = elapsed.elapsed()
        val bootNow = boot()
        val automatic = autoTime()
        val anchor = anchors.load()?.takeUnless { automatic || it.boot != bootNow }
        val trusted = if (anchor == null) {
            anchors.save(ClockAnchor(wallNow, elapsedNow, bootNow))
            TrustedTime(wallNow, anomaly = false)
        } else {
            trustedTime(anchor, wallNow, elapsedNow, autoTime = false)
        }
        return wallNow to trusted
    }

    override fun getZone(): ZoneId = ZoneOffset.UTC

    /** Only instants are used; zones are passed where they are needed. */
    override fun withZone(zone: ZoneId): Clock = this
}
