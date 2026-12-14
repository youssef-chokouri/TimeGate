package com.timegate.data

import com.timegate.engine.mode.Window
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first

private val NIGHT = Window(23 * 60, 7 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
private val AFTERNOON = Window(13 * 60, 14 * 60)

class FocusRepositoryTest : DatabaseTest() {
    private val repo: FocusRepository get() = FocusRepository(db)

    @Test
    fun `a schedule comes back with its days and its overnight times`() = blocking {
        repo.add(NIGHT)
        assertEquals(listOf(NIGHT), repo.schedules().first().map { it.window })
    }

    @Test
    fun `delete removes only the chosen schedule`() = blocking {
        repo.add(NIGHT)
        repo.add(AFTERNOON)
        val nightId = repo.schedules().first().single { it.window == NIGHT }.id

        repo.delete(nightId)

        assertEquals(listOf(AFTERNOON), repo.schedules().first().map { it.window })
    }

    @Test
    fun `setApps replaces the whole set of focus apps`() = blocking {
        assertEquals(emptySet(), repo.apps().first())

        repo.setApps(setOf(PKG, OTHER_PKG))
        assertEquals(setOf(PKG, OTHER_PKG), repo.apps().first())

        repo.setApps(setOf(OTHER_PKG))
        assertEquals(setOf(OTHER_PKG), repo.apps().first())

        repo.setApps(emptySet())
        assertEquals(emptySet(), repo.apps().first())
    }
}
