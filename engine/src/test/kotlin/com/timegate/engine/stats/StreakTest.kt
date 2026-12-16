package com.timegate.engine.stats

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreakTest {
    private val now = local(DAY, 12)
    private val limited = listOf(rule(limit = mins(60)))
    private val group = GroupLimit(setOf(PKG, OTHER_PKG), mins(60))

    /** One session of [minutes] starting at 10:00 on [day]. */
    private fun day(day: LocalDate, minutes: Long, pkg: String = PKG): UsageSession =
        session(local(day, 10), local(day, 10).plusSeconds(minutes * 60), pkg)

    private fun streakOf(
        sessions: List<UsageSession>,
        rules: List<AppRule> = limited,
        groupLimit: GroupLimit? = null,
        groups: List<GroupLimit> = listOfNotNull(groupLimit)
    ): Int? = streak(DAY, sessions, rules, groups, PARIS, now)

    private val earliest = DAY.minusDays(3)

    @Test
    fun `C7 streak is null when no rule has a daily limit and there is no group`() {
        val sessions = listOf(day(earliest, 30))
        assertNull(streakOf(sessions, rules = listOf(rule(limit = null))))
        assertNull(streakOf(sessions, rules = emptyList()))
    }

    @Test
    fun `C7 streak is zero with no sessions`() {
        assertEquals(0, streakOf(emptyList()))
    }

    @Test
    fun `C7 clean days count back from yesterday to the day of the first session, today is not counted`() {
        val sessions = listOf(
            day(earliest, 30),
            day(DAY.minusDays(2), 30),
            day(DAY.minusDays(1), 30),
            day(DAY, 200)
        )
        assertEquals(3, streakOf(sessions))
    }

    @Test
    fun `C7 a day with no use counts as a clean day`() {
        assertEquals(3, streakOf(listOf(day(earliest, 30), day(DAY.minusDays(1), 30))))
    }

    @Test
    fun `C7 a day just under the daily limit keeps the streak`() {
        val sessions = listOf(day(earliest, 30), day(DAY.minusDays(2), 59), day(DAY.minusDays(1), 30))
        assertEquals(3, streakOf(sessions))
    }

    @Test
    fun `C7 a day exactly at the daily limit breaks the streak`() {
        val sessions = listOf(day(earliest, 30), day(DAY.minusDays(2), 60), day(DAY.minusDays(1), 30))
        assertEquals(1, streakOf(sessions))
    }

    @Test
    fun `C7 a day over the daily limit breaks the streak`() {
        val sessions = listOf(day(earliest, 30), day(DAY.minusDays(2), 70), day(DAY.minusDays(1), 30))
        assertEquals(1, streakOf(sessions))
    }

    @Test
    fun `C7 an app without a daily limit does not break the streak`() {
        val rules = listOf(rule(limit = mins(60)), AppRule(OTHER_PKG))
        val sessions = listOf(day(earliest, 30), day(DAY.minusDays(2), 300, OTHER_PKG), day(DAY.minusDays(1), 30))
        assertEquals(3, streakOf(sessions, rules = rules))
    }

    @Test
    fun `C7 the group total at the group limit breaks the streak`() {
        val sessions = listOf(
            day(earliest, 30),
            day(DAY.minusDays(2), 30),
            day(DAY.minusDays(2), 30, OTHER_PKG),
            day(DAY.minusDays(1), 30)
        )
        assertEquals(1, streakOf(sessions, groupLimit = group))
    }

    @Test
    fun `C7 a group total under the group limit keeps the streak`() {
        val sessions = listOf(
            day(earliest, 30),
            day(DAY.minusDays(2), 20),
            day(DAY.minusDays(2), 20, OTHER_PKG),
            day(DAY.minusDays(1), 30)
        )
        assertEquals(3, streakOf(sessions, groupLimit = group))
    }

    @Test
    fun `C7 any group at its limit breaks the streak, not only the first one`() {
        val games = GroupLimit(setOf("com.test.third"), mins(30))
        val sessions = listOf(
            day(earliest, 10),
            day(DAY.minusDays(1), 30, "com.test.third")
        )
        assertEquals(0, streakOf(sessions, groups = listOf(group, games)))
    }
}
