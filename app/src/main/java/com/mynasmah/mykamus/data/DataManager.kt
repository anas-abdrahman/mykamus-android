package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The SQLite-backed [Dictionary].
 *
 * Created by ANAS on 25/15/17.
 */
@Singleton
class DataManager @Inject constructor(private val databaseHelper: DatabaseHelper) : Dictionary {

    override fun databaseExists(): Boolean = databaseHelper.databaseExists()

    override fun ensureDatabase() = databaseHelper.ensureDatabase()

    override fun search(word: String, language: String): List<Kamus> =
            databaseHelper.getKamusData(word, language)

    override fun suggest(text: String, language: String): List<Suggestion> =
            databaseHelper.getKamusSuggestion(text, language)
}
