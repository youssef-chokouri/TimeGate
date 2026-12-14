package com.timegate.engine.ingest

import com.timegate.engine.PKG
import com.timegate.engine.mins
import com.timegate.engine.utc
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

private val FROM: Instant = utc("2026-06-15T10:00:00Z")
private val TO: Instant = utc("2026-06-15T11:00:00Z")

class ShiftedEventSourceTest {
    @Test
    fun `events are asked for shifted by the offset and returned moved back, for zero and negative offsets too`() =
        runBlocking {
            listOf(Duration.ZERO, mins(3), mins(-120)).forEach { offset ->
                val asked = mutableListOf<Pair<Instant, Instant>>()
                val source = UsageEventSource { from, to ->
                    asked += from to to
                    // The system stamps the event in its own (shifted) time.
                    listOf(UsageEvent(UsageEventType.RESUMED, from.plus(mins(1)), PKG))
                }

                val events = ShiftedEventSource(source) { offset }.events(FROM, TO)

                assertEquals(listOf(FROM.plus(offset) to TO.plus(offset)), asked, "offset=$offset")
                assertEquals(
                    listOf(UsageEvent(UsageEventType.RESUMED, FROM.plus(mins(1)), PKG)),
                    events,
                    "offset=$offset"
                )
            }
        }

    @Test
    fun `the offset is read once per call`() = runBlocking {
        var reads = 0
        val source = ShiftedEventSource(UsageEventSource { _, _ -> emptyList() }) {
            reads++
            mins(5)
        }

        source.events(FROM, TO)

        assertEquals(1, reads)
    }
}
