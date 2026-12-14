package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.timegate.engine.mode.Window
import java.nio.file.Path
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir

// Create one store per test: two DataStores on the same file would clash.
class SettingsModesTest {
    @TempDir
    lateinit var dir: Path

    private fun newStore(): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(produceFile = {
            dir.resolve("settings.preferences_pb").toFile()
        })
    )

    @Test
    fun `settings are all off or null by default`() = runBlocking {
        assertEquals(Settings(), newStore().settings.first())
    }

    @Test
    fun `update saves every settings field and reads it back`() = runBlocking {
        val store = newStore()
        val full = Settings(
            strictOn = true,
            strictOffAt = local(NEXT_DAY, 7),
            pinHash = "stored-hash-text",
            deviceUnlock = true,
            focusOn = true,
            breakUntil = local(DAY, 15),
            bedtime = Window(23 * 60, 7 * 60, setOf(DayOfWeek.MONDAY)),
            bedtimeDnd = true,
            bedtimeGrayscale = true
        )
        store.update { full }
        assertEquals(full, store.settings.first())
    }

    @Test
    fun `update with null clears the values that were set before`() = runBlocking {
        val store = newStore()
        store.update {
            Settings(
                strictOn = true,
                strictOffAt = local(NEXT_DAY, 7),
                pinHash = "stored-hash-text",
                breakUntil = local(DAY, 15),
                bedtime = Window(23 * 60, 7 * 60)
            )
        }
        store.update { it.copy(strictOffAt = null, pinHash = null, breakUntil = null, bedtime = null) }
        assertEquals(Settings(strictOn = true), store.settings.first())
    }

    @Test
    fun `strictAt is off when strict is off, whatever the end time`() {
        assertFalse(Settings(strictOn = false, strictOffAt = local(NEXT_DAY, 7)).strictAt(local(DAY, 10)))
    }

    @Test
    fun `strictAt is on with no end time, and ends exactly at strictOffAt`() {
        assertTrue(Settings(strictOn = true).strictAt(local(DAY, 10)))
        val end = local(NEXT_DAY, 7)
        val settings = Settings(strictOn = true, strictOffAt = end)
        assertTrue(settings.strictAt(end.minusMillis(1)))
        assertFalse(settings.strictAt(end))
        assertFalse(settings.strictAt(end.plusMillis(1)))
    }

    @Test
    fun `report and retention settings have their defaults`() = runBlocking {
        val settings = newStore().settings.first()
        assertEquals(90, settings.retentionDays)
        assertFalse(settings.ongoingNotification)
        assertTrue(settings.weeklyReport)
        assertNull(settings.reportShownAt)
        assertNull(settings.prunedAt)
    }

    @Test
    fun `report and retention settings round trip through update, and null clears the two times`() = runBlocking {
        val store = newStore()
        val changed = Settings(
            retentionDays = 365,
            ongoingNotification = true,
            weeklyReport = false,
            reportShownAt = local(DAY, 9),
            prunedAt = local(NEXT_DAY, 3)
        )
        store.update { changed }
        assertEquals(changed, store.settings.first())

        store.update { it.copy(reportShownAt = null, prunedAt = null) }
        assertEquals(changed.copy(reportShownAt = null, prunedAt = null), store.settings.first())
    }
}
