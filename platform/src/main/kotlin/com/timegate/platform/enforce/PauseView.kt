package com.timegate.platform.enforce

import android.content.Context
import android.view.View
import com.timegate.platform.R

private const val SECONDS = 10
private const val TICK_MS = 1_000L

/** Which app the pause screen is up for, so a new check does not restart the countdown. */
internal object PauseScreen {
    var shownFor: String? = null
}

/** A short wait before an app opens. [open] is only possible once the countdown is over. */
internal fun pauseView(context: Context, packageName: String, open: () -> Unit, close: () -> Unit): View {
    val screen = screenLayout(context)
    screen.text(context.getString(R.string.pause_title, context.appLabel(packageName)), TITLE_SP)
    screen.text(context.getString(R.string.pause_body), BODY_SP)
    screen.button(context.getString(R.string.action_close), close)
    val openButton = screen.button("", open)
    var left = SECONDS
    val tick = object : Runnable {
        override fun run() {
            openButton.isEnabled = left == 0
            openButton.text = if (left == 0) {
                context.getString(R.string.action_open)
            } else {
                context.getString(R.string.action_open_in, left)
            }
            if (left > 0) {
                left--
                screen.postDelayed(this, TICK_MS)
            }
        }
    }
    screen.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            PauseScreen.shownFor = packageName
            tick.run()
        }

        override fun onViewDetachedFromWindow(view: View) {
            if (PauseScreen.shownFor == packageName) PauseScreen.shownFor = null
            screen.removeCallbacks(tick)
        }
    })
    return screen
}
