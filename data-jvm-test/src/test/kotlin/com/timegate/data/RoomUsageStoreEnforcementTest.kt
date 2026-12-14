package com.timegate.data

import com.timegate.engine.enforce.EnforcementAction
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RoomUsageStoreEnforcementTest : DatabaseTest() {
    private val store: RoomUsageStore get() = RoomUsageStore(db) { PARIS }

    private data class LogRow(val packageName: String, val at: Long, val action: String, val extraMs: Long?)

    private suspend fun logRows(): List<LogRow> = db.useConnection(isReadOnly = true) { connection ->
        connection.usePrepared(
            "SELECT package_name, at, action, extra_ms FROM enforcement_log ORDER BY id"
        ) { statement ->
            buildList {
                while (statement.step()) {
                    add(
                        LogRow(
                            packageName = statement.getText(0),
                            at = statement.getLong(1),
                            action = statement.getText(2),
                            extraMs = if (statement.isNull(3)) null else statement.getLong(3)
                        )
                    )
                }
            }
        }
    }

    @Test
    fun `log writes the enum name as action and the extra time in ms, NULL when there is none`() = blocking {
        store.log(PKG, local(DAY, 10), EnforcementAction.EXTEND, mins(5))
        store.log(PKG, local(DAY, 11), EnforcementAction.BLOCK, null)
        assertEquals(
            listOf(
                LogRow(PKG, ms(local(DAY, 10)), "EXTEND", mins(5).toMillis()),
                LogRow(PKG, ms(local(DAY, 11)), "BLOCK", null)
            ),
            logRows()
        )
    }

    @Test
    fun `Q34 extraTime sums the EXTEND minutes of the package in the half-open window`() = blocking {
        val from = local(DAY, 0)
        val to = local(NEXT_DAY, 0)
        store.log(PKG, from, EnforcementAction.EXTEND, mins(5)) // included: at from
        store.log(PKG, local(DAY, 12), EnforcementAction.EXTEND, mins(10)) // included
        store.log(PKG, to.minusMillis(1), EnforcementAction.EXTEND, mins(1)) // included: last millisecond
        store.log(PKG, to, EnforcementAction.EXTEND, mins(1)) // excluded: at to
        store.log(PKG, from.minusMillis(1), EnforcementAction.EXTEND, mins(1)) // excluded: before from
        store.log(OTHER_PKG, local(DAY, 12), EnforcementAction.EXTEND, mins(10)) // excluded: other app
        store.log(PKG, local(DAY, 13), EnforcementAction.BLOCK, mins(7)) // excluded: not EXTEND
        assertEquals(mins(16), store.extraTime(PKG, from, to))
    }

    @Test
    fun `Q34 extraTime is zero when nothing was granted`() = blocking {
        store.log(PKG, local(DAY, 10), EnforcementAction.BLOCK, null)
        assertEquals(Duration.ZERO, store.extraTime(PKG, local(DAY, 0), local(NEXT_DAY, 0)))
    }

    @Test
    fun `Q34 lastExtraTimeAt is the latest EXTEND of the package, and null when there is none`() = blocking {
        assertNull(store.lastExtraTimeAt(PKG))
        store.log(PKG, local(DAY, 10), EnforcementAction.EXTEND, mins(5))
        store.log(PKG, local(DAY, 14).plusMillis(123), EnforcementAction.EXTEND, mins(1))
        store.log(PKG, local(DAY, 18), EnforcementAction.BLOCK, null) // later, but not EXTEND
        store.log(OTHER_PKG, local(DAY, 19), EnforcementAction.EXTEND, mins(1)) // later, but other app
        assertEquals(local(DAY, 14).plusMillis(123), store.lastExtraTimeAt(PKG))
    }

    @Test
    fun `rules maps extra_time_enabled to AppRule extraTimeEnabled for each rule`() = blocking {
        db.ruleDao().saveRule(
            monitoredApp(PKG),
            appRule(PKG, dailyLimitMs = null, enabled = true).copy(extraTimeEnabled = true),
            emptyList()
        )
        db.ruleDao().saveRule(
            monitoredApp(OTHER_PKG),
            appRule(OTHER_PKG, dailyLimitMs = null, enabled = true).copy(extraTimeEnabled = false),
            emptyList()
        )
        assertEquals(
            mapOf(PKG to true, OTHER_PKG to false),
            store.rules().associate { it.packageName to it.extraTimeEnabled }
        )
    }
}
