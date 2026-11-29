package com.mynasmah.mykamus.di

import com.mynasmah.mykamus.data.AndroidSearchRecorder
import com.mynasmah.mykamus.data.DataManager
import com.mynasmah.mykamus.data.Dictionary
import com.mynasmah.mykamus.data.SearchRecorder
import com.mynasmah.mykamus.data.SpellSuggestions
import com.mynasmah.mykamus.data.SuggestionIndex
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier

/** Blocking work (SQLite, Lucene, SharedPreferences) runs on this dispatcher; tests swap it. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    abstract fun bindDictionary(impl: DataManager): Dictionary

    @Binds
    abstract fun bindSpellSuggestions(impl: SuggestionIndex): SpellSuggestions

    @Binds
    abstract fun bindSearchRecorder(impl: AndroidSearchRecorder): SearchRecorder

    companion object {

        @Provides
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
    }
}
