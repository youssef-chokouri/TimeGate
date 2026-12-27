package com.timegate.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.data.db.TimeGateDatabase_Impl
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import java.nio.file.Path
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import org.junit.jupiter.api.io.TempDir

private const val FROM = "2026-06-01"
private const val TO = "2026-06-30"
private const val TAB_LABEL = "Chess\tnight\nlast line"
private val BACKUP_FOCUS = Window(23 * 60, 7 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
private val OLD_FOCUS = Window(13 * 60, 14 * 60)
private val BACKUP_BEDTIME = Window(22 * 60, 7 * 60)

private val BACKUP_RULE = AppRule(
    PKG,
    mins(60),
    mins(45),
    mins(2),
    listOf(
        Gate(0, GateType.OPEN, 19 * 60, 20 * 60, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)),
        Gate(0, GateType.CLOSED, 22 * 60, 7 * 60)
    ),
    extraTimeEnabled = false
)

private val BACKUP_DAILY = DailyUsageEntity("2026-06-14", PKG, 3_600_000, 2_400_000, 1_200_000, 2, 1)
private val OWN_DAILY = DailyUsageEntity("2026-06-01", OTHER_PKG, 60_000, 60_000, 0, 1, 0)

private data class Snapshot(
    val rules: List<StoredRule>,
    val windows: List<Window>,
    val apps: Set<String>,
    val settings: Settings,
    val daily: List<DailyUsageEntity>
)

class BackupRepositoryTest : DatabaseTest() {
    @TempDir
    lateinit var dir: Path

    /** The database sets gate ids, so they are cleared, and gates sorted, before comparing. */
    private fun AppRule.withoutIds() = copy(gates = gates.map { it.copy(id = 0) }.sortedBy { it.startMin })

    private fun store(name: String) = SettingsStore(
        PreferenceDataStoreFactory.create(produceFile = { dir.resolve(name).toFile() })
    )

    /** A second, empty database: the "fresh" device the backup is restored onto. */
    private fun freshDatabase(): TimeGateDatabase = Room.inMemoryDatabaseBuilder<TimeGateDatabase> {
        TimeGateDatabase_Impl()
    }
        .setDriver(BundledSQLiteDriver())
        .build()

    private suspend fun seedSource(settings: SettingsStore) {
        RuleRepository(db).save(TAB_LABEL, BACKUP_RULE, strict = false, now = local(DAY, 9), zone = PARIS)
        FocusRepository(db).add(BACKUP_FOCUS)
        FocusRepository(db).setApps(setOf(PKG, OTHER_PKG))
        db.usageDao().upsertDaily(listOf(BACKUP_DAILY))
        settings.update {
            Settings(
                strictOn = true,
                strictOffAt = local(DAY.plusDays(1), 7),
                pinHash = "source-pin-hash",
                deviceUnlock = true,
                focusOn = true,
                breakUntil = local(DAY, 15),
                bedtime = BACKUP_BEDTIME,
                bedtimeDnd = true,
                bedtimeGrayscale = true,
                retentionDays = 365,
                ongoingNotification = true,
                weeklyReport = false,
                reportShownAt = local(DAY, 9),
                prunedAt = local(DAY, 3)
            )
        }
    }

    private suspend fun snapshot(database: TimeGateDatabase, settings: SettingsStore) = Snapshot(
        rules = RuleRepository(database).rules().first(),
        windows = FocusRepository(database).schedules().first().map { it.window },
        apps = FocusRepository(database).apps().first(),
        settings = settings.settings.first(),
        daily = database.usageDao().daily(FROM, TO).first()
    )

    @Test
    fun `a backup restored into a fresh database brings back rules with gates and labels with tabs and newlines`() =
        blocking {
            val sourceSettings = store("source.preferences_pb")
            seedSource(sourceSettings)
            val text = BackupRepository(db, sourceSettings).export()

            val target = freshDatabase()
            try {
                assertTrue(BackupRepository(target, store("target.preferences_pb")).import(text))

                val restored = RuleRepository(target).rule(PKG)
                assertEquals(TAB_LABEL.replace(Regex("[\t\n\r]"), " "), restored?.label)
                assertEquals(
                    BACKUP_RULE.withoutIds(),
                    restored?.rule?.withoutIds()
                )
            } finally {
                target.close()
            }
        }

    @Test
    fun `focus apps, focus schedules, daily rows and preferences are restored`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        val text = BackupRepository(db, sourceSettings).export()

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            assertTrue(BackupRepository(target, targetSettings).import(text))

            assertEquals(listOf(BACKUP_FOCUS), FocusRepository(target).schedules().first().map { it.window })
            assertEquals(setOf(PKG, OTHER_PKG), FocusRepository(target).apps().first())
            assertEquals(listOf(BACKUP_DAILY), target.usageDao().daily(FROM, TO).first())

            val restored = targetSettings.settings.first()
            assertEquals(BACKUP_BEDTIME, restored.bedtime)
            assertTrue(restored.bedtimeDnd)
            assertTrue(restored.bedtimeGrayscale)
            assertEquals(365, restored.retentionDays)
            assertTrue(restored.ongoingNotification)
            assertFalse(restored.weeklyReport)
        } finally {
            target.close()
        }
    }

    @Test
    fun `the backup leaves out the PIN, strict mode, focus, break and report state, so the target keeps its own`() =
        blocking {
            val sourceSettings = store("source.preferences_pb")
            seedSource(sourceSettings)
            val text = BackupRepository(db, sourceSettings).export()
            assertFalse(text.contains("source-pin-hash"))

            val target = freshDatabase()
            val targetSettings = store("target.preferences_pb")
            val own = Settings(
                strictOn = true,
                strictOffAt = local(DAY.plusDays(1), 8),
                pinHash = "target-pin-hash",
                focusOn = false,
                breakUntil = local(DAY, 16),
                bedtime = Window(60, 120),
                retentionDays = 30,
                reportShownAt = local(DAY, 10),
                prunedAt = local(DAY, 11)
            )
            targetSettings.update { own }
            try {
                assertTrue(BackupRepository(target, targetSettings).import(text))

                assertEquals(
                    own.copy(
                        bedtime = BACKUP_BEDTIME,
                        bedtimeDnd = true,
                        bedtimeGrayscale = true,
                        retentionDays = 365,
                        ongoingNotification = true,
                        weeklyReport = false
                    ),
                    targetSettings.settings.first()
                )
            } finally {
                target.close()
            }
        }

    @Test
    fun `import replaces the rules and focus setup, and adds daily rows without removing others`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        val text = BackupRepository(db, sourceSettings).export()

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            RuleRepository(target).save("Other", BACKUP_RULE.copy(packageName = OTHER_PKG), false, local(DAY, 9), PARIS)
            FocusRepository(target).add(OLD_FOCUS)
            FocusRepository(target).setApps(setOf(OTHER_PKG))
            target.usageDao().upsertDaily(listOf(OWN_DAILY))

            assertTrue(BackupRepository(target, targetSettings).import(text))

            assertNull(RuleRepository(target).rule(OTHER_PKG))
            assertEquals(listOf(PKG), RuleRepository(target).rules().first().map { it.rule.packageName })
            assertEquals(listOf(BACKUP_FOCUS), FocusRepository(target).schedules().first().map { it.window })
            assertEquals(setOf(PKG, OTHER_PKG), FocusRepository(target).apps().first())
            assertEquals(listOf(OWN_DAILY, BACKUP_DAILY), target.usageDao().daily(FROM, TO).first())
        } finally {
            target.close()
        }
    }

    @Test
    fun `import of garbage, empty or truncated text returns false and changes nothing`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        val text = BackupRepository(db, sourceSettings).export()

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            RuleRepository(target).save("Other", BACKUP_RULE.copy(packageName = OTHER_PKG), false, local(DAY, 9), PARIS)
            FocusRepository(target).add(OLD_FOCUS)
            FocusRepository(target).setApps(setOf(OTHER_PKG))
            target.usageDao().upsertDaily(listOf(OWN_DAILY))
            targetSettings.update { Settings(bedtime = Window(60, 120), pinHash = "target-pin-hash") }
            val backup = BackupRepository(target, targetSettings)
            val before = snapshot(target, targetSettings)

            listOf(
                "",
                "   ",
                "not a backup",
                text.take(text.length / 2),
                text.take(text.length * 3 / 4)
            ).forEach { bad ->
                assertFalse(backup.import(bad), "input length ${bad.length}")
                assertEquals(before, snapshot(target, targetSettings), "input length ${bad.length}")
            }
        } finally {
            target.close()
        }
    }

    @Test
    fun `C9 pause apps and named groups with their limits survive a backup`() = blocking {
        val groups = listOf(AppGroup("Social\tmedia", setOf(PKG, OTHER_PKG), mins(90)), AppGroup("Work", setOf("w")))
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        sourceSettings.update { it.copy(pauseApps = setOf(PKG), groups = groups) }
        val text = BackupRepository(db, sourceSettings).export()

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            assertTrue(BackupRepository(target, targetSettings).import(text))

            val restored = targetSettings.settings.first()
            assertEquals(setOf(PKG), restored.pauseApps)
            assertEquals(listOf(groups[0].copy(name = "Social media"), groups[1]), restored.groups)
        } finally {
            target.close()
        }
    }

    @Test
    fun `C9 a backup written before the group settings imports and leaves those three settings alone`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        // The old settings row has 6 values after its name. Cut the new export back to that shape.
        val oldText = BackupRepository(db, sourceSettings).export().split('\n').joinToString("\n") { line ->
            if (line.startsWith("settings\t")) line.split('\t').take(OLD_SETTINGS_FIELDS).joinToString("\t") else line
        }

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        targetSettings.update {
            Settings(pauseApps = setOf(OTHER_PKG), groups = listOf(AppGroup("Kept", setOf(OTHER_PKG), mins(30))))
        }
        try {
            assertTrue(BackupRepository(target, targetSettings).import(oldText))

            val restored = targetSettings.settings.first()
            assertEquals(setOf(OTHER_PKG), restored.pauseApps)
            assertEquals(listOf(AppGroup("Kept", setOf(OTHER_PKG), mins(30))), restored.groups)
            assertEquals(BACKUP_BEDTIME, restored.bedtime)
            assertEquals(365, restored.retentionDays)
            assertTrue(restored.ongoingNotification)
            assertFalse(restored.weeklyReport)
        } finally {
            target.close()
        }
    }

    @Test
    fun `C9 a backup from the single-group version restores its group as one unnamed group`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        // That version wrote the group's apps and minutes in the settings row and had no group rows.
        val oldText = BackupRepository(db, sourceSettings).export().split('\n').joinToString("\n") { line ->
            if (!line.startsWith("settings\t")) return@joinToString line
            val fields = line.split('\t').toMutableList()
            fields[OLD_SETTINGS_FIELDS + 1] = "$PKG,$OTHER_PKG"
            fields[OLD_SETTINGS_FIELDS + 2] = "45"
            fields.joinToString("\t")
        }

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            assertTrue(BackupRepository(target, targetSettings).import(oldText))
            assertEquals(listOf(AppGroup("", setOf(PKG, OTHER_PKG), mins(45))), targetSettings.settings.first().groups)
        } finally {
            target.close()
        }
    }

    @Test
    fun `instaMessagesOnly and ytShortsOnly set to true survive an export and import into a fresh store`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        sourceSettings.update { it.copy(instaMessagesOnly = true, ytShortsOnly = true) }
        val text = BackupRepository(db, sourceSettings).export()

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        try {
            assertTrue(BackupRepository(target, targetSettings).import(text))

            assertTrue(targetSettings.settings.first().instaMessagesOnly)
            assertTrue(targetSettings.settings.first().ytShortsOnly)
        } finally {
            target.close()
        }
    }

    @Test
    fun `a settings line without the two trailing switch fields keeps the target's own values`() = blocking {
        val sourceSettings = store("source.preferences_pb")
        seedSource(sourceSettings)
        // Strip the last tab field of the settings row, as an older backup has no such field.
        val text = BackupRepository(db, sourceSettings).export().split('\n').joinToString("\n") { line ->
            if (line.startsWith("settings\t")) line.split('\t').dropLast(2).joinToString("\t") else line
        }

        val target = freshDatabase()
        val targetSettings = store("target.preferences_pb")
        targetSettings.update { Settings(instaMessagesOnly = true, ytShortsOnly = true) }
        try {
            assertTrue(BackupRepository(target, targetSettings).import(text))

            assertTrue(targetSettings.settings.first().instaMessagesOnly)
            assertTrue(targetSettings.settings.first().ytShortsOnly)
        } finally {
            target.close()
        }
    }
}

/** Name of the settings row plus its six old values. */
private const val OLD_SETTINGS_FIELDS = 7
