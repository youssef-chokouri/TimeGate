package com.timegate.engine.enforce

import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.decision.EXTRA_TIME_OPTIONS
import com.timegate.engine.decision.canRequestExtraTime
import com.timegate.engine.decision.evaluate
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.groupOf
import com.timegate.engine.mode.nextPauseChange
import com.timegate.engine.mode.pauseFor
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.sharedLeft
import com.timegate.engine.time.Interval
import com.timegate.engine.time.quotaDate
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

    /** Focus, bedtime and strict mode as they are now. */
    suspend fun modes(): Modes = Modes()

    /** Every stored session overlapping `[from, to)`. */
    suspend fun sessions(from: Instant, to: Instant): List<UsageSession>

    /** Sum of extra time granted to the app in `[from, to)`. */
    suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration

    suspend fun lastExtraTimeAt(packageName: String): Instant?

    suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration? = null)
}

data class BlockedApp(
    val packageName: String,
    val block: Decision.Block,
    val canAddTime: Boolean,
    val canTakeBreak: Boolean = false
)

/** The app will be blocked, or its Open Gate closes, at [deadline]. */
data class Warning(val packageName: String, val deadline: Instant, val inOpenGate: Boolean)

/** [nextCheckAt] is when to call [Enforcer.check] again even if nothing happens on screen. */
data class CheckResult(
    val blocked: List<BlockedApp>,
    val warnings: List<Warning>,
    val nextCheckAt: Instant?,
    /** The app on screen that must show its countdown first. */
    val pause: String? = null,
    /** Out of time or gate closed, but still open for messages. */
    val messagesLocked: Set<String> = emptySet()
)

// Reaches back far enough for an overnight gate's cap and for a session that is still running.
private val LOOK_BACK = Duration.ofDays(1)

// Focus and bedtime are not here: they block messages too.
private val LIMIT_REASONS = setOf(
    BlockReason.CLOSED_GATE,
    BlockReason.GATE_CAP_REACHED,
    BlockReason.QUOTA_REACHED,
    BlockReason.GROUP_LIMIT_REACHED
)

/** What one check decides with. */
private data class Context(
    val modes: Modes,
    val rules: Map<String, AppRule>,
    val sessions: List<UsageSession>,
    val today: Interval,
    val now: Instant,
    val zone: ZoneId
)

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
    private val passed = mutableMapOf<String, Instant>()

    /**
     * [foreground] is the app just shown, if known. Apps with a running session are checked too
     * (split screen). A [foreground] in [homePackages] is not checked itself.
     * [canLimitScreens] is true when the caller can keep an app on its messages pages.
     */
    suspend fun check(foreground: String?, homePackages: Set<String>, canLimitScreens: Boolean = false): CheckResult =
        mutex.withLock {
            // Launchers send late window events while another app is still on screen, so running apps
            // are checked anyway; only the home screen itself is not.
            val shown = foreground?.takeIf { it !in homePackages }
            refresh()
            val now = clock.instant()
            val modes = store.modes()
            val zoneId = modes.homeZone ?: zone()
            val today = quotaDay(quotaDate(now, zoneId), zoneId)
            val sessions = store.sessions(today.start - LOOK_BACK, today.end)
            val running = sessions.filter { it.end == null }.map { it.packageName }
            val rules = store.rules().associateBy { it.packageName }

            val context = Context(modes, rules, sessions, today, now, zoneId)
            val blocked = mutableListOf<BlockedApp>()
            val warnings = mutableListOf<Warning>()
            val nextChecks = mutableListOf<Instant>()
            for (packageName in (listOfNotNull(shown) + running).distinct()) {
                val inGroup = modes.groupOf(packageName) != null
                // A group member needs no rule of its own to be limited.
                val rule = rules[packageName] ?: AppRule(packageName).takeIf { inGroup }
                if (rule == null && packageName !in modes.focusApps) continue
                nextPauseChange(modes, now, zoneId)?.let(nextChecks::add)
                when (val decision = decide(packageName, rule, context)) {
                    is Decision.Block -> {
                        logBlock(packageName, decision, now)
                        blocked += blockedApp(packageName, rule, decision, context)
                        nextChecks += decision.until
                    }

                    is Decision.Allow -> {
                        blockedUntil.remove(packageName)
                        warning(packageName, decision, now)?.let(warnings::add)
                        val warnAt = decision.warnAt
                        nextChecks += if (warnAt != null && warnAt > now) warnAt else decision.validUntil
                    }

                    null -> blockedUntil.remove(packageName)
                }
            }
            val pause = shown?.takeIf { pauseDue(it, blocked, context) }
            val (locked, covered) = blocked.partition { keepsMessages(it, modes, canLimitScreens) }
            CheckResult(covered, warnings, nextChecks.minOrNull(), pause, locked.map { it.packageName }.toSet())
        }

    private fun keepsMessages(app: BlockedApp, modes: Modes, canLimitScreens: Boolean): Boolean =
        canLimitScreens && app.packageName in modes.messagesOnly && app.block.reason in LIMIT_REASONS

    private fun pauseDue(packageName: String, blocked: List<BlockedApp>, context: Context): Boolean =
        packageName in context.modes.pauseApps &&
            blocked.none { it.packageName == packageName } &&
            needsPause(passed[packageName], context.sessions.filter { it.packageName == packageName }, context.now)

    /** Focus and bedtime come first; a focus app without a rule has nothing else to decide. */
    private suspend fun decide(packageName: String, rule: AppRule?, context: Context): Decision? = with(context) {
        pauseFor(packageName, rule != null, modes, now, zone) ?: rule?.let {
            val extra = store.extraTime(packageName, today.start, today.end)
            val shared = sharedLeft(packageName, modes.groupOf(packageName), rules.values, sessions, now, zone)
            evaluate(it, sessions, now, zone, extra, shared)
        }
    }

    private suspend fun blockedApp(
        packageName: String,
        rule: AppRule?,
        block: Decision.Block,
        context: Context
    ): BlockedApp {
        // Extra time only helps against the daily limit.
        val canAdd = block.reason == BlockReason.QUOTA_REACHED &&
            rule != null &&
            mayAddTime(rule, context.now, context.modes)
        val canTakeBreak = block.reason == BlockReason.FOCUS && !context.modes.strict
        return BlockedApp(packageName, block, canAdd, canTakeBreak)
    }

    /** The user waited out the countdown and chose to open the app. */
    suspend fun passPause(packageName: String): Unit = mutex.withLock {
        passed[packageName] = clock.instant()
    }

    /** Returns false if [amount] is not one of the choices or the app may not have extra time today. */
    suspend fun addExtraTime(packageName: String, amount: Duration): Boolean = mutex.withLock {
        val rule = store.rules().firstOrNull { it.packageName == packageName }
        val allowed = amount in EXTRA_TIME_OPTIONS &&
            rule != null &&
            mayAddTime(rule, clock.instant(), store.modes())
        if (allowed) store.log(packageName, clock.instant(), EnforcementAction.EXTEND, amount)
        allowed
    }

    // Logged once per block, not on every check while it lasts.
    private suspend fun logBlock(packageName: String, block: Decision.Block, now: Instant) {
        if (blockedUntil.put(packageName, block.until) != block.until) {
            store.log(packageName, now, EnforcementAction.BLOCK)
        }
    }

    // Warns once per deadline.
    private suspend fun warning(packageName: String, allow: Decision.Allow, now: Instant): Warning? {
        val warnAt = allow.warnAt
        if (warnAt == null || warnAt > now || !warned.add(packageName to allow.validUntil)) return null
        store.log(packageName, now, EnforcementAction.WARN)
        return Warning(packageName, allow.validUntil, allow.inOpenGate)
    }

    private suspend fun mayAddTime(rule: AppRule, now: Instant, modes: Modes): Boolean {
        val zoneId = modes.homeZone ?: zone()
        val lastUsed = store.lastExtraTimeAt(rule.packageName)?.let { quotaDate(it, zoneId) }
        return rule.extraTimeEnabled && canRequestExtraTime(lastUsed, quotaDate(now, zoneId), modes.strict)
    }
}
