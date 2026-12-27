package com.timegate.platform.enforce

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.timegate.engine.enforce.INSTAGRAM
import com.timegate.engine.enforce.ReelWatch
import com.timegate.engine.enforce.ScreenAction
import com.timegate.engine.enforce.messagesOnlyAction
import com.timegate.engine.enforce.shownTab
import com.timegate.platform.TimeGateHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val ID = "$INSTAGRAM:id/"
private const val MESSAGES_TAB = "direct_tab"
private val TABS = listOf("feed_tab", "clips_tab", "search_tab", MESSAGES_TAB, "profile_tab")
private const val REEL_PAGER = "clips_viewer_view_pager"
private const val TAB_BAR = "tab_bar"

// The header of a post in the home feed.
private const val FEED_POST = "row_feed_profile_header"

// One click per page change; Instagram needs a moment to show the messages.
private const val CLICK_GAP_MS = 1_000L

/**
 * "Messages only": watches which Instagram page is open and goes back to the chats from the others.
 * Only view ids, the selected tab and the reel position are looked at, never text.
 */
internal class InstagramScreens(private val service: AccessibilityService, scope: CoroutineScope) {
    private var enabled = false
    private var locked = false
    private val reel = ReelWatch()
    private var actedAt = 0L

    init {
        val host = service.applicationContext as TimeGateHost
        scope.launch {
            host.settingsStore.settings.collect { enabled = it.instaMessagesOnly }
        }
    }

    fun lock(packages: Set<String>) {
        locked = INSTAGRAM in packages
        if (locked) check(reelSwiped = false)
    }

    fun onEvent(event: AccessibilityEvent) {
        if (!enabled) return
        val scrolledReels = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            event.source?.viewIdResourceName == ID + REEL_PAGER
        check(reelSwiped = scrolledReels && reel.swiped(event.fromIndex))
    }

    private fun check(reelSwiped: Boolean) {
        val root = service.rootInActiveWindow?.takeIf { enabled && it.packageName?.toString() == INSTAGRAM } ?: return
        if (root.find(REEL_PAGER) == null) reel.reset()
        val selected = shownTab(
            TABS.firstOrNull { root.find(it)?.isSelected == true },
            tabBar = root.find(TAB_BAR) != null,
            feedPosts = root.find(FEED_POST) != null
        )
        val action = messagesOnlyAction(selected, locked, reelSwiped)
        if (action != ScreenAction.NONE && uptime() - actedAt >= CLICK_GAP_MS) leave(root, action)
    }

    private fun leave(root: AccessibilityNodeInfo, action: ScreenAction) {
        actedAt = uptime()
        reel.reset()
        val clicked = action == ScreenAction.TO_MESSAGES &&
            root.find(MESSAGES_TAB)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (!clicked) service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    }

    private fun uptime(): Long = SystemClock.elapsedRealtime()

    private fun AccessibilityNodeInfo.find(id: String): AccessibilityNodeInfo? =
        findAccessibilityNodeInfosByViewId(ID + id).firstOrNull { it.isVisibleToUser }
}
