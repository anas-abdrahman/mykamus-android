package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.utils.Constants
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Test
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

/**
 * Runs the exact SQL the app builds against the real bundled dictionary (read-only), using the
 * upstream SQLite from sqlite-jdbc. LIKE semantics (ASCII case-insensitive) match Android's.
 */
class KamusSqlTest {

    companion object {

        private lateinit var db: Connection

        @BeforeClass
        @JvmStatic
        fun openDatabase() {
            // Unit tests run with the module directory (app/) as the working directory.
            val file = File("src/main/assets/${Constants.DB_NAME}")
            assertTrue("Dictionary DB not found at ${file.absolutePath}", file.isFile)

            val config = SQLiteConfig().apply { setReadOnly(true) }
            db = DriverManager.getConnection("jdbc:sqlite:${file.path}", config.toProperties())
        }

        @AfterClass
        @JvmStatic
        fun closeDatabase() {
            db.close()
        }
    }

    /** First column of every row. */
    private fun rows(sql: String): List<String> {
        db.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                val out = mutableListOf<String>()
                while (result.next()) out.add(result.getString(1) ?: "")
                return out
            }
        }
    }

    private fun search(word: String, language: String) = KamusSql.search(word, language, sarafEnabled = true)!!

    // ---------------------------------------------------------------- escaping

    @Test
    fun escapeDoublesQuotesAndDropsNul() {
        assertEquals("don''t", "don't".escapeSqlLiteral())
        assertEquals("''''", "''".escapeSqlLiteral())
        assertEquals("ab", "a\u0000b".escapeSqlLiteral())
        assertEquals("كتاب", "كتاب".escapeSqlLiteral())
    }

    @Test
    fun unescapedApostropheBreaksTheOldSuggestionSql() {
        // Documents the bug the escaping fixes. If SQLite ever stopped rejecting this, the
        // injection tests below would no longer prove anything.
        val legacy = QueryUtils.suggestionQuery("don't", "english", " LIMIT 30 ")
        try {
            rows(legacy)
            fail("Expected a syntax error for: $legacy")
        } catch (expected: SQLException) {
            // ok
        }
    }

    // ------------------------------------------- behaviour kept for ordinary input

    @Test
    fun searchStatementIsUnchangedForOrdinaryWords() {
        fun legacy(where: String, word: String) =
                "SELECT * FROM Kamus WHERE $where ${if (word.length > 2) " LIMIT 30 " else " LIMIT 10 "}"

        for (word in listOf("book", "go", "water")) {
            assertEquals(legacy(QueryUtils.englishQuery(word), word), search(word, Constants.EN))
        }
        for (word in listOf("rumah", "ke", "makan")) {
            assertEquals(legacy(QueryUtils.melayuQuery(word), word), search(word, Constants.MY))
        }
        for (word in listOf("كتاب", "بيت")) {
            assertEquals(legacy(QueryUtils.arabQuery(word, true), word), search(word, Constants.AR))
        }
    }

    @Test
    fun suggestionStatementsAreUnchangedForOrdinaryWords() {
        val sql = KamusSql.suggestions("water", Constants.EN)!!
        assertEquals(QueryUtils.suggestionQuery("water", "english", " LIMIT 30 "), sql.prefixMatch)
        assertEquals("SELECT english FROM Kamus WHERE english LIKE '%water%'  LIMIT 30 ", sql.containsMatch)

        // Two letters get a smaller page.
        assertTrue(KamusSql.suggestions("wa", Constants.EN)!!.prefixMatch.contains(" LIMIT 20 "))
    }

    @Test
    fun searchReturnsRowsForOrdinaryWordsInEveryLanguage() {
        assertTrue(rows(search("book", Constants.EN)).isNotEmpty())
        assertTrue(rows(search("rumah", Constants.MY)).isNotEmpty())
        assertTrue(rows(search("كتاب", Constants.AR)).isNotEmpty())
    }

    @Test
    fun englishAndArabicSearchStillIgnoreApostrophes() {
        // The English and Arabic columns have no apostrophes at all, so the lenient behaviour is
        // kept: "don't" is searched exactly like "dont", as before.
        assertEquals(search("dont", Constants.EN), search("don't", Constants.EN))
        assertEquals(search("كتاب", Constants.AR), search("كتاب'", Constants.AR))

        // ...and that is also exactly what the old, unescaped call produced.
        assertEquals(
                "SELECT * FROM Kamus WHERE ${QueryUtils.englishQuery("don't")}  LIMIT 30 ",
                search("don't", Constants.EN)
        )
    }

    @Test
    fun noStatementForTooShortOrUnknownInput() {
        assertNull(KamusSql.suggestions("a", Constants.EN))
        assertNull(KamusSql.suggestions("water", "klingon"))
        assertNull(KamusSql.search("water", "klingon", true))
    }

    // --------------------------------------------------- apostrophes and safety

    @Test
    fun suggestionsWithApostrophesRunInEveryLanguage() {
        for (language in listOf(Constants.AR, Constants.MY, Constants.EN)) {
            val sql = KamusSql.suggestions("don't", language)!!
            rows(sql.prefixMatch)    // would throw SQLException before the fix
            rows(sql.containsMatch)
        }
    }

    @Test
    fun suggestionsFindMalayWordsSpelledWithAnApostrophe() {
        val sql = KamusSql.suggestions("bid'", Constants.MY)!!
        assertTrue(rows(sql.prefixMatch).any { it.startsWith("Bid'Ah") })
    }

    @Test
    fun malaySearchFindsWordsSpelledWithAnApostrophe() {
        // "Bid'Ah" used to be searched as "BidAh" and never matched its own entry.
        assertTrue(rows(search("Bid'Ah", Constants.MY)).isNotEmpty())
        assertTrue(rows(search("ka'bah", Constants.MY)).isNotEmpty())
        assertTrue(rows(search("wara'", Constants.MY)).isNotEmpty())
    }

    @Test
    fun quoteTricksAreTreatedAsPlainText() {
        val total = rows("SELECT id FROM Kamus").size
        assertTrue(total > 1000)

        val attempts = listOf("x' OR '1'='1", "x'; DROP TABLE kamus; --", "'", "''", "%' OR 1=1 --")

        for (language in listOf(Constants.AR, Constants.MY, Constants.EN)) {
            for (attempt in attempts) {

                KamusSql.suggestions(attempt, language)?.let {
                    val prefix = rows(it.prefixMatch)
                    val contains = rows(it.containsMatch)
                    assertTrue("'$attempt' ($language) matched everything", prefix.size < total && contains.size < total)
                }

                // A search must not throw, and must not turn into "match everything".
                assertTrue(rows(search(attempt, language)).size < total)
            }
        }

        assertEquals("table must survive", total, rows("SELECT id FROM Kamus").size)
        assertNotNull(KamusSql.suggestionColumn(Constants.MY))
    }
}
