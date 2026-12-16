package com.timegate.platform.enforce

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.timegate.engine.enforce.BlockedApp
import com.timegate.engine.enforce.INSTAGRAM
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

/** Watches which app comes to the front and covers it when it is blocked. */
class GateAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private var overlay: View? = null
    private val screens by lazy { InstagramScreens(this, scope) }
    private val runner by lazy {
        EnforcementRunner(this, scope, ::block, ::pause, ::removeOverlay, screens::lock)
    }

    override fun onServiceConnected() {
        isConnected = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        // Our own block screen also sends window events.
        if (packageName == applicationContext.packageName) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) runner.onForeground(packageName)
        if (packageName == INSTAGRAM) screens.onEvent(event)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        isConnected = false
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    private fun block(app: BlockedApp) {
        removeOverlay()
        performGlobalAction(GLOBAL_ACTION_HOME)
        val actions = BlockActions(::removeOverlay, { runner.addExtraTime(app.packageName, it) }, runner::takeBreak)
        cover(blockView(this, app, actions))
    }

    // The app stays in front, behind the overlay: "Open" only has to remove it.
    private fun pause(packageName: String) {
        removeOverlay()
        val close = {
            removeOverlay()
            performGlobalAction(GLOBAL_ACTION_HOME)
            Unit
        }
        cover(pauseView(this, packageName, { runner.passPause(packageName) }, close))
    }

    private fun cover(view: View) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.OPAQUE
        )
        getSystemService(WindowManager::class.java).addView(view, params)
        overlay = view
    }

    private fun removeOverlay() {
        overlay?.let { getSystemService(WindowManager::class.java).removeView(it) }
        overlay = null
    }

    companion object {
        /** False when Android has not bound the service, or stopped it. */
        var isConnected = false
            private set
    }
}
