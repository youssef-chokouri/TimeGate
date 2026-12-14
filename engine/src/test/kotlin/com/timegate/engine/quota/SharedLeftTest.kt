package com.timegate.engine.quota

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val THIRD_PKG = "com.test.third"

class SharedLeftTest {
    private val group = GroupLimit(setOf(PKG, OTHER_PKG), mins(60))
    private val rules = listOf(rule(limit = mins(60)))
    private val now = local(DAY, 15)

    private fun left(
        pkg: String = PKG,
        groupLimit: GroupLimit? = group,
        sessions: List<UsageSession>,
        at: Instant = now
    ): Duration? = sharedLeft(pkg, groupLimit, rules, sessions, at, PARIS)

    @Test
    fun `C1 sharedLeft is null without a group or for a package outside the group`() {
        assertNull(left(groupLimit = null, sessions = emptyList()))
        assertNull(left(pkg = THIRD_PKG, sessions = emptyList()))
    }

    @Test
    fun `C1 sharedLeft is the limit minus the counted time of every member today`() {
        val sessions = listOf(
            session(local(DAY, 14), local(DAY, 14, 20), PKG),
            session(local(DAY, 14, 20), local(DAY, 14, 35), OTHER_PKG)
        )
        assertEquals(mins(25), left(sessions = sessions))
    }

    @Test
    fun `C1 Open Gate time of a member is not taken from the group`() {
        val sessions = listOf(session(local(DAY, 19, 10), local(DAY, 19, 40), PKG))
        assertEquals(mins(60), left(sessions = sessions, at = local(DAY, 19, 40)))
    }

    @Test
    fun `C1 a member without a rule has all its time counted`() {
        val sessions = listOf(session(local(DAY, 14), local(DAY, 14, 10), OTHER_PKG))
        assertEquals(mins(50), left(sessions = sessions))
    }

    @Test
    fun `C1 a running session counts up to now`() {
        val sessions = listOf(session(local(DAY, 14, 50), null, OTHER_PKG))
        assertEquals(mins(50), left(sessions = sessions))
    }

    @Test
    fun `C1 sharedLeft is negative when the members are over the limit`() {
        val sessions = listOf(
            session(local(DAY, 14), local(DAY, 15), PKG),
            session(local(DAY, 14), local(DAY, 14, 15), OTHER_PKG)
        )
        assertEquals(mins(-15), left(sessions = sessions))
    }

    @Test
    fun `C1 apps outside the group and time on other days do not count`() {
        val sessions = listOf(
            session(local(DAY, 14), local(DAY, 15), THIRD_PKG),
            session(local(DAY.minusDays(1), 10), local(DAY.minusDays(1), 11), OTHER_PKG)
        )
        assertEquals(mins(60), left(sessions = sessions))
    }
}
