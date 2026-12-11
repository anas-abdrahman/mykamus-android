package com.mynasmah.mykamus.di

import com.mynasmah.mykamus.data.recovery.RecoveryProbe
import dagger.Module
import dagger.BindsOptionalOf
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * The recovery probe is optional: nothing provides one in `qa` and `release`, so the Optional is empty and the recovery
 * runs without any probe. Only the debug build provides one (`src/debug`), to simulate a process death for C1-T37.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RecoveryModule {

    @BindsOptionalOf
    abstract fun optionalRecoveryProbe(): RecoveryProbe
}
