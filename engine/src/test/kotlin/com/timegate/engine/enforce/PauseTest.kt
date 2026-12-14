package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.local
import com.timegate.engine.model.UsageSession
import com.timegate.engine.session
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

private data class PauseCase(
    val name: String,
    val passedAt: Instant?,
    val sessions: List<UsageSession>,
    val now: Instant,
    val due: Boolean
)

class PauseTest {
    private val passed = local(DAY, 10)

    @Test
    fun `C4 countdown is due when never passed, or when the app was away longer than the grace`() {
        val cases = listOf(
            PauseCase("never passed", null, emptyList(), local(DAY, 10), true),
            PauseCase("away for exactly one minute", passed, emptyList(), local(DAY, 10, 1), false),
            PauseCase("away for one minute and one second", passed, emptyList(), local(DAY, 10, 1, 1), true),
            PauseCase(
                "still on screen since passed",
                passed,
                listOf(session(local(DAY, 9), null)),
                local(DAY, 10, 30),
                false
            ),
            PauseCase(
                "left at 10-00-30 for exactly one minute",
                passed,
                listOf(session(local(DAY, 9), local(DAY, 10, 0, 30))),
                local(DAY, 10, 1, 30),
                false
            ),
            PauseCase(
                "left at 10-00-30 for one minute and one second",
                passed,
                listOf(session(local(DAY, 9), local(DAY, 10, 0, 30))),
                local(DAY, 10, 1, 31),
                true
            ),
            PauseCase(
                "came back after a long gap",
                passed,
                listOf(
                    session(local(DAY, 10, 0, 30), local(DAY, 10, 0, 40)),
                    session(local(DAY, 10, 2), local(DAY, 10, 3))
                ),
                local(DAY, 10, 3),
                true
            ),
            PauseCase(
                "came back within the grace",
                passed,
                listOf(
                    session(local(DAY, 10, 0, 30), local(DAY, 10, 0, 40)),
                    session(local(DAY, 10, 1), local(DAY, 10, 1, 20))
                ),
                local(DAY, 10, 1, 20),
                false
            )
        )
        cases.forEach { c -> assertEquals(c.due, needsPause(c.passedAt, c.sessions, c.now), c.name) }
    }
}
