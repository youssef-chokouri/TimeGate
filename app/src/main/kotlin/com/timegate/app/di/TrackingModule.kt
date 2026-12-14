package com.timegate.app.di

import android.content.Context
import androidx.room.Room
import com.timegate.data.RoomUsageStore
import com.timegate.data.db.TimeGateDatabase
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.enforce.Enforcer
import com.timegate.engine.ingest.IngestUsage
import com.timegate.platform.tracking.AndroidUsageEventSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TrackingModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): TimeGateDatabase =
        Room.databaseBuilder(context, TimeGateDatabase::class.java, "timegate.db").build()

    @Provides
    @Singleton
    fun store(database: TimeGateDatabase): RoomUsageStore = RoomUsageStore(database) { ZoneId.systemDefault() }

    @Provides
    fun enforcementStore(store: RoomUsageStore): EnforcementStore = store

    /** A singleton, so that two runs never overlap. */
    @Provides
    @Singleton
    fun ingestUsage(@ApplicationContext context: Context, store: RoomUsageStore, clock: Clock): IngestUsage =
        IngestUsage(AndroidUsageEventSource(context), store, clock) { ZoneId.systemDefault() }

    /** A singleton: it remembers which warnings it already gave. */
    @Provides
    @Singleton
    fun enforcer(store: RoomUsageStore, ingest: IngestUsage, clock: Clock): Enforcer =
        Enforcer(store, { ingest() }, clock) { ZoneId.systemDefault() }
}
