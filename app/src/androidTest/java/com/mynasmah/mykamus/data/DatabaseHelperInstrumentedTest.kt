package com.mynasmah.mykamus.data

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.utils.Constants
import android.os.Build
import android.util.Log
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
 * `ensureDatabase()` copies the downloaded dictionary into the app's `databases/` directory if it is not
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
        installTestPack(target)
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

    @Test
    fun anApostropheTypedStraightFindsEntriesWrittenWithOtherApostrophes() {
        // id 301 is "Gentlemen`S Agreement" (a grave accent), id 16346 "Bid'Ah", id 5766 "Mi’Raj" (a curly apostrophe).
        assertTrue(literal("gentlemen's agreement", Constants.EN).isEmpty())
        assertTrue(helper.getKamusData("gentlemen's agreement", Constants.EN).any { it.id == 301 })

        assertTrue(helper.getKamusData("bidah", Constants.MY).any { it.id == 16346 })
        assertTrue(helper.getKamusData("mi'raj", Constants.MY).any { it.id == 5766 })
    }

    @Test
    fun reportWhatAMissAndAFallbackHitCost() {
        // Median of 5 calls of the real data layer. A miss runs every attempt; the figures are indicative (emulator).
        fun median(language: String, word: String): Pair<Double, Int> {
            var rows = 0
            val times = (1..5).map {
                val start = System.nanoTime()
                rows = helper.getKamusData(word, language).size
                (System.nanoTime() - start) / 1_000_000.0
            }
            return times.sorted()[2] to rows
        }

        val cases = listOf(
                Triple(Constants.AR, "كتاب", "hit as typed"),
                Triple(Constants.AR, "اَرْسَلَ", "Arabic fallback hit"),
                Triple(Constants.AR, "ظظظظظظ", "Arabic miss (3 attempts)"),
                Triple(Constants.EN, "water", "English hit as typed"),
                Triple(Constants.EN, "gentlemen's agreement", "English apostrophe fallback hit"),
                Triple(Constants.EN, "zzqxjk", "English miss (2 attempts)"),
                Triple(Constants.MY, "bidah", "Malay apostrophe fallback hit"),
                Triple(Constants.MY, "zzqxjk", "Malay miss (2 attempts)")
        )

        for ((language, word, label) in cases) {
            val (ms, rows) = median(language, word)
            Log.i("SPRINT3-BENCH", "sdk=${Build.VERSION.SDK_INT} $label [$language '$word']: rows=$rows median=${"%.1f".format(ms)} ms")
        }
    }
}
