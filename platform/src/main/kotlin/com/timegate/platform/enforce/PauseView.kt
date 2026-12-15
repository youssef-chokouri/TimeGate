package com.timegate.platform.enforce

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.timegate.platform.R

private const val SECONDS = 10
private const val TICK_MS = 1_000L
private const val BREATH_MS = 4_000L
private const val BREATH_SCALE = 1.12f
private const val CIRCLE_DP = 170
private const val NUMBER_SP = 36f
private const val DISABLED_ALPHA = 0.45f

/** Space under the circle: a quarter of its size, room for the breathing scale. */
private const val CIRCLE_GAP_SHARE = 4

/** Which app the pause screen is up for, so a new check does not restart the countdown. */
internal object PauseScreen {
    var shownFor: String? = null
}

/**
 * A short wait before an app opens: a breathing circle counts down from 10. [open] is only possible at 0;
 * the big button is [close].
 */
internal fun pauseView(context: Context, packageName: String, open: () -> Unit, close: () -> Unit): View {
    val name = context.appLabel(packageName)
    val screen = screenLayout(context, R.drawable.bg_pause)
    screen.spacer()
    val circle = screen.breathCircle()
    screen.text(context.getString(R.string.pause_title), TITLE_SP, bold = true)
    screen.text(context.getString(R.string.pause_body, name), BODY_SP, R.color.tg_muted)
    screen.spacer()
    val openButton = screen.button("", primary = false, open)
    screen.button(context.getString(R.string.action_go_back), primary = true, close)
    val breathing = ObjectAnimator.ofPropertyValuesHolder(
        circle,
        PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, BREATH_SCALE),
        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, BREATH_SCALE)
    ).apply {
        duration = BREATH_MS
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
    }
    var left = SECONDS
    val tick = object : Runnable {
        override fun run() {
            if (left == 0) {
                // Spoken once, when the wait is over; the numbers before it are not announced.
                circle.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                circle.contentDescription = context.getString(R.string.pause_ready, name)
            }
            circle.text = "$left"
            openButton.isEnabled = left == 0
            openButton.alpha = if (left == 0) 1f else DISABLED_ALPHA
            openButton.text = if (left == 0) {
                context.getString(R.string.action_open, name)
            } else {
                context.getString(R.string.action_open_in, name, left)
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
            breathing.start()
        }

        override fun onViewDetachedFromWindow(view: View) {
            if (PauseScreen.shownFor == packageName) PauseScreen.shownFor = null
            screen.removeCallbacks(tick)
            breathing.cancel()
        }
    })
    return screen
}

private fun LinearLayout.breathCircle(): TextView = TextView(context).also {
    it.setBackgroundResource(R.drawable.breath_circle)
    it.gravity = Gravity.CENTER
    it.textSize = NUMBER_SP
    it.typeface = Typeface.DEFAULT_BOLD
    it.setTextColor(context.getColor(R.color.tg_text))
    val size = context.dp(CIRCLE_DP)
    addView(it, LinearLayout.LayoutParams(size, size).apply { bottomMargin = size / CIRCLE_GAP_SHARE })
}
