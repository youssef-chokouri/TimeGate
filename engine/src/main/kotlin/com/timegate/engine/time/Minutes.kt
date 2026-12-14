package com.timegate.engine.time

import com.timegate.engine.model.Gate
import java.time.DayOfWeek
import java.util.BitSet

const val MINUTES_PER_HOUR = 60
const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR
private val MINUTES_PER_WEEK = DayOfWeek.entries.size * MINUTES_PER_DAY

val Gate.lengthMinutes: Int
    get() = if (endMin > startMin) endMin - startMin else MINUTES_PER_DAY - startMin + endMin

/** Which minutes of a Monday-to-Sunday week the gate covers; Sunday night wraps to Monday. */
fun Gate.weeklyMinutes(): BitSet {
    val minutes = BitSet(MINUTES_PER_WEEK)
    for (day in days) {
        val from = day.ordinal * MINUTES_PER_DAY + startMin
        for (minute in from until from + lengthMinutes) minutes.set(minute % MINUTES_PER_WEEK)
    }
    return minutes
}
