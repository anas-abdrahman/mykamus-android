package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.utils.Constants
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * Malay and English searches that ignore apostrophes (Sprint 3), on the real dictionary with the app's real SQL.
 * The dictionary writes the apostrophe in several ways inside the same language: "Gentlemen`S Agreement"
 * (id 301), "Bid'Ah" (16346), "Mi’Raj" (5766).
 */
class ApostropheSearchTest {

    companion object {

        private lateinit var db: Connection

        @BeforeClass
        @JvmStatic
        fun open() {
            val file = File("src/main/assets/${Constants.DB_NAME}")
            assertTrue("Dictionary DB not found at ${file.absolutePath}", file.isFile)
            db = DriverManager.getConnection("jdbc:sqlite:${file.path}", SQLiteConfig().apply { setReadOnly(true) }.toProperties())
        }

        @AfterClass
        @JvmStatic
        fun close() = db.close()
    }

    private fun run(sql: String): List<Int> = db.createStatement().use { statement ->
        statement.executeQuery(sql).use { results ->
            val ids = ArrayList<Int>()
            while (results.next()) ids.add(results.getInt(1))
            ids
        }
    }

    /** One literal search: what the app returned before the fallback existed. */
    private fun literal(text: String, language: String): List<Int> =
            KamusSql.search(text, language, sarafEnabled = true)?.let(::run).orEmpty()

    /** What `DatabaseHelper.getKamusData` returns: the statements in order, the first with rows wins. */
    private fun withFallback(text: String, language: String): List<Int> {
        for (sql in KamusSql.searchAttempts(text, language, sarafEnabled = true)) {
            val ids = run(sql)
            if (ids.isNotEmpty()) return ids
        }
        return emptyList()
    }

    // ----------------------------------------------------------------------------- the statements

    @Test
    fun theTypedSearchIsAlwaysTheFirstAttempt() {
        for (language in listOf(Constants.AR, Constants.MY, Constants.EN)) {
            assertEquals(
                    language,
                    KamusSql.search("water", language, sarafEnabled = true),
                    KamusSql.searchAttempts("water", language, sarafEnabled = true).first()
            )
        }
    }

    @Test
    fun malayAndEnglishGetOneExtraAttemptAndArabicGetsItsSpellingVariants() {
        assertEquals(2, KamusSql.searchAttempts("bidah", Constants.MY, true).size)
        assertEquals(2, KamusSql.searchAttempts("water", Constants.EN, true).size)

        assertEquals(1, KamusSql.searchAttempts("كتاب", Constants.AR, true).size)
        assertEquals(2, KamusSql.searchAttempts("اَرْسَلَ", Constants.AR, true).size)
        assertTrue("no apostrophe statement for Arabic", KamusSql.searchAttempts("كتاب", Constants.AR, true).none { it.contains("REPLACE") })
    }

    @Test
    fun noStatementsForAnUnknownLanguageAndNoApostropheStatementForArabic() {
        assertTrue(KamusSql.searchAttempts("water", "klingon", true).isEmpty())
        assertNull(KamusSql.searchIgnoringApostrophes("water", Constants.AR))
        assertNull(KamusSql.searchIgnoringApostrophes("water", "klingon"))
    }

    @Test
    fun aQueryThatIsOnlyApostrophesHasNoApostropheStatement() {
        assertNull(KamusSql.searchIgnoringApostrophes("'''", Constants.EN))
        assertNull(KamusSql.searchIgnoringApostrophes("`", Constants.MY))
        assertEquals(1, KamusSql.searchAttempts("'", Constants.EN, true).size)
    }

    @Test
    fun theApostropheStatementEscapesWhatTheUserTypes() {
        // Quotes that are not apostrophes (a double quote, a backslash) still must not break the statement.
        val sql = KamusSql.searchIgnoringApostrophes("o\"r x\\y", Constants.EN)
        assertNotNull(sql)
        run(sql!!)   // must be valid SQL
    }

    @Test
    fun onlyTheApostropheFormsTheSearchRemovesFromTheColumnOccurInTheDictionary() {
        // KamusSql removes ' ` and the curly right quote from the column. If the data ever contains another form
        // (left quote, acute accent, modifier letters), the column-side list there must grow, or those rows stay unfindable.
        val others = listOf(0x2018, 0x00B4, 0x02BC, 0x02BB).map { it.toChar() }

        for (column in listOf("melayu", "english")) {
            for (c in others) {
                val rows = db.createStatement().use { statement ->
                    statement.executeQuery("SELECT COUNT(*) FROM kamus WHERE instr($column, '$c') > 0").use { it.next(); it.getInt(1) }
                }
                assertEquals("$column contains U+%04X in $rows rows".format(c.code), 0, rows)
            }
        }
    }

    // ----------------------------------------------------------------------------- English

    @Test
    fun anEnglishPossessiveTypedWithAStraightApostropheFindsTheEntryWrittenWithAGrave() {
        assertTrue("a literal search finds nothing (the old behavior)", literal("gentlemen's agreement", Constants.EN).isEmpty())

        assertTrue(301 in withFallback("gentlemen's agreement", Constants.EN))
    }

    @Test
    fun anEnglishPossessiveTypedWithoutAnyApostropheFindsItToo() {
        assertTrue(literal("gentlemens agreement", Constants.EN).isEmpty())
        assertTrue(301 in withFallback("gentlemens agreement", Constants.EN))
    }

    @Test
    fun theSpellingAsStoredStillWorksDirectly() {
        assertTrue(301 in literal("gentlemen`s agreement", Constants.EN))
    }

    // ------------------------------------------------------------------------------- Malay

    @Test
    fun malayBidahWithoutTheApostropheFindsBidAh() {
        assertTrue("a literal search finds nothing (the old behavior)", 16346 !in literal("bidah", Constants.MY))

        assertTrue(16346 in withFallback("bidah", Constants.MY))
    }

    @Test
    fun aStraightApostropheTypedForACurlyOneFindsMiraj() {
        // id 5766 stores "Mi’Raj" with a typographic apostrophe; keyboards type a straight one.
        assertTrue(5766 !in literal("mi'raj", Constants.MY))

        assertTrue(5766 in withFallback("mi'raj", Constants.MY))
        assertTrue(5766 in withFallback("miraj", Constants.MY))
    }

    @Test
    fun malayWordsWithTheirApostropheStillMatchAsTyped() {
        assertTrue(16346 in literal("bid'ah", Constants.MY))
        assertTrue(5766 in literal("mi’raj", Constants.MY))
    }

    // ------------------------------------------------------------------------ never worse than before

    @Test
    fun aSearchThatAlreadyFindsRowsIsNeverChanged() {
        val words = db.createStatement().use { statement ->
            statement.executeQuery("SELECT english, melayu FROM kamus WHERE id % 410 = 3").use { results ->
                val out = ArrayList<Pair<String, String>>()
                while (results.next()) {
                    val en = results.getString(1)?.split(' ', ',')?.firstOrNull { it.length >= 3 && it.all(Char::isLetter) }
                    val my = results.getString(2)?.split(' ', ',')?.firstOrNull { it.length >= 3 && it.all(Char::isLetter) }
                    if (en != null && my != null) out.add(en to my)
                }
                out
            }
        }

        assertTrue("expected a sample of words, got ${words.size}", words.size >= 100)

        for ((en, my) in words) {
            assertEquals(en, literal(en, Constants.EN), withFallback(en, Constants.EN))
            assertEquals(my, literal(my, Constants.MY), withFallback(my, Constants.MY))
        }
    }

    @Test
    fun aQueryWithNoMatchEvenIgnoringApostrophesFindsNothing() {
        assertTrue(withFallback("zzqxjk", Constants.EN).isEmpty())
        assertTrue(withFallback("zzqxjk", Constants.MY).isEmpty())
    }
}
