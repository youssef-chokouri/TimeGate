package com.timegate.engine.decision

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

private data class FocusEndCase(
    val name: String,
    val on: Boolean,
    val until: Instant?,
    val newOn: Boolean,
    val newUntil: Instant?,
    val expected: Boolean
)

private val FOCUS_NOW: Instant = Instant.parse("2026-06-10T12:00:00.000Z")
private val FOCUS_END: Instant = FOCUS_NOW.plusMillis(60_000)

class FocusEndsEarlyTest {
    @Test
    fun `endsFocusEarly is true only when a running focus stops or ends sooner, to the exact millisecond`() {
        val cases = listOf(
            FocusEndCase("focus off, turned on", false, null, true, null, false),
            FocusEndCase("focus off, end moved earlier", false, FOCUS_END, true, FOCUS_NOW, false),
            FocusEndCase("end reached exactly now", true, FOCUS_NOW, false, null, false),
            FocusEndCase("end 1 ms in the past", true, FOCUS_NOW.minusMillis(1), false, null, false),
            FocusEndCase("running, turned off", true, FOCUS_END, false, null, true),
            FocusEndCase("running with no end, turned off", true, null, false, null, true),
            FocusEndCase("end equal to now, new end set, not running", true, FOCUS_NOW, true, FOCUS_NOW, false),
            FocusEndCase("running with no end, end set", true, null, true, FOCUS_END, true),
            FocusEndCase("running, end 1 ms sooner", true, FOCUS_END, true, FOCUS_END.minusMillis(1), true),
            FocusEndCase("running, same end", true, FOCUS_END, true, FOCUS_END, false),
            FocusEndCase("running, end 1 ms later", true, FOCUS_END, true, FOCUS_END.plusMillis(1), false),
            FocusEndCase("running, end removed while on", true, FOCUS_END, true, null, false),
            FocusEndCase("running with no end, end still none", true, null, true, null, false),
            FocusEndCase("end 1 ms after now, turned off", true, FOCUS_NOW.plusMillis(1), false, null, true)
        )
        cases.forEach { case ->
            assertEquals(
                case.expected,
                endsFocusEarly(case.on, case.until, case.newOn, case.newUntil, FOCUS_NOW),
                case.name
            )
        }
    }
}
