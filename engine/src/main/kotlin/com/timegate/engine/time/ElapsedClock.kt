package com.timegate.engine.time

import java.time.Duration

/** Monotonic time since boot. Unlike the wall clock, the user cannot change it. */
fun interface ElapsedClock {
    fun elapsed(): Duration
}
