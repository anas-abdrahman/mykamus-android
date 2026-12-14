package com.mynasmah.mykamus.data.online

import com.mynasmah.mykamus.data.LookupResult
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.data.recovery.FailureKind
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** The dictionary read from the website: what the app uses until the offline dictionary is downloaded. */
@Singleton
class OnlineDictionary @Inject constructor(private val api: DictionaryApi) {

    fun lookup(word: String, language: String): LookupResult = try {
        // The same page sizes as the offline search: short words match far too many entries.
        val found = api.search(word.trim(), language, if (word.length > 2) 30 else 10)
        if (found.isEmpty()) LookupResult.NotFound else LookupResult.Found(found.map { it.toKamus() })
    } catch (e: IOException) {
        LookupResult.Failed(FailureKind.NO_CONNECTION)
    }

    /** Suggestions are a convenience: without a connection there are simply none. */
    fun suggest(text: String, language: String): List<Suggestion> {
        if (text.trim().length < 2) return emptyList()
        return try {
            api.suggest(text.trim(), language, if (text.length > 2) 30 else 20).map { Suggestion(it) }
        } catch (e: IOException) {
            emptyList()
        }
    }

    /** One entry picked by [seed] for "Discover a word": the first short, complete one of a few neighbours. */
    fun discover(seed: Long): Kamus? = try {
        val start = Math.floorMod(seed, LAST_START) + 1
        val words = api.words((start until start + DRAW).map { it.toInt() })
        (words.firstOrNull { it.readsWellAsACard() }
                ?: words.firstOrNull { it.arabic.isNotEmpty() && it.malay.isNotEmpty() && it.english.isNotEmpty() })
                ?.toKamus()
    } catch (e: IOException) {
        null
    }

    private fun ApiWord.readsWellAsACard(): Boolean =
            arabic.length in 2..24 && malay.length in 3..28 && english.length in 3..28 &&
                    PLAIN.matches(malay) && PLAIN.matches(english)

    private companion object {
        /** How many neighbouring entries one draw looks at. */
        const val DRAW = 40
        const val LAST_START = 79_016L - DRAW
        val PLAIN = Regex("[A-Za-z -]+")
    }
}
