package com.mynasmah.mykamus.data

/** "Did you mean :" suggestions for a word that has no result. Implemented by [SuggestionIndex]. */
interface SpellSuggestions {

    /** Starts preparing the index for [language] in the background. Safe to call repeatedly. */
    fun prepare(language: String)

    /** Words close to [word]; empty while the index is not ready, so callers never wait on it. */
    suspend fun suggest(language: String, word: String): List<String>
}
