package com.timegate.app.di

import android.content.Context
import android.os.SystemClock
import com.timegate.engine.anticheat.TrustedClock
import com.timegate.engine.time.ElapsedClock
import com.timegate.platform.device.PreferencesAnchorStore
import com.timegate.platform.device.SystemTime
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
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
    fun trustedClock(@ApplicationContext context: Context, elapsed: ElapsedClock): TrustedClock = TrustedClock(
        Clock.systemUTC(),
        elapsed,
        PreferencesAnchorStore(context),
        { SystemTime.bootCount(context) },
        { SystemTime.isAutomatic(context) }
    )

    @Provides
    fun clock(trusted: TrustedClock): Clock = trusted

    @Provides
    @Singleton
    fun elapsedClock(): ElapsedClock = ElapsedClock { Duration.ofMillis(SystemClock.elapsedRealtime()) }
}
