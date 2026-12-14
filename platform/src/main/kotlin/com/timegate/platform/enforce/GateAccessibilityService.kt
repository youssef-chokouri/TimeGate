package com.timegate.platform.enforce

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.timegate.engine.enforce.BlockedApp
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

/** Watches which app comes to the front and covers it when it is blocked. */
class GateAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private var overlay: View? = null
    private val runner by lazy { EnforcementRunner(this, scope, ::block, ::removeOverlay) }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        // Our own block screen also sends window events.
        if (packageName != applicationContext.packageName) runner.onForeground(packageName)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    private fun block(app: BlockedApp) {
        removeOverlay()
        performGlobalAction(GLOBAL_ACTION_HOME)
        val actions = BlockActions(::removeOverlay, { runner.addExtraTime(app.packageName, it) }, runner::takeBreak)
        val view = blockView(this, app, actions)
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
}
