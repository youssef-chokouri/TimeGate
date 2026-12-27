package com.timegate.data

import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.INSTAGRAM
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.engine.mode.Modes
import java.time.Clock
import java.time.DateTimeException
import java.time.ZoneId
import kotlinx.coroutines.flow.first

/** The usage store plus the modes, which come from settings and the focus tables. */
class EnforcementData(
    private val usage: RoomUsageStore,
    private val focus: FocusRepository,
    private val settings: SettingsStore,
    private val clock: Clock,
    private val autoZone: () -> Boolean = { true }
) : EnforcementStore by usage {
    override suspend fun modes(): Modes {
        val current = settings.settings.first()
        val strict = current.strictAt(clock.instant())
        return Modes(
            strict = strict,
            focusApps = focus.apps().first(),
            focusOn = current.focusOn,
            focusUntil = current.focusUntil,
            focusWindows = focus.schedules().first().map { it.window },
            breakUntil = current.breakUntil,
            bedtime = current.bedtime,
            groups = current.groupLimits(),
            pauseApps = current.pauseApps,
            messagesOnly = setOfNotNull(
                INSTAGRAM.takeIf { current.instaMessagesOnly },
                YOUTUBE.takeIf { current.ytShortsOnly }
            ),
            // A zone set by hand could restart the day, so strict mode keeps the old one.
            homeZone = current.homeZone?.takeIf { strict && !autoZone() }?.let(::zoneOrNull)
        )
    }

    private fun zoneOrNull(id: String): ZoneId? = try {
        ZoneId.of(id)
    } catch (ignored: DateTimeException) {
        null
    }
}
