package com.timegate.platform.enforce

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.timegate.engine.enforce.BlockedApp
import com.timegate.engine.enforce.CheckResult
import com.timegate.engine.enforce.Warning
import com.timegate.platform.R
import com.timegate.platform.TimeGateHost
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MIN_WAIT_MS = 500L
private const val SECONDS_PER_MINUTE = 60

// Fires for the notification shade, volume panel and the like: not a change of app.
private const val SYSTEM_UI = "com.android.systemui"

// Window events of the same app this close together are one opening.
private const val REPEAT_GAP_MS = 2_000L

/**
 * Runs checks and keeps one timer for the next moment something can change.
 * [scope] must run on a single thread (the main dispatcher).
 */
internal class EnforcementRunner(
    private val context: Context,
    private val scope: CoroutineScope,
    private val show: (BlockedApp) -> Unit,
    private val showPause: (String) -> Unit,
    private val clear: () -> Unit,
    /** Set only by a caller that can read the screen: the apps to keep on their messages pages. */
    private val lockToMessages: ((Set<String>) -> Unit)? = null
) {
    private val host = context.applicationContext as TimeGateHost
    private val homePackages: Set<String> by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

        @Suppress("DEPRECATION") // the replacement needs Android 13
        val launchers = context.packageManager.queryIntentActivities(home, 0)
        launchers.map { it.activityInfo.packageName }.toSet()
    }
    private var timer: Job? = null
    private var lastForeground: String? = null
    private var lastCheckAt = 0L
    private val checks = Mutex()

    var nextCheckAt: Instant? = null
        private set

    fun onForeground(foreground: String?) {
        // An app sends many window events while it opens: one check covers them, and saves battery.
        val now = SystemClock.elapsedRealtime()
        if (foreground != null && foreground == lastForeground && now - lastCheckAt < REPEAT_GAP_MS) return
        lastForeground = foreground
        lastCheckAt = now
        check(foreground)
    }

    private fun check(foreground: String?) {
        // A running check is never cancelled: it may already have recorded a warning it has not shown.
        scope.launch { checks.withLock { runCheck(foreground) } }
    }

    fun addExtraTime(packageName: String, amount: Duration) {
        scope.launch {
            host.enforcer.addExtraTime(packageName, amount)
            clear()
        }
    }

    fun takeBreak() {
        scope.launch {
            host.takeBreak()
            clear()
        }
    }

    fun passPause(packageName: String) {
        scope.launch {
            host.enforcer.passPause(packageName)
            clear()
        }
    }

    private fun present(result: CheckResult, foreground: String?) {
        // On the home screen the block screen stays until the user closes it; the pause screen goes away.
        val blocked = result.blocked.firstOrNull()
        val pause = result.pause
        if (blocked != null) {
            show(blocked)
        } else if (pause != null) {
            if (PauseScreen.shownFor != pause) showPause(pause)
        } else if (foreground != null && foreground != SYSTEM_UI) {
            // Another app came up (an incoming call, say): never keep it covered.
            if (foreground !in homePackages || PauseScreen.shownFor != null) clear()
        }
    }

    private suspend fun runCheck(foreground: String?) {
        val result = host.enforcer.check(foreground, homePackages, lockToMessages != null)
        lockToMessages?.invoke(result.messagesLocked)
        result.warnings.forEach(::warn)
        present(result, foreground)
        timer?.cancel()
        nextCheckAt = result.nextCheckAt
        val at = result.nextCheckAt ?: return
        timer = scope.launch {
            delay(maxOf(MIN_WAIT_MS, Duration.between(host.clock.instant(), at).toMillis()))
            check(foreground)
        }
    }

    private fun warn(warning: Warning) {
        val seconds = Duration.between(host.clock.instant(), warning.deadline).seconds
        val minutes = ((seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).toInt().coerceAtLeast(1)
        val text = if (warning.inOpenGate) R.string.warning_gate else R.string.warning_limit
        val title = context.getString(text, context.appLabel(warning.packageName), minutes)
        val notification = context.notification(Channel.WARNINGS, R.string.channel_warnings, title)
        context.post(warning.packageName.hashCode(), notification)
    }
}
