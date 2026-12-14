package com.timegate.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.timegate.data.db.AppRuleEntity
import com.timegate.data.db.GateEntity
import com.timegate.data.db.MonitoredAppEntity
import com.timegate.data.db.TimeGateDatabase
import com.timegate.data.db.TimeGateDatabase_Impl
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach

// Fixed values only; nothing here reads the system clock.

const val PKG = "com.test.app"
const val OTHER_PKG = "com.test.other"

val PARIS: ZoneId = ZoneId.of("Europe/Paris")

/** Monday 2026-06-15. */
val DAY: LocalDate = LocalDate.of(2026, 6, 15)
val NEXT_DAY: LocalDate = DAY.plusDays(1)

fun local(date: LocalDate, hour: Int, minute: Int = 0, second: Int = 0, zone: ZoneId = PARIS): Instant =
    ZonedDateTime.of(date.atTime(hour, minute, second), zone).toInstant()

fun ms(instant: Instant): Long = instant.toEpochMilli()

fun mins(n: Long): Duration = Duration.ofMinutes(n)

fun monitoredApp(pkg: String) = MonitoredAppEntity(packageName = pkg, label = pkg, isMonitored = true, addedAt = 0)

fun appRule(pkg: String, dailyLimitMs: Long?, enabled: Boolean) = AppRuleEntity(
    packageName = pkg,
    dailyLimitMs = dailyLimitMs,
    openGateCapMs = null,
    warnBeforeMs = mins(5).toMillis(),
    extraTimeEnabled = false,
    enabled = enabled,
    pendingJson = null,
    pendingEffectiveAt = null,
    updatedAt = 0
)

fun gate(type: String, startMin: Int, endMin: Int, daysMask: Int, label: String? = null) = GateEntity(
    ruleId = 0,
    type = type,
    startMin = startMin,
    endMin = endMin,
    daysMask = daysMask,
    label = label
)

/** Real in-memory Room database on the JVM (no Android SDK needed). A fresh one per test. */
abstract class DatabaseTest {
    protected lateinit var db: TimeGateDatabase

    @BeforeEach
    fun openDatabase() {
        db = Room.inMemoryDatabaseBuilder<TimeGateDatabase> { TimeGateDatabase_Impl() }
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    @AfterEach
    fun closeDatabase() {
        db.close()
    }

    /** Runs a suspend test body; a plain `fun ...() { blocking { } }` keeps JUnit's void signature. */
    protected fun blocking(block: suspend () -> Unit) {
        runBlocking { block() }
    }

    /** Reads the first column of a single-row query as a Long, using the database's own connection. */
    protected suspend fun scalarLong(sql: String, vararg args: Long): Long =
        db.useConnection(isReadOnly = true) { connection ->
            connection.usePrepared(sql) { statement ->
                args.forEachIndexed { index, value -> statement.bindLong(index + 1, value) }
                statement.step()
                statement.getLong(0)
            }
        }
}
