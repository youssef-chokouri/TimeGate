package com.timegate.data

import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.mode.Modes
import java.time.Clock
import kotlinx.coroutines.flow.first

/** The usage store plus the modes, which come from settings and the focus tables. */
class EnforcementData(
    private val usage: RoomUsageStore,
    private val focus: FocusRepository,
    private val settings: SettingsStore,
    private val clock: Clock
) : EnforcementStore by usage {
    override suspend fun modes(): Modes {
        val current = settings.settings.first()
        return Modes(
            strict = current.strictAt(clock.instant()),
            focusApps = focus.apps().first(),
            focusOn = current.focusOn,
            focusWindows = focus.schedules().first().map { it.window },
            breakUntil = current.breakUntil,
            bedtime = current.bedtime
        )
    }
}
