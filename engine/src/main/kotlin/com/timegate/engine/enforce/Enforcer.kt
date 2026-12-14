package com.timegate.engine.enforce

import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.decision.EXTRA_TIME_OPTIONS
import com.timegate.engine.decision.canRequestExtraTime
import com.timegate.engine.decision.evaluate
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.time.quotaDay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class EnforcementAction { BLOCK, WARN, EXTEND }

/** Storage port, implemented with Room in `:data`. */
interface EnforcementStore {
    /** Enabled rules only. */
    suspend fun rules(): List<AppRule>

    /** Every stored session overlapping `[from, to)`. */
    suspend fun sessions(from: Instant, to: Instant): List<UsageSession>

    /** Sum of extra time granted to the app in `[from, to)`. */
    suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration

    suspend fun lastExtraTimeAt(packageName: String): Instant?

    suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration? = null)
}

data class BlockedApp(val packageName: String, val block: Decision.Block, val canAddTime: Boolean)

/** The app will be blocked, or its Open Gate closes, at [deadline]. */
data class Warning(val packageName: String, val deadline: Instant, val inOpenGate: Boolean)

/** [nextCheckAt] is when to call [Enforcer.check] again even if nothing happens on screen. */
data class CheckResult(val blocked: List<BlockedApp>, val warnings: List<Warning>, val nextCheckAt: Instant?)

// Reaches back far enough for an overnight gate's cap and for a session that is still running.
private val LOOK_BACK = Duration.ofDays(1)

/** Decides what to do about the apps on screen. Keeps in memory what it already warned about. */
class Enforcer(
    private val store: EnforcementStore,
    /** Brings stored sessions up to date. */
    private val refresh: suspend () -> Unit,
    private val clock: Clock,
    private val zone: () -> ZoneId
) {
    private val mutex = Mutex()
    private val blockedUntil = mutableMapOf<String, Instant>()
    private val warned = mutableSetOf<Pair<String, Instant>>()

    /**
     * [foreground] is the app just shown, if known. Apps with a running session are checked too
     * (split screen). Nothing is checked while [foreground] is in [homePackages].
     */
    suspend fun check(foreground: String?, homePackages: Set<String>): CheckResult = mutex.withLock {
        if (foreground != null && foreground in homePackages) {
            return@withLock CheckResult(emptyList(), emptyList(), null)
        }
        refresh()
        val now = clock.instant()
        val zoneId = zone()
        val today = quotaDay(now.atZone(zoneId).toLocalDate(), zoneId)
        val sessions = store.sessions(today.start - LOOK_BACK, today.end)
        val running = sessions.filter { it.end == null }.map { it.packageName }
        val rules = store.rules().associateBy { it.packageName }

        val blocked = mutableListOf<BlockedApp>()
        val warnings = mutableListOf<Warning>()
        val nextChecks = mutableListOf<Instant>()
        for (rule in (listOfNotNull(foreground) + running).distinct().mapNotNull(rules::get)) {
            val extra = store.extraTime(rule.packageName, today.start, today.end)
            when (val decision = evaluate(rule, sessions, now, zoneId, extra)) {
                is Decision.Block -> {
                    blocked += onBlocked(rule, decision, now)
                    nextChecks += decision.until
                }

                is Decision.Allow -> {
                    blockedUntil.remove(rule.packageName)
                    val warnAt = decision.warnAt
                    if (warnAt != null && warnAt <= now && warned.add(rule.packageName to decision.validUntil)) {
                        warnings += Warning(rule.packageName, decision.validUntil, decision.inOpenGate)
                        store.log(rule.packageName, now, EnforcementAction.WARN)
                    }
                    nextChecks += if (warnAt != null && warnAt > now) warnAt else decision.validUntil
                }
            }
        }
        CheckResult(blocked, warnings, nextChecks.minOrNull())
    }

    /** Returns false if [amount] is not one of the choices or the app may not have extra time today. */
    suspend fun addExtraTime(packageName: String, amount: Duration): Boolean = mutex.withLock {
        val rule = store.rules().firstOrNull { it.packageName == packageName }
        val allowed = amount in EXTRA_TIME_OPTIONS && rule != null && mayAddTime(rule, clock.instant())
        if (allowed) store.log(packageName, clock.instant(), EnforcementAction.EXTEND, amount)
        allowed
    }

    private suspend fun onBlocked(rule: AppRule, decision: Decision.Block, now: Instant): BlockedApp {
        // Logged once per block, not on every check while it lasts.
        if (blockedUntil.put(rule.packageName, decision.until) != decision.until) {
            store.log(rule.packageName, now, EnforcementAction.BLOCK)
        }
        val canAdd = decision.reason == BlockReason.QUOTA_REACHED && mayAddTime(rule, now)
        return BlockedApp(rule.packageName, decision, canAdd)
    }

    // Strict mode arrives with settings (Phase 5).
    private suspend fun mayAddTime(rule: AppRule, now: Instant): Boolean {
        val zoneId = zone()
        val lastUsed = store.lastExtraTimeAt(rule.packageName)?.atZone(zoneId)?.toLocalDate()
        return rule.extraTimeEnabled &&
            canRequestExtraTime(lastUsed, now.atZone(zoneId).toLocalDate(), strictMode = false)
    }
}
