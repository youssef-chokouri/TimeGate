package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.timegate.engine.enforce.INSTAGRAM
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.model.GroupLimit
import java.nio.file.Path
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class EnforcementDataTest : DatabaseTest() {
    @TempDir
    lateinit var dir: Path

    // One store per test: two DataStores on the same file would clash.
    private fun newSettings(): SettingsStore = SettingsStore(
        PreferenceDataStoreFactory.create(produceFile = {
            dir.resolve("settings.preferences_pb").toFile()
        })
    )

    private fun enforcementData(settings: SettingsStore, now: Instant) =
        EnforcementData(RoomUsageStore(db) { PARIS }, FocusRepository(db), settings, Clock.fixed(now, PARIS))

    @Test
    fun `modes combine the settings with the focus tables`() = blocking {
        val settings = newSettings()
        settings.update {
            Settings(focusOn = true, breakUntil = local(DAY, 15), bedtime = Window(23 * 60, 7 * 60))
        }
        val focus = FocusRepository(db)
        focus.setApps(setOf(PKG))
        focus.add(Window(9 * 60, 12 * 60, setOf(DayOfWeek.MONDAY)))

        assertEquals(
            Modes(
                strict = false,
                focusApps = setOf(PKG),
                focusOn = true,
                focusWindows = listOf(Window(9 * 60, 12 * 60, setOf(DayOfWeek.MONDAY))),
                breakUntil = local(DAY, 15),
                bedtime = Window(23 * 60, 7 * 60)
            ),
            EnforcementData(RoomUsageStore(db) { PARIS }, focus, settings, Clock.fixed(local(DAY, 10), PARIS)).modes()
        )
    }

    @Test
    fun `C8 modes carry the group limit and the pause apps from the settings`() = blocking {
        val settings = newSettings()
        settings.update {
            Settings(
                groups = listOf(AppGroup("Social", setOf(PKG, OTHER_PKG), mins(60)), AppGroup("No limit", setOf("x"))),
                pauseApps = setOf(PKG)
            )
        }
        val modes = enforcementData(settings, local(DAY, 10)).modes()

        assertEquals(listOf(GroupLimit(setOf(PKG, OTHER_PKG), mins(60))), modes.groups)
        assertEquals(setOf(PKG), modes.pauseApps)
    }

    @Test
    fun `count only Shorts makes YouTube keep its other screens when a limit is used up`() = blocking {
        val settings = newSettings()
        settings.update { Settings(instaMessagesOnly = true, ytShortsOnly = true) }

        assertEquals(setOf(INSTAGRAM, YOUTUBE), enforcementData(settings, local(DAY, 10)).modes().messagesOnly)
    }

    @Test
    fun `strict is judged at the clock instant against strictOffAt`() = blocking {
        val settings = newSettings()
        settings.update { Settings(strictOn = true, strictOffAt = local(NEXT_DAY, 7)) }

        assertTrue(enforcementData(settings, local(DAY, 10)).modes().strict)
        assertFalse(enforcementData(settings, local(NEXT_DAY, 7)).modes().strict)
    }

    @Test
    fun `homeZone is set only in strict mode, with automatic zone off and a valid zone id`() = blocking {
        val settings = newSettings()
        var autoZone = false
        val data = EnforcementData(
            RoomUsageStore(db) { PARIS },
            FocusRepository(db),
            settings,
            Clock.fixed(local(DAY, 10), PARIS)
        ) { autoZone }
        val cases = listOf(
            HomeZoneRow(strictOn = true, homeZone = "Europe/Paris", autoZone = false, expected = PARIS),
            HomeZoneRow(strictOn = true, homeZone = "Europe/Paris", autoZone = true, expected = null),
            HomeZoneRow(strictOn = false, homeZone = "Europe/Paris", autoZone = false, expected = null),
            HomeZoneRow(strictOn = true, homeZone = "Not/AZone", autoZone = false, expected = null),
            HomeZoneRow(strictOn = true, homeZone = null, autoZone = false, expected = null)
        )

        cases.forEach { row ->
            settings.update { Settings(strictOn = row.strictOn, homeZone = row.homeZone) }
            autoZone = row.autoZone
            assertEquals(row.expected, data.modes().homeZone, row.toString())
        }
    }
}

private data class HomeZoneRow(
    val strictOn: Boolean,
    val homeZone: String?,
    val autoZone: Boolean,
    val expected: ZoneId?
)
