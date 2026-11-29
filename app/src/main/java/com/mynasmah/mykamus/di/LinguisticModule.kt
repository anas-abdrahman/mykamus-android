package com.mynasmah.mykamus.di

import com.mynasmah.mykamus.data.linguistic.LinguisticDatabase
import com.mynasmah.mykamus.data.linguistic.SqlLinguisticRepository
import com.mynasmah.mykamus.domain.linguistic.LinguisticRepository
import com.mynasmah.mykamus.domain.linguistic.LinguisticWriter
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Wiring of the linguistic data. Nothing in the app injects these yet (Sprint 0 only lays the
 * foundation), so `mykamus_linguistic.db` is not even created until a feature asks for it.
 */
@Module
@InstallIn(SingletonComponent::class)
object LinguisticModule {

    @Provides
    @Singleton
    fun provideSqlLinguisticRepository(database: LinguisticDatabase): SqlLinguisticRepository =
            SqlLinguisticRepository(database.sql)

    @Provides
    fun provideLinguisticRepository(impl: SqlLinguisticRepository): LinguisticRepository = impl

    /** For import and curation tools only. The app's screens read through [LinguisticRepository]. */
    @Provides
    fun provideLinguisticWriter(impl: SqlLinguisticRepository): LinguisticWriter = impl
}
