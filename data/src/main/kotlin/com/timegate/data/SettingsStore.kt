package com.timegate.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.timegate.engine.mode.Window
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.daysFromMask
import com.timegate.engine.model.toMask
import com.timegate.engine.report.DEFAULT_RETENTION_DAYS
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Strict mode stays on until [strictOffAt], so that switching it off also waits for the next day.
 * [bedtimeDnd] and [bedtimeGrayscale] are the extra effects of [bedtime].
 */
data class Settings(
    val strictOn: Boolean = false,
    val strictOffAt: Instant? = null,
    val pinHash: String? = null,
    val deviceUnlock: Boolean = false,
    val focusOn: Boolean = false,
    /** Timed focus ends here; [focusFrom] is when it started, for the countdown ring. */
    val focusUntil: Instant? = null,
    val focusFrom: Instant? = null,
    val breakUntil: Instant? = null,
    val bedtime: Window? = null,
    val bedtimeDnd: Boolean = false,
    val bedtimeGrayscale: Boolean = false,
    val retentionDays: Int = DEFAULT_RETENTION_DAYS,
    val ongoingNotification: Boolean = false,
    val weeklyReport: Boolean = true,
    val reportShownAt: Instant? = null,
    val prunedAt: Instant? = null,
    /** The time zone id when strict mode was switched on. */
    val homeZone: String? = null,
    val pauseApps: Set<String> = emptySet(),
    val groupApps: Set<String> = emptySet(),
    val groupLimit: Duration? = null,
    /** Instagram: only direct messages can be used. */
    val instaMessagesOnly: Boolean = false
) {
    /** Null until there are apps and a limit. */
    fun group(): GroupLimit? = groupLimit?.takeIf { groupApps.isNotEmpty() }?.let { GroupLimit(groupApps, it) }

    fun strictAt(now: Instant): Boolean = strictOn && (strictOffAt == null || now < strictOffAt)
}

/** App settings. Permission state is never stored: it is read from the system each time. */
class SettingsStore(private val preferences: DataStore<Preferences>) {
    val onboardingDone: Flow<Boolean> get() = preferences.data.map { it[ONBOARDING_DONE] == true }

    val settings: Flow<Settings> get() = preferences.data.map { read(it) }

    /** Reads, changes and writes in one step. */
    suspend fun update(change: (Settings) -> Settings) {
        preferences.edit { write(it, change(read(it))) }
    }

    suspend fun setOnboardingDone() {
        preferences.edit { it[ONBOARDING_DONE] = true }
    }

    private fun read(stored: Preferences) = Settings(
        strictOn = stored[STRICT_ON] == true,
        strictOffAt = stored[STRICT_OFF_AT]?.let(Instant::ofEpochMilli),
        pinHash = stored[PIN_HASH],
        deviceUnlock = stored[DEVICE_UNLOCK] == true,
        focusOn = stored[FOCUS_ON] == true,
        focusUntil = stored[FOCUS_UNTIL]?.let(Instant::ofEpochMilli),
        focusFrom = stored[FOCUS_FROM]?.let(Instant::ofEpochMilli),
        breakUntil = stored[BREAK_UNTIL]?.let(Instant::ofEpochMilli),
        bedtime = stored[BEDTIME]?.let(::window),
        bedtimeDnd = stored[BEDTIME_DND] == true,
        bedtimeGrayscale = stored[BEDTIME_GRAYSCALE] == true,
        retentionDays = stored[RETENTION_DAYS] ?: DEFAULT_RETENTION_DAYS,
        ongoingNotification = stored[ONGOING] == true,
        weeklyReport = stored[WEEKLY_REPORT] != false,
        reportShownAt = stored[REPORT_SHOWN_AT]?.let(Instant::ofEpochMilli),
        prunedAt = stored[PRUNED_AT]?.let(Instant::ofEpochMilli),
        homeZone = stored[HOME_ZONE],
        pauseApps = stored[PAUSE_APPS].orEmpty(),
        groupApps = stored[GROUP_APPS].orEmpty(),
        groupLimit = stored[GROUP_MINUTES]?.let(Duration::ofMinutes),
        instaMessagesOnly = stored[INSTA_MESSAGES_ONLY] == true
    )

    private fun write(stored: MutablePreferences, settings: Settings) {
        stored[STRICT_ON] = settings.strictOn
        stored.put(STRICT_OFF_AT, settings.strictOffAt?.toEpochMilli())
        stored.put(PIN_HASH, settings.pinHash)
        stored[DEVICE_UNLOCK] = settings.deviceUnlock
        stored[FOCUS_ON] = settings.focusOn
        stored.put(FOCUS_UNTIL, settings.focusUntil?.toEpochMilli())
        stored.put(FOCUS_FROM, settings.focusFrom?.toEpochMilli())
        stored.put(BREAK_UNTIL, settings.breakUntil?.toEpochMilli())
        stored.put(BEDTIME, settings.bedtime?.let { "${it.startMin},${it.endMin},${it.days.toMask()}" })
        stored[BEDTIME_DND] = settings.bedtimeDnd
        stored[BEDTIME_GRAYSCALE] = settings.bedtimeGrayscale
        stored[RETENTION_DAYS] = settings.retentionDays
        stored[ONGOING] = settings.ongoingNotification
        stored[WEEKLY_REPORT] = settings.weeklyReport
        stored.put(REPORT_SHOWN_AT, settings.reportShownAt?.toEpochMilli())
        stored.put(PRUNED_AT, settings.prunedAt?.toEpochMilli())
        stored.put(HOME_ZONE, settings.homeZone)
        stored[PAUSE_APPS] = settings.pauseApps
        stored[GROUP_APPS] = settings.groupApps
        stored.put(GROUP_MINUTES, settings.groupLimit?.toMinutes())
        stored[INSTA_MESSAGES_ONLY] = settings.instaMessagesOnly
    }

    private fun <T> MutablePreferences.put(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private fun window(text: String): Window {
        val (start, end, days) = text.split(',').map(String::toInt)
        return Window(start, end, daysFromMask(days))
    }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val STRICT_ON = booleanPreferencesKey("strict_on")
        val STRICT_OFF_AT = longPreferencesKey("strict_off_at")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val DEVICE_UNLOCK = booleanPreferencesKey("device_unlock")
        val FOCUS_ON = booleanPreferencesKey("focus_on")
        val FOCUS_UNTIL = longPreferencesKey("focus_until")
        val FOCUS_FROM = longPreferencesKey("focus_from")
        val BREAK_UNTIL = longPreferencesKey("break_until")
        val BEDTIME = stringPreferencesKey("bedtime")
        val BEDTIME_DND = booleanPreferencesKey("bedtime_dnd")
        val BEDTIME_GRAYSCALE = booleanPreferencesKey("bedtime_grayscale")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val ONGOING = booleanPreferencesKey("ongoing_notification")
        val WEEKLY_REPORT = booleanPreferencesKey("weekly_report")
        val REPORT_SHOWN_AT = longPreferencesKey("report_shown_at")
        val PRUNED_AT = longPreferencesKey("pruned_at")
        val HOME_ZONE = stringPreferencesKey("home_zone")
        val PAUSE_APPS = stringSetPreferencesKey("pause_apps")
        val GROUP_APPS = stringSetPreferencesKey("group_apps")
        val GROUP_MINUTES = longPreferencesKey("group_minutes")
        val INSTA_MESSAGES_ONLY = booleanPreferencesKey("insta_messages_only")
    }
}
