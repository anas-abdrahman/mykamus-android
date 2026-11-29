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

    /** Copies the bundled dictionary on the first run. Safe to call repeatedly and concurrently. */
    fun ensureDatabase()

    fun search(word: String, language: String): List<Kamus>

    fun suggest(text: String, language: String): List<Suggestion>
}
