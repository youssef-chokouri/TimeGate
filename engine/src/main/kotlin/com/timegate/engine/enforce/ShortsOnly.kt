package com.timegate.engine.enforce

import com.timegate.engine.model.UsageSession

const val YOUTUBE = "com.google.android.youtube"

/** Not an app: the stored rows of time on YouTube's Shorts screen, written by the accessibility service. */
const val SHORTS = "$YOUTUBE#shorts"

/**
 * The sessions as limits see them. With "count only Shorts" YouTube's time is its Shorts time, and only while
 * YouTube is really on screen; otherwise the Shorts rows are left out.
 */
fun shortsView(sessions: List<UsageSession>, shortsOnly: Boolean): List<UsageSession> {
    val (shorts, rest) = sessions.partition { it.packageName == SHORTS }
    if (!shortsOnly) return rest
    val youtube = rest.filter { it.packageName == YOUTUBE }
    return rest.filter { it.packageName != YOUTUBE } +
        shorts.flatMap { short -> youtube.mapNotNull { short.overlap(it) } }
}

// An end of null means still running, so the overlap ends at the earlier real end.
private fun UsageSession.overlap(other: UsageSession): UsageSession? {
    val start = maxOf(start, other.start)
    val end = listOfNotNull(end, other.end).minOrNull()
    return UsageSession(YOUTUBE, start, end).takeIf { end == null || start < end }
}
