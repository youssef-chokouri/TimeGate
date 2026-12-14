package com.timegate.data

import com.timegate.data.db.FocusAppEntity
import com.timegate.data.db.FocusScheduleEntity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first

class RuleDaoTest : DatabaseTest() {
    @Test
    fun `saveRule inserts, then updating with the existing id keeps one rule and replaces its gates`() = blocking {
        val rules = db.ruleDao()
        val id = rules.saveRule(
            monitoredApp(PKG),
            appRule(PKG, dailyLimitMs = mins(60).toMillis(), enabled = true),
            listOf(
                gate("OPEN", 1140, 1200, 0b1111111),
                gate("CLOSED", 1320, 420, 0b1111111)
            )
        )
        assertEquals(true, id > 0)

        val updatedId = rules.saveRule(
            monitoredApp(PKG),
            appRule(PKG, dailyLimitMs = mins(120).toMillis(), enabled = true).copy(id = id),
            listOf(gate("OPEN", 600, 660, 0b0000001))
        )

        assertEquals(id, updatedId)
        val saved = rules.rule(PKG)!!
        assertEquals(mins(120).toMillis(), saved.rule.dailyLimitMs)
        assertEquals(listOf(600), saved.gates.map { it.startMin })
        assertEquals(1, saved.gates.size)
    }

    @Test
    fun `deleteApp removes the rule and its gates`() = blocking {
        val rules = db.ruleDao()
        rules.saveRule(
            monitoredApp(PKG),
            appRule(PKG, dailyLimitMs = mins(60).toMillis(), enabled = true),
            listOf(gate("OPEN", 1140, 1200, 0b1111111), gate("CLOSED", 1320, 420, 0b1111111))
        )
        rules.deleteApp(PKG)

        assertNull(rules.rule(PKG))
        assertEquals(0L, scalarLong("SELECT COUNT(*) FROM gate"))
        assertEquals(0L, scalarLong("SELECT COUNT(*) FROM app_rule"))
    }
}

class FocusDaoTest : DatabaseTest() {
    @Test
    fun `deleteFocusApps removes only the apps of that schedule`() = blocking {
        val focus = db.focusDao()
        val scheduleId = focus.upsertSchedule(
            FocusScheduleEntity(name = "Work", daysMask = 0b0011111, startMin = 540, endMin = 1020, enabled = true)
        )
        focus.upsertFocusApps(
            listOf(
                FocusAppEntity(scheduleId = scheduleId, packageName = PKG),
                FocusAppEntity(scheduleId = 0, packageName = OTHER_PKG)
            )
        )
        focus.deleteFocusApps(scheduleId)

        assertEquals(listOf(FocusAppEntity(scheduleId = 0, packageName = OTHER_PKG)), focus.focusApps().first())
    }
}
