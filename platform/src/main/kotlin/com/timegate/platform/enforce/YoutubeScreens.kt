package com.timegate.platform.enforce

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.platform.TimeGateHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The Shorts player. Found on the S25 in December 2026; a YouTube update can rename it.
// Events are looked at once a second at most, to save battery.
private const val CHECK_GAP_MS = 1_000L

// One back press per second, so YouTube is not closed while it leaves the Shorts screen.
private const val BACK_GAP_MS = 1_000L

private const val SHORTS_PLAYER = "$YOUTUBE:id/reel_watch_player"

/**
 * "Count only Shorts": records the time YouTube's Shorts screen is open, and goes back from it while YouTube's
 * limit is used up. Only the Shorts player's view id is looked at, never text.
 */
internal class YoutubeScreens(private val service: AccessibilityService, private val scope: CoroutineScope) {
    private val host = service.applicationContext as TimeGateHost
    private var enabled = false
    private var locked = false
    private var onShorts = false
    private var backAt = 0L
    private var pending: Job? = null

    init {
        scope.launch {
            host.settingsStore.settings.collect {
                enabled = it.ytShortsOnly
                if (!enabled) setShorts(false)
            }
        }
        // A row left open when the service stopped.
        scope.launch { host.usageStore.endShorts(host.clock.instant()) }
    }

    fun lock(packages: Set<String>) {
        locked = YOUTUBE in packages
        check()
    }

    /** Any event from YouTube. A playing video sends many: they are looked at once a second at most. */
    fun onEvent() {
        if (!enabled || pending?.isActive == true) return
        pending = scope.launch {
            delay(CHECK_GAP_MS)
            check()
        }
    }

    /** Another app came to the front. */
    fun left() = setShorts(false)

    private fun check() {
        if (!enabled) return
        val root = service.rootInActiveWindow?.takeIf { it.packageName?.toString() == YOUTUBE } ?: return
        val shorts = root.findAccessibilityNodeInfosByViewId(SHORTS_PLAYER).any(AccessibilityNodeInfo::isVisibleToUser)
        setShorts(shorts)
        if (shorts && locked && SystemClock.elapsedRealtime() - backAt >= BACK_GAP_MS) {
            backAt = SystemClock.elapsedRealtime()
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        }
    }

    private fun setShorts(shorts: Boolean) {
        if (shorts == onShorts) return
        onShorts = shorts
        val now = host.clock.instant()
        scope.launch { if (shorts) host.usageStore.startShorts(now) else host.usageStore.endShorts(now) }
    }
}
