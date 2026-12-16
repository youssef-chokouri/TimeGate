package com.timegate.engine.decision

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

private data class GroupCase(val name: String, val old: GroupLimit?, val new: GroupLimit?, val loosening: Boolean)

class GroupLimitTest {
    private val now = local(DAY, 15)
    private val evening = local(DAY, 19, 30)

    private fun decide(
        appRule: AppRule = rule(limit = mins(60)),
        sessions: List<UsageSession> = emptyList(),
        sharedLeft: Duration?,
        at: Instant = now
    ): Decision = evaluate(appRule, sessions, at, PARIS, sharedLeft = sharedLeft)

    @Test
    fun `C6 group loosening is true for no group, a higher limit or a removed member, false for a lower limit`() {
        val two = setOf(PKG, OTHER_PKG)
        val cases = listOf(
            GroupCase("no old group", null, GroupLimit(two, mins(60)), false),
            GroupCase("group removed", GroupLimit(two, mins(60)), null, true),
            GroupCase("limit raised", GroupLimit(two, mins(60)), GroupLimit(two, mins(90)), true),
            GroupCase("limit lowered", GroupLimit(two, mins(60)), GroupLimit(two, mins(30)), false),
            GroupCase("same group", GroupLimit(two, mins(60)), GroupLimit(two, mins(60)), false),
            GroupCase("member added", GroupLimit(setOf(PKG), mins(60)), GroupLimit(two, mins(60)), false),
            GroupCase("member removed", GroupLimit(two, mins(60)), GroupLimit(setOf(PKG), mins(60)), true),
            GroupCase(
                "limit lowered and member added",
                GroupLimit(setOf(PKG), mins(60)),
                GroupLimit(two, mins(30)),
                false
            )
        )
        cases.forEach { c -> assertEquals(c.loosening, isLoosening(c.old, c.new), c.name) }
    }

    @Test
    fun `C6 with several groups, splitting or dropping a group loosens, a new or smaller group does not`() {
        val third = "com.test.third"
        val social = GroupLimit(setOf(PKG, OTHER_PKG), mins(60))
        val games = GroupLimit(setOf(third), mins(30))
        val cases = listOf(
            "same groups" to Triple(listOf(social, games), listOf(games, social), false),
            "new group" to Triple(listOf(social), listOf(social, games), false),
            "one group dropped" to Triple(listOf(social, games), listOf(social), true),
            "group split in two" to Triple(
                listOf(social),
                listOf(GroupLimit(setOf(PKG), mins(60)), GroupLimit(setOf(OTHER_PKG), mins(60))),
                true
            ),
            "two groups merged under the lower limit" to Triple(
                listOf(social, games),
                listOf(GroupLimit(setOf(PKG, OTHER_PKG, third), mins(30))),
                false
            ),
            "other group's limit raised" to Triple(
                listOf(social, games),
                listOf(social, GroupLimit(setOf(third), mins(45))),
                true
            )
        )
        cases.forEach { (name, case) -> assertEquals(case.third, isLoosening(case.first, case.second), name) }
    }

    @Test
    fun `C2 shared time below the own time left is the time left, with warning like a quota`() {
        assertEquals(
            Decision.Allow(inOpenGate = false, validUntil = local(DAY, 15, 10), warnAt = local(DAY, 15, 5)),
            decide(sharedLeft = mins(10))
        )
    }

    @Test
    fun `C2 zero shared time blocks with GROUP_LIMIT_REACHED until the next open gate, like QUOTA_REACHED`() {
        assertEquals(
            Decision.Block(BlockReason.GROUP_LIMIT_REACHED, until = local(DAY, 19), nextOpen = local(DAY, 19)),
            decide(sharedLeft = Duration.ZERO)
        )
    }

    @Test
    fun `C2 group block wins when the own limit is also used up`() {
        val used = listOf(session(local(DAY, 14), local(DAY, 15)))
        val decision = decide(sessions = used, sharedLeft = Duration.ZERO)
        assertEquals(BlockReason.GROUP_LIMIT_REACHED, (decision as Decision.Block).reason)
    }

    @Test
    fun `C2 own limit used up while shared time is left is QUOTA_REACHED`() {
        val used = listOf(session(local(DAY, 14), local(DAY, 15)))
        val decision = decide(sessions = used, sharedLeft = mins(30))
        assertEquals(BlockReason.QUOTA_REACHED, (decision as Decision.Block).reason)
    }

    @Test
    fun `C2 negative shared time blocks with GROUP_LIMIT_REACHED`() {
        val decision = decide(sharedLeft = mins(-15))
        assertEquals(BlockReason.GROUP_LIMIT_REACHED, (decision as Decision.Block).reason)
    }

    @Test
    fun `C2 an app without its own limit is still limited by the group`() {
        val noLimit = rule(limit = null)
        assertEquals(
            Decision.Allow(inOpenGate = false, validUntil = local(DAY, 15, 20), warnAt = local(DAY, 15, 15)),
            decide(appRule = noLimit, sharedLeft = mins(20))
        )
        val decision = decide(appRule = noLimit, sharedLeft = Duration.ZERO)
        assertEquals(BlockReason.GROUP_LIMIT_REACHED, (decision as Decision.Block).reason)
    }

    @Test
    fun `C2 a Closed Gate still wins over shared time left`() {
        val closed = closedGate(2, minuteOfDay(14), minuteOfDay(16))
        val decision = decide(appRule = rule(limit = mins(60), gates = listOf(closed)), sharedLeft = mins(30))
        assertEquals(BlockReason.CLOSED_GATE, (decision as Decision.Block).reason)
    }

    @Test
    fun `C2 inside an Open Gate the group does not block`() {
        assertEquals(
            Decision.Allow(inOpenGate = true, validUntil = local(DAY, 20), warnAt = local(DAY, 19, 55)),
            decide(sharedLeft = Duration.ZERO, at = evening)
        )
    }

    @Test
    fun `C2 after the last open gate the block lifts at the 07-00 day start and the next open gate is tomorrow`() {
        assertEquals(
            Decision.Block(BlockReason.GROUP_LIMIT_REACHED, until = local(NEXT_DAY, 7), nextOpen = local(NEXT_DAY, 19)),
            decide(sharedLeft = Duration.ZERO, at = local(DAY, 21))
        )
    }
}
