package com.timegate.engine.stats

import java.time.Duration

private const val NEAR_PERCENT = 80L
private const val WHOLE_PERCENT = 100L

/** True once four fifths of [limit] are [used] and some time is still left. */
fun isNearLimit(used: Duration, limit: Duration): Boolean =
    used < limit && used >= limit.multipliedBy(NEAR_PERCENT).dividedBy(WHOLE_PERCENT)
