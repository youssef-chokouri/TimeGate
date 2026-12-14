package com.timegate.app.di

import android.os.SystemClock
import com.timegate.engine.time.ElapsedClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Duration
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    /** UTC on purpose: the zone can change while the app runs, so read it where it is needed. */
    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun elapsedClock(): ElapsedClock = ElapsedClock { Duration.ofMillis(SystemClock.elapsedRealtime()) }
}
