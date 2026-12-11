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
    fun suggestionStatementsKeepTheirConditionsForOrdinaryWords() {
        // The same conditions as always; the only addition is the order (the shortest entries first, before the limit cuts the list).
        val sql = KamusSql.suggestions("water", Constants.EN)!!
        assertEquals(QueryUtils.suggestionQuery("water", "english", " ORDER BY length(english)  LIMIT 30 "), sql.prefixMatch)
        assertEquals("SELECT english FROM Kamus WHERE english LIKE '%water%'  ORDER BY length(english)  LIMIT 30 ", sql.containsMatch)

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

    // ------------------------------------------------------------ discover a word

    private fun discoverRow(seed: Long): List<String> {
        db.createStatement().use { statement ->
            statement.executeQuery(KamusSql.discover(seed)).use { result ->
                val out = mutableListOf<String>()
                while (result.next()) {
                    // the text of the entry (Arabic | Malay | English), then its id
                    out.add(listOf(3, 5, 6).joinToString(" | ") { (result.getString(it) ?: "") })
                    out.add(result.getInt(1).toString())
                }
                return out
            }
        }
    }

    @Test
    fun discoverGivesExactlyOneRealEntryOfTheDictionary() {
        val ids = rows("SELECT id FROM Kamus").toSet()

        for (seed in listOf(0L, 1L, 7L, 12_345L, 999_999_999L, Int.MAX_VALUE.toLong(), 20_421L * 48_271L)) {
            val rows = rows(KamusSql.discover(seed))
            assertEquals("seed $seed", 1, rows.size)
            assertTrue("seed $seed gave an id that is not in the dictionary", rows[0] in ids)
        }
    }

    @Test
    fun theSameSeedGivesTheSameEntryAndOtherSeedsGiveOtherEntries() {
        assertEquals(discoverRow(4242L), discoverRow(4242L))

        val distinct = (1L..40L).map { discoverRow(it * 977L)[1] }.toSet()
        assertTrue("40 seeds gave only ${distinct.size} entries", distinct.size > 30)
    }

    @Test
    fun anEntryOfTheDayHasAllThreeLanguagesAndPlainShortText() {
        for (seed in (0L until 300L).map { it * 7_919L }) {
            val (arabic, malay, english) = discoverRow(seed)[0].split(" | ").let { Triple(it[0], it[1], it[2]) }

            assertTrue("seed $seed: Arabic is empty", arabic.isNotBlank())
            assertTrue("seed $seed: Malay '$malay'", malay.length in 3..28 && malay.all { it.isLetter() || it == ' ' || it == '-' })
            assertTrue("seed $seed: English '$english'", english.length in 3..28 && english.all { it.isLetter() || it == ' ' || it == '-' })
        }
    }

    @Test
    fun aNegativeSeedStillGivesAnEntry() {
        assertEquals(1, rows(KamusSql.discover(-1L)).size)
        assertEquals(1, rows(KamusSql.discover(Long.MIN_VALUE)).size)
    }

    // ------------------------------------------------------------ the best match first

    /** One column of every row of [sql], by name. */
    private fun column(sql: String, name: String): List<String> {
        db.createStatement().use { statement ->
            statement.executeQuery(sql).use { result ->
                val out = mutableListOf<String>()
                while (result.next()) out.add(result.getString(name) ?: "")
                return out
            }
        }
    }

    @Test
    fun theEntryThatIsTheWordComesFirstWhateverTheCaseTheUserTypes() {
        // The dictionary writes "Water"; the user types "water". The entry "Water" (ماء) used to come after the entries that merely
        // list it ("To Irrigate, Water, Supply With Water"), because the exact match was case-sensitive.
        for (typed in listOf("water", "WATER", "Water", "wAtEr")) {
            val english = column(search(typed, Constants.EN), "english")

            assertEquals("typed '$typed'", "Water", english.first())
        }
    }

    @Test
    fun theSameForMalay() {
        for (typed in listOf("air", "AIR", "Air")) {
            val malay = column(search(typed, Constants.MY), "melayu")

            assertEquals("typed '$typed'", "air", malay.first().lowercase())
        }
    }

    @Test
    fun anEntryThatOnlyListsTheWordComesAfterTheEntryThatIsTheWord() {
        val english = column(search("water", Constants.EN), "english")

        val exact = english.indexOfFirst { it.equals("water", ignoreCase = true) }
        val listed = english.indexOfFirst { it.startsWith("To Irrigate") }

        assertTrue("the entry 'Water' is among the first rows", exact in 0..2)
        assertTrue("'Water' before the entry that lists it", listed < 0 || exact < listed)
    }

    @Test
    fun insideOneRankTheShorterEntryComesFirst() {
        // the entries that START with the word (rank 5/6): shorter first
        val english = column(search("water", Constants.EN), "english")
        val starting = english.filter { it.startsWith("Water ", ignoreCase = true) }

        assertEquals(starting.sortedBy { it.length }.map { it.length }, starting.map { it.length })
    }

    @Test
    fun theOrderingNeverChangesWhichRowsMatchOnlyTheirOrderWithinTheLimit() {
        // For a word with few matches nothing is cut by the limit: the same rows come back, only in the better order.
        val plain = rows("SELECT id FROM Kamus WHERE english LIKE '%gentleman%'").toSet()
        val ranked = rows(search("gentleman", Constants.EN)).toSet()

        assertEquals(plain, ranked)
    }

    @Test
    fun theWordBeingTypedIsAmongTheFirstSuggestionsNotLostBehindLongEntries() {
        val english = column(KamusSql.suggestions("wate", Constants.EN)!!.prefixMatch, "english")

        assertEquals("Water", english.first())
        assertTrue("the shortest entries first", english.map { it.length } == english.map { it.length }.sorted())
    }
}
