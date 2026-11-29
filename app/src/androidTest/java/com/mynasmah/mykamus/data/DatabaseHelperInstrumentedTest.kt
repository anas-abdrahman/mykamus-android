package com.mynasmah.mykamus.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.utils.Constants
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app's real data layer (`DatabaseHelper`) on a device: the Arabic query fallback of Sprint 2,
 * end to end (copy of the bundled dictionary, the preferences, the platform's SQLite).
 *
 * `ensureDatabase()` copies the bundled dictionary into the app's `databases/` directory if it is not
 * there yet, exactly as the app does on first run. The instrumented-test runner removes the app (and
 * that copy) when it finishes.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseHelperInstrumentedTest {

    private val target = InstrumentationRegistry.getInstrumentation().targetContext

    private val helper = DatabaseHelper(target)

    private var direct: SQLiteDatabase? = null

    @Before
    fun prepare() {
        helper.ensureDatabase()
        direct = SQLiteDatabase.openDatabase(target.getDatabasePath(Constants.DB_NAME).path, null, SQLiteDatabase.OPEN_READONLY)
    }

    @After
    fun release() {
        direct?.close()
    }

    /** The ids of ONE literal lookup of [text], what the app returned before the fallback existed. */
    private fun literal(text: String, language: String): List<Int> {
        val sql = KamusSql.search(text, language, sarafEnabled = true) ?: return emptyList()
        return direct!!.rawQuery(sql, null).use { cursor ->
            val ids = ArrayList<Int>()
            while (cursor.moveToNext()) ids.add(cursor.getInt(0))
            ids
        }
    }

    @Test
    fun aVocalizedArabicQueryFindsItsEntryThroughTheFallback() {
        assertTrue("the literal lookup finds nothing (the old behavior)", literal("اَرْسَلَ", Constants.AR).isEmpty())

        val rows = helper.getKamusData("اَرْسَلَ", Constants.AR)

        assertTrue(rows.any { it.id == 2 })
    }

    @Test
    fun theFallbackGivesTheSameRowsAsTypingThePlainSpelling() {
        assertEquals(
                helper.getKamusData("ارسل", Constants.AR).map { it.id },
                helper.getKamusData("اَرْسَلَ", Constants.AR).map { it.id }
        )
    }

    @Test
    fun queriesThatAlreadyFindRowsAreUnchangedInContentAndOrder() {
        val cases = listOf(
                Constants.AR to "كتاب", Constants.AR to "ماء", Constants.AR to "ارسل", Constants.AR to "أرسل",
                Constants.AR to "مدرسه", Constants.MY to "air", Constants.EN to "water", Constants.EN to "book"
        )

        for ((language, word) in cases) {
            assertEquals("$language $word", literal(word, language), helper.getKamusData(word, language).map { it.id })
        }
    }

    @Test
    fun englishAndMalayAreNeverRewritten() {
        assertEquals(30, helper.getKamusData("water", Constants.EN).size)
        // Arabic letters with harakat typed on the English page still find nothing there.
        assertTrue(helper.getKamusData("اَرْسَلَ", Constants.EN).isEmpty())
    }

    @Test
    fun autocompleteAlsoUnderstandsVocalizedInput() {
        assertTrue(helper.getKamusSuggestion("اَرْسَ", Constants.AR).isNotEmpty())
        assertEquals(
                helper.getKamusSuggestion("ارس", Constants.AR).map { it.body },
                helper.getKamusSuggestion("اَرْسَ", Constants.AR).map { it.body }
        )
    }
}
