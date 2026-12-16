package com.timegate.engine.decision

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.usageIntervals
import com.timegate.engine.quota.usageOn
import com.timegate.engine.time.GateInstance
import com.timegate.engine.time.Interval
import com.timegate.engine.time.closedTime
import com.timegate.engine.time.expandGates
import com.timegate.engine.time.intersect
import com.timegate.engine.time.openTime
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import com.timegate.engine.time.total
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class BlockReason { CLOSED_GATE, GATE_CAP_REACHED, QUOTA_REACHED, FOCUS, BEDTIME, GROUP_LIMIT_REACHED }

sealed interface Decision {
    /**
     * [validUntil] is the next instant the decision can change. [warnAt] is when to warn that the app
     * is about to be blocked or the Open Gate is about to close; null if nothing is coming.
     */
    data class Allow(val inOpenGate: Boolean, val validUntil: Instant, val warnAt: Instant?) : Decision

    /** [until] is when the block lifts. [nextOpen] is the next Open Gate start, if any. */
    data class Block(val reason: BlockReason, val until: Instant, val nextOpen: Instant?) : Decision
}

// Far enough back for an overnight gate, far enough ahead to find a once-a-week gate.
private val LOOK_BACK = Duration.ofDays(2)
private val LOOK_AHEAD = Duration.ofDays(8)

/**
 * [extraTime] is what the user added to today's limit with the extra-time button.
 * [sharedLeft] is what is left of the group limit; null for apps outside the group.
 */
@Suppress("LongParameterList") // plain inputs of one pure calculation
fun evaluate(
    rule: AppRule,
    sessions: List<UsageSession>,
    now: Instant,
    zone: ZoneId,
    extraTime: Duration = Duration.ZERO,
    sharedLeft: Duration? = null
): Decision = Evaluation(rule, sessions, now, zone, extraTime, sharedLeft).decide()

private class Evaluation(
    private val rule: AppRule,
    private val sessions: List<UsageSession>,
    private val now: Instant,
    private val zone: ZoneId,
    private val extraTime: Duration,
    private val sharedLeft: Duration?
) {
    private val gates: List<GateInstance> =
        expandGates(rule.gates, Interval(now - LOOK_BACK, now + LOOK_AHEAD), zone)
    private val closed = gates.closedTime()
    private val open = gates.openTime()

    fun decide(): Decision {
        val closedNow = closed.firstOrNull { now in it }
        val openNow = open.firstOrNull { now in it }
        return when {
            closedNow != null -> block(BlockReason.CLOSED_GATE, closedNow.end)
            openNow != null -> inOpenGate(openNow)
            else -> outsideGates()
        }
    }

    private fun inOpenGate(openNow: Interval): Decision {
        val cap = rule.openGateCap ?: return allow(inOpenGate = true, openNow.end, closingWarning(openNow.end))
        // The cap belongs to one gate occurrence, so an overnight gate has one budget.
        val instance = gates.first { it.gate.type == GateType.OPEN && now in it.interval }.interval
        val gateEnd = minOf(openNow.end, instance.end)
        val used = usageIntervals(sessions, rule.packageName, instance, now).intersect(open).total()
        val left = cap - used
        return if (left <= Duration.ZERO) {
            block(BlockReason.GATE_CAP_REACHED, gateEnd)
        } else {
            val until = minOf(gateEnd, now + left)
            allow(inOpenGate = true, until, closingWarning(until))
        }
    }

    private fun outsideGates(): Decision {
        val today = quotaDate(now, zone)
        val midnight = quotaDay(today, zone).end
        val nextOpen = open.firstOrNull { it.start > now }?.start
        val nextClosed = closed.firstOrNull { it.start > now }?.start
        val ownLeft = rule.dailyLimit?.let { it + extraTime - usageOn(today, sessions, rule, zone, now).counted }
        val left = listOfNotNull(ownLeft, sharedLeft).minOrNull()
        if (left != null && left <= Duration.ZERO) {
            // The quota lifts at the next gate or midnight, unless a Closed Gate is still running then.
            val quotaLifts = minOf(nextOpen ?: midnight, midnight)
            val until = closed.firstOrNull { quotaLifts in it }?.end ?: quotaLifts
            // Extra time cannot help against the group limit, so that reason wins.
            val groupUsedUp = sharedLeft != null && sharedLeft <= Duration.ZERO
            val reason = if (groupUsedUp) BlockReason.GROUP_LIMIT_REACHED else BlockReason.QUOTA_REACHED
            return Decision.Block(reason, until, nextOpen)
        }
        val runsOut = left?.let { now + it }
        val validUntil = listOfNotNull(runsOut, nextClosed, nextOpen, midnight).min()
        val blockComing = validUntil == runsOut || validUntil == nextClosed
        return allow(inOpenGate = false, validUntil, if (blockComing) warnAt(validUntil) else null)
    }

    private fun block(reason: BlockReason, until: Instant) =
        Decision.Block(reason, until, open.firstOrNull { it.start >= until }?.start)

    private fun allow(inOpenGate: Boolean, validUntil: Instant, warnAt: Instant?) =
        Decision.Allow(inOpenGate, validUntil, warnAt)

    /** A gate that runs past the look-ahead window never closes, so there is nothing to warn about. */
    private fun closingWarning(end: Instant): Instant? = if (end < now + LOOK_AHEAD) warnAt(end) else null

    private fun warnAt(deadline: Instant): Instant = maxOf(now, deadline - rule.warnBefore)
}
