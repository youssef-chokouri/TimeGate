package com.timegate.data

import com.timegate.data.db.FocusAppEntity
import com.timegate.data.db.FocusScheduleEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.mode.Window
import com.timegate.engine.model.daysFromMask
import com.timegate.engine.model.toMask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val SHARED_LIST = 0L

data class FocusSchedule(val id: Long, val window: Window)

/** Focus schedules and the one list of apps that focus mode pauses. */
class FocusRepository(private val database: TimeGateDatabase) {
    private val dao = database.focusDao()

    fun schedules(): Flow<List<FocusSchedule>> = dao.schedules().map { rows ->
        rows.map { FocusSchedule(it.id, Window(it.startMin, it.endMin, daysFromMask(it.daysMask))) }
    }

    fun apps(): Flow<Set<String>> = dao.focusApps().map { rows ->
        rows.filter { it.scheduleId == SHARED_LIST }.map { it.packageName }.toSet()
    }

    suspend fun add(window: Window) {
        dao.upsertSchedule(
            FocusScheduleEntity(
                name = "",
                daysMask = window.days.toMask(),
                startMin = window.startMin,
                endMin = window.endMin,
                enabled = true
            )
        )
    }

    suspend fun delete(id: Long) = dao.deleteSchedule(id)

    suspend fun setApps(packageNames: Set<String>) {
        dao.replaceFocusApps(SHARED_LIST, packageNames.map { FocusAppEntity(SHARED_LIST, it) })
    }
}
