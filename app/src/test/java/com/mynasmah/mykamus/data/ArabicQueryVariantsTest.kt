package com.mynasmah.mykamus.data

import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.utils.Constants
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.sqlite.SQLiteConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * The Arabic query fallback (Sprint 2): a query is looked up as typed; only when that finds nothing is its
 * plain spelling (no harakat, tatweel or invisible characters) tried. Checked on the real dictionary with
 * the app's real SQL.
 */
class ArabicQueryVariantsTest {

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

    /** The ids a single, literal lookup of [text] returns: what the app did before the fallback existed. */
    private fun literal(text: String, language: String = Constants.AR): List<Int> {
        val sql = KamusSql.search(text, language, sarafEnabled = true) ?: return emptyList()
        return db.createStatement().use { statement ->
            statement.executeQuery(sql).use { results ->
                val ids = ArrayList<Int>()
                while (results.next()) ids.add(results.getInt(1))
                ids
            }
        }
    }

    /** The same lookup the app does in `DatabaseHelper.getKamusData`: the statements in order, the first with rows wins. */
    private fun withFallback(text: String, language: String = Constants.AR): List<Int> {
        for (sql in KamusSql.searchAttempts(text, language, sarafEnabled = true)) {
            val ids = db.createStatement().use { statement ->
                statement.executeQuery(sql).use { results ->
                    val out = ArrayList<Int>()
                    while (results.next()) out.add(results.getInt(1))
                    out
                }
            }
            if (ids.isNotEmpty()) return ids
        }
        return emptyList()
    }

    // ---------------------------------------------------------------------------- variants

    @Test
    fun plainTextWithNothingToFoldHasOnlyTheTypedVariant() {
        assertEquals(listOf("كتاب"), KamusSql.queryVariants("كتاب", Constants.AR))
    }

    @Test
    fun aHamzaSpellingGetsItsFoldedSpellingAsAnExtraVariantButKeepsItsHamzaFirst() {
        assertEquals(listOf("أرسل", "ارسل"), KamusSql.queryVariants("أرسل", Constants.AR))   // hamza is not removed from the first two
        assertEquals(listOf("مدرسة", "مدرسه"), KamusSql.queryVariants("مدرسة", Constants.AR))
    }

    @Test
    fun vocalizedTextGetsItsPlainSpellingAsASecondVariant() {
        assertEquals(listOf("اَرْسَلَ", "ارسل"), KamusSql.queryVariants("اَرْسَلَ", Constants.AR))
        assertEquals(listOf("كِتَابٌ", "كتاب"), KamusSql.queryVariants("كِتَابٌ", Constants.AR))
        // plain spelling keeps the hamza, the folded spelling loses it
        assertEquals(listOf("أَرْسَلَ", "أرسل", "ارسل"), KamusSql.queryVariants("أَرْسَلَ", Constants.AR))
    }

    @Test
    fun tatweelAndInvisibleCharactersAreAlsoRemovedInTheSecondVariant() {
        val withTatweel = "ك" + 0x0640.toChar() + 0x0640.toChar() + "تاب"
        val withZeroWidthSpace = "كتاب" + 0x200B.toChar()

        assertEquals(listOf(withTatweel, "كتاب"), KamusSql.queryVariants(withTatweel, Constants.AR))
        assertEquals(listOf(withZeroWidthSpace, "كتاب"), KamusSql.queryVariants(withZeroWidthSpace, Constants.AR))
    }

    @Test
    fun otherLanguagesAreNeverRewritten() {
        assertEquals(listOf("Bid'Ah"), KamusSql.queryVariants("Bid'Ah", Constants.MY))
        assertEquals(listOf("water"), KamusSql.queryVariants("water", Constants.EN))
        // even Arabic letters with harakat typed on another page are left as typed
        assertEquals(listOf("كِتَابٌ"), KamusSql.queryVariants("كِتَابٌ", Constants.EN))
    }

    @Test
    fun textThatNormalizesToNothingKeepsOnlyTheTypedVariant() {
        val onlyMarks = String(charArrayOf(0x064E.toChar(), 0x0651.toChar()))   // fatha + shadda
        assertEquals(listOf(onlyMarks), KamusSql.queryVariants(onlyMarks, Constants.AR))
        assertEquals(listOf(""), KamusSql.queryVariants("", Constants.AR))
    }

    // ------------------------------------------------------------------ on the real dictionary

    @Test
    fun aVocalizedHeadwordWasNotFoundBeforeAndIsFoundNow() {
        // Entry 2 is "اَرْسَلَ".
        assertTrue("a literal lookup of vocalized text finds nothing (the old behavior)", literal("اَرْسَلَ").isEmpty())
        assertTrue(2 in withFallback("اَرْسَلَ"))
    }

    @Test
    fun theFallbackGivesTheSameRowsAsTypingThePlainSpelling() {
        assertEquals(literal("ارسل"), withFallback("اَرْسَلَ"))
        assertEquals(literal("كتاب"), withFallback("كِتَابٌ"))
    }

    @Test
    fun aQueryThatAlreadyFindsRowsIsNeverChanged() {
        // 200 plain headword tokens spread over the dictionary: the result with the fallback is exactly the old result.
        val tokens = db.createStatement().use { statement ->
            statement.executeQuery("SELECT arab_cari FROM kamus WHERE id % 390 = 7").use { results ->
                val out = ArrayList<String>()
                while (results.next()) results.getString(1)?.split(' ')?.firstOrNull { it.length >= 3 }?.let { out.add(it) }
                out
            }
        }

        assertTrue("expected about 200 tokens, got ${tokens.size}", tokens.size >= 150)

        for (token in tokens) {
            assertEquals(token, literal(token), withFallback(token))
        }
    }

    @Test
    fun aQueryThatFindsNothingEvenWhenNormalizedStillFindsNothing() {
        val nonsense = "ظظظظظظ"   // no dictionary word contains it

        assertTrue(literal(nonsense).isEmpty())
        assertTrue(withFallback(nonsense).isEmpty())
        assertTrue(withFallback("ظَظَظَظَظَظ").isEmpty())
    }

    @Test
    fun theFallbackRunsOnlyAsAFallback() {
        var calls = 0

        // The typed text finds something: the second variant must not be looked up at all.
        val found = KamusSql.firstNonEmpty("اَرْسَلَ", Constants.AR) { variant ->
            calls++
            if (variant == "اَرْسَلَ") listOf(1) else listOf(2)
        }

        assertEquals(listOf(1), found)
        assertEquals(1, calls)
    }

    @Test
    fun theNormalizerAndTheVariantsAgree() {
        for (text in listOf("اَرْسَلَ", "كِتَابٌ", "مُحَمَّد", "كتاب", "أَرْسَلَ", "مدرسة")) {
            val variants = KamusSql.queryVariants(text, Constants.AR)
            assertEquals(text, text, variants.first())
            assertEquals(text, ArabicNormalizer.normalize(text, ArabicNormalizer.Level.SEARCH), variants.last())
        }
    }

    @Test
    fun aHamzaTypedOnTheFirstLetterNowFindsEntriesSpelledWithAPlainAlef() {
        // The dictionary spells many headwords with a plain alef. Type each with a hamza on the first letter.
        val targets = db.createStatement().use { statement ->
            statement.executeQuery("SELECT id, arab_cari FROM kamus WHERE id % 97 = 11").use { results ->
                val out = ArrayList<Pair<Int, String>>()
                while (results.next()) {
                    val token = results.getString(2)?.split(' ')?.firstOrNull { it.length >= 4 && it.startsWith("ا") && it.all { c -> c in 'ء'..'ي' } }
                    if (token != null) out.add(results.getInt(1) to token)
                }
                out
            }
        }.take(30)

        assertTrue("expected a sample of entries, got ${targets.size}", targets.size >= 20)

        var literalHits = 0
        var fallbackHits = 0

        for ((id, token) in targets) {
            val typed = "أ" + token.substring(1)
            if (id in literal(typed)) literalHits++
            if (id in withFallback(typed)) fallbackHits++
        }

        println("SPRINT2-STAT hamza typed on the first letter, ${targets.size} entries: literal=$literalHits fallback=$fallbackHits")

        assertTrue("fallback found $fallbackHits of ${targets.size}", fallbackHits >= targets.size * 6 / 10)
        assertTrue("the fallback must not find fewer than the literal lookup ($fallbackHits < $literalHits)", fallbackHits >= literalHits)
    }
}
