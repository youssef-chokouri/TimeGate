package com.timegate.engine.enforce

import com.timegate.engine.model.UsageSession
import java.time.Duration
import java.time.Instant

/** Coming back to an app sooner than this does not show the countdown again. */
val PAUSE_GRACE: Duration = Duration.ofMinutes(1)

/**
 * True if the countdown is due: it was never passed ([passedAt] is null), or since then the app was
 * not on screen for longer than [PAUSE_GRACE]. [sessions] are the app's own.
 */
fun needsPause(passedAt: Instant?, sessions: List<UsageSession>, now: Instant): Boolean {
    if (passedAt == null) return true
    var seen: Instant = passedAt
    var wasAway = false
    sessions.filter { (it.end ?: now) > passedAt }.sortedBy { it.start }.forEach {
        if (Duration.between(seen, it.start) > PAUSE_GRACE) wasAway = true
        seen = maxOf(seen, it.end ?: now)
    }
    return wasAway || Duration.between(seen, now) > PAUSE_GRACE
}
