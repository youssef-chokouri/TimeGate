package com.timegate.data

import com.timegate.data.db.AppRuleEntity
import com.timegate.data.db.DailyUsageEntity
import com.timegate.data.db.FocusAppEntity
import com.timegate.data.db.FocusScheduleEntity
import com.timegate.data.db.GateEntity
import com.timegate.data.db.MonitoredAppEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.mode.Window
import com.timegate.engine.model.daysFromMask
import com.timegate.engine.model.toMask
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.flow.first

private const val HEADER = "timegate-backup 1"

// The last line, so a cut-off file is noticed.
private const val END = "end"
private const val SHARED_LIST = 0L

/**
 * Backup as text: rules, focus apps and schedules, bedtime and the other preferences, and daily totals.
 * Not the PIN, strict mode, manual focus or a running break: restoring must not change protection.
 * Encryption is the caller's job.
 */
class BackupRepository(private val database: TimeGateDatabase, private val settings: SettingsStore) {
    suspend fun export(): String = buildList {
        add(listOf(HEADER))
        database.ruleDao().allRules().forEach {
            val label = database.ruleDao().label(it.rule.packageName) ?: it.rule.packageName
            add(listOf("rule", it.rule.packageName, cleanName(label), it.toModel().encode()))
        }
        database.focusDao().focusApps().first().forEach { add(listOf("focusapp", it.packageName)) }
        database.focusDao().schedules().first().forEach {
            add(listOf("focus", it.startMin, it.endMin, it.daysMask))
        }
        database.usageDao().daily("0000-00-00", "9999-99-99").first().forEach {
            add(
                listOf(
                    "daily",
                    it.date,
                    it.packageName,
                    it.totalMs,
                    it.countedMs,
                    it.gateMs,
                    it.launches,
                    it.notifications
                )
            )
        }
        val current = settings.settings.first()
        current.groups.forEach { group ->
            add(listOf("group", group.limit?.toMinutes() ?: "", group.apps.joinToString(","), cleanName(group.name)))
        }
        val bedtime = current.bedtime?.let { "${it.startMin},${it.endMin},${it.days.toMask()}" }.orEmpty()
        add(
            listOf(
                "settings",
                bedtime,
                current.bedtimeDnd,
                current.bedtimeGrayscale,
                current.retentionDays,
                current.ongoingNotification,
                current.weeklyReport,
                current.pauseApps.joinToString(","),
                // Where the single group of older versions was; groups now have their own rows.
                "",
                "",
                current.instaMessagesOnly,
                current.ytShortsOnly
            )
        )
        add(listOf(END))
    }.joinToString("\n") { it.joinToString("\t") }

    /**
     * Replaces rules, focus setup and preferences with the backup's and adds its daily totals.
     * Returns false, changing nothing, if [text] is not a readable backup. Waiting strict-mode changes
     * are not part of a backup.
     */
    suspend fun import(text: String): Boolean {
        val backup = parse(text) ?: return false
        database.ruleDao().replaceAll(backup.rules)
        database.focusDao().replaceSchedules(backup.schedules)
        database.focusDao().replaceFocusApps(SHARED_LIST, backup.focusApps)
        database.usageDao().upsertDaily(backup.daily)
        settings.update(backup.preferences)
        return true
    }
}

private class Backup(
    val rules: List<RuleRows>,
    val focusApps: List<FocusAppEntity>,
    val schedules: List<FocusScheduleEntity>,
    val daily: List<DailyUsageEntity>,
    val preferences: (Settings) -> Settings
)

/** Everything is read before anything is written. Null if a line cannot be understood. */
private fun parse(text: String): Backup? = try {
    val lines = text.split('\n').map { it.split('\t') }
    require(lines.first() == listOf(HEADER) && lines.last() == listOf(END))
    val body = lines.drop(1).dropLast(1).groupBy { it.first() }
    require(body.keys.all { it in setOf("rule", "focusapp", "focus", "daily", "settings", "group") })
    fun rows(kind: String) = body[kind].orEmpty().map { it.drop(1) }
    Backup(
        rules = rows("rule").map(::ruleRows),
        focusApps = rows("focusapp").map { FocusAppEntity(SHARED_LIST, it.single()) },
        schedules = rows("focus").map { (start, end, days) ->
            FocusScheduleEntity(
                name = "",
                daysMask = days.toInt(),
                startMin = start.toInt(),
                endMin = end.toInt(),
                enabled = true
            )
        },
        daily = rows("daily").map(::dailyRow),
        preferences = preferences(rows("settings").single(), body["group"]?.map { it.drop(1) })
    )
} catch (ignored: IllegalArgumentException) {
    null
} catch (ignored: IndexOutOfBoundsException) {
    null
} catch (ignored: NoSuchElementException) {
    null
} catch (ignored: DateTimeParseException) {
    null
}

private typealias RuleRows = Triple<MonitoredAppEntity, AppRuleEntity, List<GateEntity>>

private fun ruleRows(fields: List<String>): RuleRows {
    val (packageName, label, encoded) = fields
    val rule = decodeRule(packageName, encoded)
    return Triple(
        MonitoredAppEntity(packageName, label, isMonitored = true, addedAt = 0),
        rule.toEntity(0, 0),
        rule.gateEntities()
    )
}

@Suppress("DestructuringDeclarationWithTooManyEntries")
private fun dailyRow(fields: List<String>): DailyUsageEntity {
    val (date, packageName) = fields
    val numbers = fields.drop(2).map(String::toLong)
    val (total, counted, gate, launches, notifications) = numbers
    return DailyUsageEntity(
        date = LocalDate.parse(date).toString(),
        packageName = packageName,
        totalMs = total,
        countedMs = counted,
        gateMs = gate,
        launches = launches.toInt(),
        notifications = notifications.toInt()
    )
}

// The settings row before the group limit and the pause list were added.
private const val OLD_FIELDS = 6
private const val GROUP_FIELDS = 3

/**
 * Older backups have no such fields: what is set now stays. [groupRows] are the named groups; without them the
 * settings row may hold the single unnamed group of older versions.
 */
private fun groupAndPause(fields: List<String>, groupRows: List<List<String>>?): (Settings) -> Settings {
    if (fields.isEmpty()) return { it }
    val (pause, group, minutes) = fields
    val legacy = names(group).takeIf { it.isNotEmpty() }?.let { listOf(AppGroup("", it, minutesOf(minutes))) }
    val groups = groupRows?.map { (limit, apps, name) -> AppGroup(name, names(apps), minutesOf(limit)) }
    val messagesOnly = fields.getOrNull(GROUP_FIELDS)?.toBooleanStrict()
    val shortsOnly = fields.getOrNull(GROUP_FIELDS + 1)?.toBooleanStrict()
    return {
        it.copy(
            pauseApps = names(pause),
            groups = groups ?: legacy.orEmpty(),
            instaMessagesOnly = messagesOnly ?: it.instaMessagesOnly,
            ytShortsOnly = shortsOnly ?: it.ytShortsOnly
        )
    }
}

private fun minutesOf(field: String): Duration? = field.takeIf { it.isNotEmpty() }?.toLong()?.let(Duration::ofMinutes)

private fun names(field: String): Set<String> = field.split(',').filter { it.isNotEmpty() }.toSet()

@Suppress("DestructuringDeclarationWithTooManyEntries")
private fun preferences(fields: List<String>, groupRows: List<List<String>>?): (Settings) -> Settings {
    val bedtime = fields[0].takeIf { it.isNotEmpty() }?.split(',')?.map(String::toInt)
    val window = bedtime?.let { (start, end, days) -> Window(start, end, daysFromMask(days)) }
    val (dnd, grayscale, days, ongoing, weekly) = fields.drop(1)
    val retention = days.toInt()
    val extras = groupAndPause(fields.drop(OLD_FIELDS), groupRows)
    return {
        extras(it).copy(
            bedtime = window,
            bedtimeDnd = dnd.toBooleanStrict(),
            bedtimeGrayscale = grayscale.toBooleanStrict(),
            retentionDays = retention,
            ongoingNotification = ongoing.toBooleanStrict(),
            weeklyReport = weekly.toBooleanStrict()
        )
    }
}
