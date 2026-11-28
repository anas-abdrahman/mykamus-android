package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.utils.Constants

/**
 * Builds the SQL the dictionary screens run. Pure Kotlin (no Android types) so the exact
 * statements can be unit-tested against the real bundled database on the JVM.
 *
 * [QueryUtils] assembles SQL by concatenating the user's text into string literals, so every
 * entry point here escapes the text first. Inside a SQLite string literal the only character
 * that can end the literal is a single quote, and it is escaped by doubling it.
 */
object KamusSql {

    /** The two statements behind one autocomplete lookup: names starting with the text, and names containing it. */
    class SuggestionSql(val prefixMatch: String, val containsMatch: String)

    /** Full dictionary lookup. Returns null for an unknown [language]. */
    fun search(word: String, language: String, sarafEnabled: Boolean): String? {

        val safe = word.escapeSqlLiteral()

        val where = when (language) {
            Constants.AR -> QueryUtils.arabQuery(safe, sarafEnabled)
            Constants.MY -> QueryUtils.melayuQuery(safe)
            Constants.EN -> QueryUtils.englishQuery(safe)
            else -> return null
        }

        // Short words match far too many rows, so they get a smaller page.
        val limit = if (word.length > 2) " LIMIT 30 " else " LIMIT 10 "

        return "SELECT * FROM Kamus WHERE $where $limit"
    }

    /**
     * Autocomplete lookup. Returns null for an unknown [language], and for a single character
     * (it would match most of the dictionary).
     */
    fun suggestions(text: String, language: String): SuggestionSql? {

        val column = suggestionColumn(language) ?: return null

        val limit = when (text.length) {
            1 -> return null
            2 -> " LIMIT 20 "
            else -> " LIMIT 30 "
        }

        val safe = text.escapeSqlLiteral()

        return SuggestionSql(
                prefixMatch = QueryUtils.suggestionQuery(safe, column, limit),
                containsMatch = "SELECT $column FROM Kamus WHERE $column LIKE '%$safe%' $limit"
        )
    }

    /** The column the autocomplete reads for a language. */
    fun suggestionColumn(language: String): String? = when (language) {
        Constants.AR -> "arab_cari"
        Constants.MY -> "melayu"
        Constants.EN -> "english"
        else -> null
    }
}

/** Escapes the receiver for use inside a single-quoted SQLite string literal. */
internal fun String.escapeSqlLiteral(): String =
        // A NUL would silently truncate the statement text at the C layer.
        replace("\u0000", "").replace("'", "''")
