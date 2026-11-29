package com.mynasmah.mykamus.core.text

import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.MINIMAL
import com.mynasmah.mykamus.core.text.ArabicNormalizer.Level.SEARCH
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
 * Runs the normalizer over every Arabic string of the real dictionary (opened read-only) to check
 * the properties that must hold for any input, and how it relates to the dictionary's own
 * `arab_cari` search column.
 */
class ArabicNormalizerDictionaryTest {

    companion object {

        private lateinit var db: Connection

        private lateinit var rows: List<Triple<Int, String, String>> // id, arab_cari, arab_ori

        @BeforeClass
        @JvmStatic
        fun load() {
            val file = File("src/main/assets/${Constants.DB_NAME}")
            assertTrue("Dictionary DB not found at ${file.absolutePath}", file.isFile)

            db = DriverManager.getConnection("jdbc:sqlite:${file.path}", SQLiteConfig().apply { setReadOnly(true) }.toProperties())

            rows = db.createStatement().use { statement ->
                statement.executeQuery("SELECT id, arab_cari, arab_ori FROM kamus").use { results ->
                    val out = ArrayList<Triple<Int, String, String>>()
                    while (results.next()) out.add(Triple(results.getInt(1), results.getString(2) ?: "", results.getString(3) ?: ""))
                    out
                }
            }
        }

        @AfterClass
        @JvmStatic
        fun close() = db.close()

        private val marks = Regex("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06DC\u06DF-\u06E4\u06E7\u06E8\u06EA-\u06ED\u0640]")
        private val folded = Regex("[\u0622\u0623\u0625\u0671\u0649\u0629\u0624\u0626]")
    }

    @Test
    fun theWholeDictionaryIsLoaded() {
        assertEquals(79016, rows.size)
    }

    @Test
    fun everyRowNormalizesWithoutErrorAndIdempotentlyAtBothLevels() {
        for ((id, cari, ori) in rows) {
            for (text in listOf(cari, ori)) {
                for (level in ArabicNormalizer.Level.values()) {
                    val once = ArabicNormalizer.normalize(text, level)
                    assertEquals("id $id $level", once, ArabicNormalizer.normalize(once, level))
                }
            }
        }
    }

    @Test
    fun noMarkSurvivesAndNoFoldedLetterSurvivesAtTheSearchLevel() {
        for ((id, cari, ori) in rows) {
            for (text in listOf(cari, ori)) {
                assertTrue("id $id has a mark after MINIMAL", !marks.containsMatchIn(ArabicNormalizer.normalize(text, MINIMAL)))
                val key = ArabicNormalizer.normalize(text, SEARCH)
                assertTrue("id $id has a mark after SEARCH", !marks.containsMatchIn(key))
                assertTrue("id $id has an unfolded letter after SEARCH", !folded.containsMatchIn(key))
            }
        }
    }

    @Test
    fun aVocalizedHeadwordHasTheSameSearchKeyAsItsOwnSearchColumnWhenThatColumnIsJustItWithoutHarakat() {
        var same = 0
        var different = 0

        for ((_, cari, ori) in rows) {
            if (ArabicNormalizer.normalize(ori, MINIMAL) == ArabicNormalizer.normalize(cari, MINIMAL)) same++ else different++
        }

        // Measured by the repository audit: arab_cari equals arab_ori without harakat in 31,316 of 79,016
        // rows; the other rows also carry the second Arabic column or were edited by hand.
        println("SPRINT0-STAT arab_ori(MINIMAL) == arab_cari(MINIMAL): $same rows, different: $different rows")
        assertTrue("Only $same rows agree", same >= 31_000)
    }

    @Test
    fun searchKeysCollapseSpellingVariantsAcrossTheDictionary() {
        val minimalKeys = rows.map { ArabicNormalizer.normalize(it.third, MINIMAL) }.toSet().size
        val searchKeys = rows.map { ArabicNormalizer.normalize(it.third, SEARCH) }.toSet().size

        println("SPRINT0-STAT distinct arab_ori: raw=${rows.map { it.third }.toSet().size} minimal=$minimalKeys search=$searchKeys")

        assertTrue(searchKeys <= minimalKeys)
    }
}
