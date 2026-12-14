package com.timegate.engine.time

import java.time.Duration
import java.time.Instant

/** Half-open `[start, end)`. */
data class Interval(val start: Instant, val end: Instant) {
    val duration: Duration get() = if (isEmpty) Duration.ZERO else Duration.between(start, end)
    val isEmpty: Boolean get() = end <= start

    operator fun contains(instant: Instant): Boolean = instant >= start && instant < end

    fun intersect(other: Interval) = Interval(maxOf(start, other.start), minOf(end, other.end))
}

/** Sorted, disjoint, non-empty; touching intervals are joined. */
fun List<Interval>.union(): List<Interval> {
    val result = mutableListOf<Interval>()
    for (next in filterNot { it.isEmpty }.sortedBy { it.start }) {
        val last = result.lastOrNull()
        if (last != null && next.start <= last.end) {
            result[result.lastIndex] = Interval(last.start, maxOf(last.end, next.end))
        } else {
            result += next
        }
    }
    return result
}

fun List<Interval>.intersect(other: List<Interval>): List<Interval> =
    flatMap { a -> other.map { a.intersect(it) } }.union()

fun List<Interval>.subtract(other: List<Interval>): List<Interval> = other.union().fold(union()) { pieces, cut ->
    pieces.flatMap { piece ->
        val before = Interval(piece.start, minOf(piece.end, cut.start))
        val after = Interval(maxOf(piece.start, cut.end), piece.end)
        listOf(before, after)
            .filterNot(Interval::isEmpty)
    }
}

fun List<Interval>.total(): Duration = fold(Duration.ZERO) { sum, piece -> sum + piece.duration }
