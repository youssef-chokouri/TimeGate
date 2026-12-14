package com.timegate.platform.enforce

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.EXTRA_TIME_OPTIONS
import com.timegate.engine.enforce.BlockedApp
import com.timegate.platform.R
import java.time.Duration

private const val BACKGROUND = "#1B3A4B"
private const val TITLE_SP = 26f
private const val BODY_SP = 18f
private const val PADDING_DP = 32

internal class BlockActions(val close: () -> Unit, val extraTime: (Duration) -> Unit, val takeBreak: () -> Unit)

/** The block screen. Plain views: it is also drawn in a service window, where Compose needs extra plumbing. */
internal fun blockView(context: Context, app: BlockedApp, actions: BlockActions): View {
    val padding = (PADDING_DP * context.resources.displayMetrics.density).toInt()
    val (title, body) = blockText(context, app)

    fun text(value: String, sizeSp: Float) = TextView(context).apply {
        text = value
        textSize = sizeSp
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(0, 0, 0, padding / 2)
    }

    fun button(value: String, onClick: () -> Unit) = Button(context).apply {
        text = value
        setOnClickListener { onClick() }
    }

    return LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(Color.parseColor(BACKGROUND))
        setPadding(padding, padding, padding, padding)
        isClickable = true
        addView(text(title, TITLE_SP))
        addView(text(body, BODY_SP))
        addView(button(context.getString(R.string.action_close), actions.close))
        if (app.canTakeBreak) addView(button(context.getString(R.string.action_break), actions.takeBreak))
        if (app.canAddTime) {
            addView(text(context.getString(R.string.extra_time_label), BODY_SP))
            EXTRA_TIME_OPTIONS.forEach { amount ->
                val label = context.getString(R.string.action_extra_time, amount.toMinutes().toInt())
                addView(button(label) { actions.extraTime(amount) })
            }
        }
    }
}

private fun blockText(context: Context, app: BlockedApp): Pair<String, String> {
    val name = context.appLabel(app.packageName)
    val until = context.timeLabel(app.block.until)
    return when (app.block.reason) {
        BlockReason.QUOTA_REACHED -> {
            val opening = app.block.nextOpen?.takeIf { it <= app.block.until }
            val body = if (opening != null) {
                context.getString(R.string.block_quota_opens, name, context.timeLabel(opening))
            } else {
                context.getString(R.string.block_quota_unlocks, name, until)
            }
            context.getString(R.string.block_quota_title) to body
        }

        BlockReason.CLOSED_GATE ->
            context.getString(R.string.block_closed_title, until) to
                context.getString(R.string.block_closed_body, name, until)

        BlockReason.GATE_CAP_REACHED ->
            context.getString(R.string.block_cap_title) to context.getString(R.string.block_cap_body, name, until)

        BlockReason.FOCUS ->
            context.getString(R.string.block_focus_title) to context.getString(R.string.block_focus_body, name)

        BlockReason.BEDTIME ->
            context.getString(R.string.block_bedtime_title) to
                context.getString(R.string.block_bedtime_body, name, until)
    }
}
