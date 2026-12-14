package com.timegate.engine.time

import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun iv(startMs: Long, endMs: Long) = Interval(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs))

class IntervalTest {
    @Test
    fun `union joins touching and overlapping intervals and drops empty ones`() {
        val input = listOf(iv(30, 40), iv(0, 10), iv(10, 20), iv(35, 50), iv(60, 60))
        assertEquals(listOf(iv(0, 20), iv(30, 50)), input.union())
    }

    @Test
    fun `intersect keeps only shared time in exact milliseconds`() {
        val left = listOf(iv(0, 10), iv(20, 30))
        val right = listOf(iv(5, 15), iv(22, 25))
        assertEquals(listOf(iv(5, 10), iv(22, 25)), left.intersect(right))
    }

    @Test
    fun `subtract cuts every cut interval out and keeps the rest in order`() {
        assertEquals(
            listOf(iv(0, 10), iv(20, 50), iv(60, 100)),
            listOf(iv(0, 100)).subtract(listOf(iv(10, 20), iv(50, 60)))
        )
        assertEquals(listOf(iv(0, 10)), listOf(iv(0, 10)).subtract(listOf(iv(10, 20))))
        assertEquals(emptyList(), listOf(iv(0, 10)).subtract(listOf(iv(-5, 20))))
    }

    @Test
    fun `total sums durations exactly`() {
        assertEquals(Duration.ofMillis(15), listOf(iv(0, 10), iv(20, 25)).total())
    }

    @Test
    fun `interval contains start and not end, and an empty interval is empty`() {
        val i = iv(0, 10)
        assertTrue(Instant.ofEpochMilli(0) in i)
        assertFalse(Instant.ofEpochMilli(10) in i)
        assertTrue(iv(5, 5).isEmpty)
    }
}
