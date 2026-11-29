package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.core.text.ArabicNormalizer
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
     * The statements to try for one search, in order; the first that returns rows wins (see
     * `DatabaseHelper.getKamusData`). The first is always the search for the text as typed, so a query that
     * finds rows today returns exactly the same rows in the same order. Only when it finds nothing:
     *  - Arabic: the plain and the folded spelling of the query ([queryVariants]);
     *  - Malay and English: the same search ignoring apostrophes on both sides ([searchIgnoringApostrophes]).
     */
    fun searchAttempts(word: String, language: String, sarafEnabled: Boolean): List<String> {

        val typed = search(word, language, sarafEnabled) ?: return emptyList()

        val later = when (language) {
            Constants.AR -> queryVariants(word, language).drop(1).mapNotNull { search(it, language, sarafEnabled) }
            else -> listOfNotNull(searchIgnoringApostrophes(word, language))
        }

        return listOf(typed) + later
    }

    /**
     * Malay and English only: the full search with every apostrophe-like character removed from the query AND
     * from the column, so that "gentlemen's agreement" finds "Gentlemen`S Agreement" and "bidah" finds
     * "Bid'Ah". The dictionary spells the apostrophe in several ways (' ` ’ and more) inside the same
     * language. Null for Arabic, unknown languages, and a query that is only apostrophes.
     */
    fun searchIgnoringApostrophes(word: String, language: String): String? {

        val column = when (language) {
            Constants.MY -> "melayu"
            Constants.EN -> "english"
            else -> return null
        }

        val stripped = word.filterNot { it in APOSTROPHES }.trim()
        if (stripped.isEmpty()) return null

        val safe = stripped.escapeSqlLiteral()
        val expression = withoutApostrophes(column)

        val where = if (language == Constants.MY) QueryUtils.melayuQuery(safe, expression) else QueryUtils.englishQuery(safe, expression)

        val limit = if (word.length > 2) " LIMIT 30 " else " LIMIT 10 "

        return "SELECT * FROM Kamus WHERE $where $limit"
    }

    /** The characters people type for an apostrophe: ' ` and the typographic and modifier forms. Removed from the QUERY. */
    private const val APOSTROPHES = "'`\u2019\u2018\u00B4\u02BC\u02BB"

    /**
     * The apostrophe forms the dictionary actually contains (a test checks that no other form occurs). Only these are
     * removed from the COLUMN: every nested REPLACE costs time on every one of the 79,016 rows.
     */
    private const val STORED_APOSTROPHES = "'`\u2019"

    /** A SQL expression for [column] with every apostrophe form stored in the dictionary removed. */
    private fun withoutApostrophes(column: String): String =
            STORED_APOSTROPHES.fold(column) { inner, c -> "REPLACE($inner, ${if (c == '\'') "\'\'\'\'" else "'$c'"}, '')" }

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

    /**
     * The texts to look up for one query, in order. The first text is always what the user typed, so a
     * query that finds something today finds exactly the same thing. For Arabic two more texts are added
     * when they differ from the ones before them:
     *  1. the plain spelling ([ArabicNormalizer] at the MINIMAL level: harakat, tatweel and invisible
     *     characters removed), because the search column `arab_cari` has no harakat, so a vocalized query
     *     such as "اَرْسَلَ" matched nothing at all;
     *  2. the folded spelling (SEARCH level: alef with hamza or madda to plain alef, alef maqsura to ya,
     *     ta marbuta to ha, hamza carriers), because the dictionary spells many words with a plain alef and
     *     the current rules only expand a plain first alef, never a typed hamza.
     * Use [firstNonEmpty] to run them: a later text is only tried when the earlier ones found nothing.
     * Other languages are never rewritten.
     */
    fun queryVariants(text: String, language: String): List<String> {

        if (language != Constants.AR) return listOf(text)

        val plain = ArabicNormalizer.normalize(text, ArabicNormalizer.Level.MINIMAL)
        val folded = ArabicNormalizer.normalize(text, ArabicNormalizer.Level.SEARCH)

        return listOf(text, plain, folded).filter { it.isNotEmpty() }.distinct().ifEmpty { listOf(text) }
    }

    /**
     * Runs [lookup] for each text of [queryVariants] and returns the first non-empty result. A later
     * text is only tried when every earlier one found nothing, so this can never return less than a
     * lookup of the typed text alone.
     */
    inline fun <T> firstNonEmpty(text: String, language: String, lookup: (String) -> List<T>): List<T> {

        for (variant in queryVariants(text, language)) {
            val found = lookup(variant)
            if (found.isNotEmpty()) return found
        }

        return emptyList()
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
