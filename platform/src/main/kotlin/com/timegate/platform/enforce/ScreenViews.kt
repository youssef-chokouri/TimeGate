package com.timegate.platform.enforce

import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.timegate.platform.R

private const val PADDING_DP = 24
private const val ICON_DP = 96
private const val ICON_PADDING_DP = 28
private const val BUTTON_DP = 52
private const val GAP_DP = 10
private const val CARD_PADDING_DP = 16
private const val BUTTON_SP = 16f

internal const val TITLE_SP = 26f
internal const val BODY_SP = 15f
internal const val SMALL_SP = 13f

internal fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/**
 * The full screen behind the block and pause screens, always dark. Plain views: they are also drawn in a
 * service window. Use [spacer] to push the buttons to the bottom.
 */
internal fun screenLayout(context: Context, background: Int) = LinearLayout(context).apply {
    val padding = context.dp(PADDING_DP)
    orientation = LinearLayout.VERTICAL
    gravity = Gravity.CENTER_HORIZONTAL
    setBackgroundResource(background)
    setPadding(padding, padding * 2, padding, padding)
    isClickable = true
}

/** Takes the free height, so what follows sits at the bottom. */
internal fun LinearLayout.spacer() {
    addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
}

/** A round icon, on the [ring] drawable when given. */
internal fun LinearLayout.icon(drawable: Int, ring: Int?): ImageView = ImageView(context).also {
    it.setImageResource(drawable)
    if (ring != null) it.setBackgroundResource(ring)
    val padding = context.dp(ICON_PADDING_DP)
    it.setPadding(padding, padding, padding, padding)
    addView(it, LinearLayout.LayoutParams(context.dp(ICON_DP), context.dp(ICON_DP)))
}

internal fun LinearLayout.text(
    value: String,
    sizeSp: Float,
    color: Int = R.color.tg_text,
    bold: Boolean = false
): TextView = TextView(context).also {
    it.text = value
    it.textSize = sizeSp
    it.setTextColor(context.getColor(color))
    if (bold) it.typeface = Typeface.DEFAULT_BOLD
    it.gravity = Gravity.CENTER
    addView(it, gapParams(WRAP_CONTENT))
}

/** A muted line in a rounded card. */
internal fun LinearLayout.card(value: String): TextView = TextView(context).also {
    val padding = context.dp(CARD_PADDING_DP)
    it.text = value
    it.textSize = BODY_SP
    it.setTextColor(context.getColor(R.color.tg_muted))
    it.setBackgroundResource(R.drawable.bg_card)
    it.setPadding(padding, padding, padding, padding)
    addView(it, gapParams(MATCH_PARENT).apply { topMargin = context.dp(GAP_DP * 2) })
}

/** A full-width round button: violet when [primary], else on a dark card. */
internal fun LinearLayout.button(value: String, primary: Boolean, onClick: () -> Unit): Button =
    pill(value, primary, onClick).also { addView(it, gapParams(MATCH_PARENT)) }

/** Secondary buttons side by side; [onClick] gets the index of the tapped one. */
internal fun LinearLayout.buttonRow(labels: List<String>, onClick: (Int) -> Unit) {
    val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
    labels.forEachIndexed { index, label ->
        val button = pill(label, primary = false) { onClick(index) }
        row.addView(
            button,
            LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                if (index > 0) marginStart = context.dp(GAP_DP)
            }
        )
    }
    addView(row, gapParams(MATCH_PARENT))
}

private fun LinearLayout.pill(value: String, primary: Boolean, onClick: () -> Unit) = Button(context).apply {
    text = value
    textSize = BUTTON_SP
    isAllCaps = false
    // At least this tall, taller when a long label wraps at a large font.
    minHeight = context.dp(BUTTON_DP)
    typeface = Typeface.DEFAULT_BOLD
    stateListAnimator = null
    setTextColor(context.getColor(if (primary) R.color.tg_on_primary else R.color.tg_primary_light))
    setBackgroundResource(if (primary) R.drawable.btn_primary else R.drawable.btn_secondary)
    setOnClickListener { onClick() }
}

private fun LinearLayout.gapParams(width: Int, height: Int = WRAP_CONTENT) =
    LinearLayout.LayoutParams(width, height).apply {
        topMargin = context.dp(GAP_DP)
    }
