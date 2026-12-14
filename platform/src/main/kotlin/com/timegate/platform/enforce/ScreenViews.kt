package com.timegate.platform.enforce

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

private const val BACKGROUND = "#1B3A4B"
private const val PADDING_DP = 32

internal const val TITLE_SP = 26f
internal const val BODY_SP = 18f

/** The full screen behind the block and pause screens. Plain views: they are also drawn in a service window. */
internal fun screenLayout(context: Context) = LinearLayout(context).apply {
    val padding = (PADDING_DP * context.resources.displayMetrics.density).toInt()
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER
    setBackgroundColor(Color.parseColor(BACKGROUND))
    setPadding(padding, padding, padding, padding)
    isClickable = true
}

internal fun LinearLayout.text(value: String, sizeSp: Float): TextView = TextView(context).also {
    it.text = value
    it.textSize = sizeSp
    it.setTextColor(Color.WHITE)
    it.gravity = Gravity.CENTER
    it.setPadding(0, 0, 0, paddingLeft / 2)
    addView(it)
}

internal fun LinearLayout.button(value: String, onClick: () -> Unit): Button = Button(context).also {
    it.text = value
    it.setOnClickListener { onClick() }
    addView(it)
}
