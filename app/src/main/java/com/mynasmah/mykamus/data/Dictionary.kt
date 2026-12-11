package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion

/**
 * The dictionary as the screens see it. It is an interface so view models can be tested on the JVM
 * with a fake, without a database. All calls block: run them off the main thread.
 */
interface Dictionary {

    /** Whether the bundled dictionary has been copied out of the APK yet (false only on the first run). */
    fun databaseExists(): Boolean

    /** Whether an EARLIER version of the dictionary file is on the device: an app update, not a first run (no intro, the new file is copied quietly). */
    fun hasEarlierVersion(): Boolean = false

    /** Copies the bundled dictionary on the first run. Safe to call repeatedly and concurrently. */
    fun ensureDatabase()

    fun search(word: String, language: String): List<Kamus>

    /**
     * The search with its outcome: a dictionary that cannot be read is [LookupResult.Failed], not [LookupResult.NotFound].
     * The default is for implementations that cannot fail (fakes); the SQLite-backed one overrides it.
     */
    fun lookup(word: String, language: String): LookupResult {
        val items = search(word, language)
        return if (items.isEmpty()) LookupResult.NotFound else LookupResult.Found(items)
    }

    fun suggest(text: String, language: String): List<Suggestion>

    /** One real entry, picked by [seed], for the start page's "Discover a word"; null when there is none to show. */
    fun discover(seed: Long): Kamus? = null
}
