package com.timegate.platform.enforce

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.enforce.BlockedApp
import com.timegate.platform.TimeGateHost
import java.time.Instant
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val PACKAGE = "package"
private const val PAUSE = "pause"
private const val REASON = "reason"
private const val UNTIL = "until"
private const val NEXT_OPEN = "next_open"
private const val CAN_ADD_TIME = "can_add_time"
private const val CAN_TAKE_BREAK = "can_take_break"
private const val NONE = -1L

/** Block and pause screens for fallback mode, when there is no accessibility service to draw an overlay. */
class BlockActivity : Activity() {
    private val scope = MainScope()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    override fun onStop() {
        super.onStop()
        // Leaving the pause screen drops it, so coming back to the app asks again.
        if (intent.hasExtra(PAUSE)) finish()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun render(intent: Intent) {
        intent.getStringExtra(PAUSE)?.let { return renderPause(it) }
        val app = intent.blockedApp() ?: return finish()
        val host = applicationContext as TimeGateHost
        fun thenClose(work: suspend () -> Unit) {
            scope.launch {
                work()
                finish()
            }
        }
        val actions = BlockActions(
            close = ::goHome,
            extraTime = { amount -> thenClose { host.enforcer.addExtraTime(app.packageName, amount) } },
            takeBreak = { thenClose { host.takeBreak() } }
        )
        setContentView(blockView(this, app, actions))
    }

    private fun renderPause(packageName: String) {
        val host = applicationContext as TimeGateHost
        val open: () -> Unit = {
            scope.launch {
                host.enforcer.passPause(packageName)
                finish()
            }
        }
        setContentView(pauseView(this, packageName, open, ::goHome))
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }

    private fun Intent.blockedApp(): BlockedApp? {
        val packageName = getStringExtra(PACKAGE)
        val reason = getStringExtra(REASON)?.let(BlockReason::valueOf)
        if (packageName == null || reason == null) return null
        val nextOpen = getLongExtra(NEXT_OPEN, NONE).takeIf { it != NONE }?.let(Instant::ofEpochMilli)
        val block = Decision.Block(reason, Instant.ofEpochMilli(getLongExtra(UNTIL, 0)), nextOpen)
        val canAddTime = getBooleanExtra(CAN_ADD_TIME, false)
        return BlockedApp(packageName, block, canAddTime, getBooleanExtra(CAN_TAKE_BREAK, false))
    }

    internal companion object {
        fun pauseIntent(context: Context, packageName: String): Intent = Intent(context, BlockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(PAUSE, packageName)

        fun intent(context: Context, app: BlockedApp): Intent = Intent(context, BlockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(PACKAGE, app.packageName)
            .putExtra(REASON, app.block.reason.name)
            .putExtra(UNTIL, app.block.until.toEpochMilli())
            .putExtra(NEXT_OPEN, app.block.nextOpen?.toEpochMilli() ?: NONE)
            .putExtra(CAN_ADD_TIME, app.canAddTime)
            .putExtra(CAN_TAKE_BREAK, app.canTakeBreak)
    }
}
