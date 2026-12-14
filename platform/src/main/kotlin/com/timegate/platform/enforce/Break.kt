package com.timegate.platform.enforce

import com.timegate.platform.TimeGateHost
import java.time.Duration

private val BREAK = Duration.ofMinutes(5)

/** Pauses focus mode for a few minutes. */
internal suspend fun TimeGateHost.takeBreak() {
    settingsStore.update { it.copy(breakUntil = clock.instant() + BREAK) }
}
