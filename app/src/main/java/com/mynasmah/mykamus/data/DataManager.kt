package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.data.online.OnlineDictionary
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The [Dictionary] of the app: the offline one once the user has downloaded it, the website otherwise. An offline
 * dictionary that cannot be read falls back to the website.
 *
 * Created by ANAS on 25/15/17.
 */
@Singleton
class DataManager @Inject constructor(
        private val databaseHelper: DatabaseHelper,
        private val online: OnlineDictionary
) : Dictionary {

    override fun hasOfflineData(): Boolean = databaseHelper.databaseExists() || databaseHelper.hasEarlierVersion()

    override fun search(word: String, language: String): List<Kamus> =
            (lookup(word, language) as? LookupResult.Found)?.items.orEmpty()

    override fun lookup(word: String, language: String): LookupResult {
        if (!databaseHelper.databaseExists()) return online.lookup(word, language)

        val local = databaseHelper.lookup(word, language)
        if (local !is LookupResult.Failed) return local

        val remote = online.lookup(word, language)
        return if (remote is LookupResult.Failed) local else remote
    }

    override fun suggest(text: String, language: String): List<Suggestion> =
            if (databaseHelper.databaseExists()) databaseHelper.getKamusSuggestion(text, language)
            else online.suggest(text, language)

    override fun discover(seed: Long): Kamus? =
            if (databaseHelper.databaseExists()) databaseHelper.discover(seed) else online.discover(seed)
}
