package com.mynasmah.mykamus.debug

import com.mynasmah.mykamus.data.recovery.RecoveryProbe
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** DEBUG BUILDS ONLY: provides the crash hook as the recovery probe, so the Optional of `RecoveryModule` is present. */
@Module
@InstallIn(SingletonComponent::class)
object DebugRecoveryProbeModule {

    @Provides
    fun provideRecoveryProbe(): RecoveryProbe = C1CrashHook
}
