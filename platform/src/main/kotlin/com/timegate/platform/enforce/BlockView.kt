package com.timegate.platform.enforce

import android.content.Context
import android.view.View
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.EXTRA_TIME_OPTIONS
import com.timegate.engine.enforce.BlockedApp
import com.timegate.platform.R
import java.time.Duration

internal class BlockActions(val close: () -> Unit, val extraTime: (Duration) -> Unit, val takeBreak: () -> Unit)

/** The block screen. */
internal fun blockView(context: Context, app: BlockedApp, actions: BlockActions): View {
    val (title, body) = blockText(context, app)
    return screenLayout(context).apply {
        text(title, TITLE_SP)
        text(body, BODY_SP)
        button(context.getString(R.string.action_close), actions.close)
        if (app.canTakeBreak) button(context.getString(R.string.action_break), actions.takeBreak)
        if (app.canAddTime) {
            text(context.getString(R.string.extra_time_label), BODY_SP)
            EXTRA_TIME_OPTIONS.forEach { amount ->
                val label = context.getString(R.string.action_extra_time, amount.toMinutes().toInt())
                button(label) { actions.extraTime(amount) }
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

        BlockReason.GROUP_LIMIT_REACHED ->
            context.getString(R.string.block_group_title) to context.getString(R.string.block_group_body, name, until)

        BlockReason.FOCUS ->
            context.getString(R.string.block_focus_title) to context.getString(R.string.block_focus_body, name)

        BlockReason.BEDTIME ->
            context.getString(R.string.block_bedtime_title) to
                context.getString(R.string.block_bedtime_body, name, until)
    }
}
