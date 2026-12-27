package com.timegate.app.di

import android.content.Context
import androidx.room.Room
import com.timegate.data.BackupRepository
import com.timegate.data.EnforcementData
import com.timegate.data.FocusRepository
import com.timegate.data.MaintenanceRepository
import com.timegate.data.RoomUsageStore
import com.timegate.data.RuleRepository
import com.timegate.data.SettingsStore
import com.timegate.data.StatsRepository
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.anticheat.TrustedClock
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.Enforcer
import com.timegate.engine.ingest.IngestUsage
import com.timegate.engine.ingest.ShiftedEventSource
import com.timegate.platform.device.SystemTime
import com.timegate.platform.tracking.AndroidUsageEventSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Module
@InstallIn(SingletonComponent::class)
object TrackingModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TimeGateDatabase =
        Room.databaseBuilder(context, TimeGateDatabase::class.java, "timegate.db").build()

    @Provides
    @Singleton
    fun store(database: TimeGateDatabase, settings: SettingsStore): RoomUsageStore =
        RoomUsageStore(database, { settings.settings.first().ytShortsOnly }) { ZoneId.systemDefault() }

    @Provides
    @Singleton
    fun rules(database: TimeGateDatabase): RuleRepository = RuleRepository(database)

    @Provides
    @Singleton
    fun focus(database: TimeGateDatabase): FocusRepository = FocusRepository(database)

    @Provides
    @Singleton
    fun maintenance(database: TimeGateDatabase): MaintenanceRepository = MaintenanceRepository(database)

    @Provides
    @Singleton
    fun backup(database: TimeGateDatabase, settings: SettingsStore): BackupRepository =
        BackupRepository(database, settings)

    @Provides
    @Singleton
    fun stats(database: TimeGateDatabase, settings: SettingsStore): StatsRepository =
        StatsRepository(database) { settings.settings.first().ytShortsOnly }

    @Provides
    @Singleton
    fun enforcementStore(
        @ApplicationContext context: Context,
        store: RoomUsageStore,
        focus: FocusRepository,
        settings: SettingsStore,
        clock: Clock
    ): EnforcementStore = EnforcementData(store, focus, settings, clock) { SystemTime.isZoneAutomatic(context) }

    /** A singleton, so that two runs never overlap. */
    @Provides
    @Singleton
    fun ingestUsage(@ApplicationContext context: Context, store: RoomUsageStore, clock: TrustedClock): IngestUsage {
        val events = ShiftedEventSource(AndroidUsageEventSource(context), clock::offset)
        return IngestUsage(events, store, clock) { ZoneId.systemDefault() }
    }

    /** A singleton: it remembers which warnings it already gave. */
    @Provides
    @Singleton
    fun enforcer(store: EnforcementStore, rules: RuleRepository, ingest: IngestUsage, clock: Clock): Enforcer {
        val refresh: suspend () -> Unit = {
            rules.applyDue(clock.instant())
            ingest()
        }
        return Enforcer(store, refresh, clock) { ZoneId.systemDefault() }
    }
}
