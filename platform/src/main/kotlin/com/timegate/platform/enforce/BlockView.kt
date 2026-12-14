package com.timegate.platform.enforce

import android.content.Context
import android.view.View
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.EXTRA_TIME_OPTIONS
import com.timegate.engine.enforce.BlockedApp
import com.timegate.platform.R
import java.time.Duration

internal class BlockActions(val close: () -> Unit, val extraTime: (Duration) -> Unit, val takeBreak: () -> Unit)

/** The block screen: red lock, the reason, when it opens, a kind line; extra time and break only when allowed. */
internal fun blockView(context: Context, app: BlockedApp, actions: BlockActions): View {
    val (title, body) = blockText(context, app)
    return screenLayout(context, R.drawable.bg_block).apply {
        spacer()
        icon(R.drawable.ic_lock_screen, R.drawable.ring_closed)
        text(title, TITLE_SP, bold = true).also { it.setPadding(0, context.dp(GAP_TOP_DP), 0, 0) }
        text(body, BODY_SP, R.color.tg_muted)
        card(context.getString(kindLine(app.block.reason)))
        spacer()
        if (app.canAddTime) {
            text(context.getString(R.string.extra_time_label), SMALL_SP, R.color.tg_muted)
            val labels = EXTRA_TIME_OPTIONS.map {
                context.getString(R.string.action_extra_time, it.toMinutes().toInt())
            }
            buttonRow(labels) { actions.extraTime(EXTRA_TIME_OPTIONS[it]) }
        }
        if (app.canTakeBreak) button(context.getString(R.string.action_break), primary = false, actions.takeBreak)
        button(context.getString(R.string.action_close), primary = true, actions.close)
    }
}

private const val GAP_TOP_DP = 16

/** One fixed, friendly line per reason. */
internal fun kindLine(reason: BlockReason): Int = when (reason) {
    BlockReason.QUOTA_REACHED -> R.string.kind_quota
    BlockReason.CLOSED_GATE -> R.string.kind_closed
    BlockReason.GATE_CAP_REACHED -> R.string.kind_cap
    BlockReason.GROUP_LIMIT_REACHED -> R.string.kind_group
    BlockReason.FOCUS -> R.string.kind_focus
    BlockReason.BEDTIME -> R.string.kind_bedtime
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
