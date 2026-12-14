package com.timegate.platform.device

import android.content.Context
import android.provider.Settings
import com.timegate.engine.anticheat.AnchorStore
import com.timegate.engine.anticheat.ClockAnchor
import java.time.Duration
import java.time.Instant

private const val PREFS = "clock"
private const val WALL = "wall"
private const val ELAPSED = "elapsed"
private const val BOOT = "boot"
private val RENEW_AFTER = Duration.ofMinutes(1)
private val TOLERANCE = Duration.ofSeconds(1)

/** What the trusted clock needs from Android. Preferences, not DataStore: the clock cannot suspend. */
class PreferencesAnchorStore(context: Context) : AnchorStore {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun load(): ClockAnchor? = if (prefs.contains(WALL)) {
        ClockAnchor(
            Instant.ofEpochMilli(prefs.getLong(WALL, 0)),
            Duration.ofMillis(prefs.getLong(ELAPSED, 0)),
            prefs.getInt(BOOT, 0)
        )
    } else {
        null
    }

    /** The clock renews the anchor on every read; writing once a minute, or after a correction, is enough. */
    override fun save(anchor: ClockAnchor) {
        val old = load()
        if (old != null && old.boot == anchor.boot) {
            val age = anchor.elapsed - old.elapsed
            val correction = Duration.between(old.wall + age, anchor.wall).abs()
            if (age < RENEW_AFTER && correction < TOLERANCE) return
        }
        prefs.edit()
            .putLong(WALL, anchor.wall.toEpochMilli())
            .putLong(ELAPSED, anchor.elapsed.toMillis())
            .putInt(BOOT, anchor.boot)
            .apply()
    }
}

object SystemTime {
    fun bootCount(context: Context): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun isAutomatic(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 1) == 1

    fun isZoneAutomatic(context: Context): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME_ZONE, 1) == 1
}
