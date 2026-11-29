package com.mynasmah.mykamus.data

import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mynasmah.mykamus.core.text.ArabicNormalizer
import com.mynasmah.mykamus.utils.Constants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Facts about the platform's SQLite on the device the tests run on, and the app's existing dictionary
 * search on that platform. Results are written to logcat under the tags SPRINT1-PROBE and SPRINT1-TIMING
 * (the numbers go into the Sprint 1 report). Timings from an emulator are indicative only.
 */
@RunWith(AndroidJUnit4::class)
class PlatformSqliteInstrumentedTest {

    private val probeTag = "SPRINT1-PROBE"
    private val timingTag = "SPRINT1-TIMING"

    @Test
    fun reportSqliteVersionAndOptionalFeatures() {

        val db = SQLiteDatabase.create(null)   // in memory

        try {
            val version = db.rawQuery("SELECT sqlite_version()", null).use { it.moveToFirst(); it.getString(0) }
            Log.i(probeTag, "sdk=${Build.VERSION.SDK_INT} release=${Build.VERSION.RELEASE} abi=${Build.SUPPORTED_ABIS.first()} sqlite=$version")

            val options = db.rawQuery("PRAGMA compile_options", null).use { cursor ->
                generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }.toList()
            }
            Log.i(probeTag, "compile_options(fts/json/icu/unicode)=" + options.filter { o -> listOf("FTS", "JSON", "ICU", "UNICODE").any { o.contains(it) } })

            val probes = linkedMapOf(
                    "fts3" to "CREATE VIRTUAL TABLE p_fts3 USING fts3(x)",
                    "fts4" to "CREATE VIRTUAL TABLE p_fts4 USING fts4(x)",
                    "fts5" to "CREATE VIRTUAL TABLE p_fts5 USING fts5(x)",
                    "fts5_trigram" to "CREATE VIRTUAL TABLE p_tri USING fts5(x, tokenize='trigram')",
                    "json1" to "SELECT json_extract('{\"a\":1}', '\$.a')"
            )

            for ((name, sql) in probes) {
                val result = try {
                    db.rawQuery(sql, null).use { it.moveToFirst() }   // DDL statements also run through rawQuery
                    "yes"
                } catch (e: Exception) {
                    "no (${e.javaClass.simpleName}: ${e.message?.take(70)})"
                }
                Log.i(probeTag, "feature $name = $result")
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun theBundledDictionaryAnswersTheAppsSearchSqlOnThisPlatform() {

        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val copy = File(target.cacheDir, "dictionary_probe_${System.nanoTime()}.db")

        // A COPY of the bundled asset, opened read-only: the app's own database is never touched.
        target.assets.open(Constants.DB_NAME).use { input -> copy.outputStream().use { input.copyTo(it) } }

        val db = SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY)

        try {
            val rows = db.rawQuery("SELECT COUNT(*) FROM kamus", null).use { it.moveToFirst(); it.getInt(0) }
            assertEquals(79016, rows)

            // language, word, whether it must find something
            val cases = listOf(
                    Triple(Constants.EN, "water", true),
                    Triple(Constants.EN, "book", true),
                    Triple(Constants.MY, "air", true),
                    Triple(Constants.AR, "ماء", true),
                    Triple(Constants.AR, "كتاب", true),
                    Triple(Constants.AR, "ارسل", true),
                    Triple(Constants.AR, "أرسل", true),
                    Triple(Constants.AR, "مدرسه", false),                 // recorded, not asserted
                    Triple(Constants.AR, "اَرْسَلَ", false),              // vocalized input: recorded, not asserted
                    Triple(Constants.EN, "wa", true)                      // two characters: smaller page
            )

            for ((language, word, mustFind) in cases) {

                val sql = KamusSql.search(word, language, sarafEnabled = true)!!

                val timings = (1..5).map {
                    val start = System.nanoTime()
                    val count = db.rawQuery(sql, null).use { cursor -> var n = 0; while (cursor.moveToNext()) n++; n }
                    (System.nanoTime() - start) / 1_000_000.0 to count
                }

                val median = timings.map { it.first }.sorted()[timings.size / 2]
                val found = timings.first().second

                Log.i(timingTag, "sdk=${Build.VERSION.SDK_INT} $language '$word': rows=$found median=${"%.1f".format(median)} ms (5 runs)")

                if (mustFind) assertTrue("$language '$word' found nothing", found > 0)
                assertTrue("a search page never exceeds 30 rows", found <= 30)
            }
        } finally {
            db.close()
            copy.delete()
        }
    }

    @Test
    fun normalizingTheWholeDictionaryIsFastEnoughToDoOnTheFirstRun() {

        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val copy = File(target.cacheDir, "dictionary_norm_${System.nanoTime()}.db")
        target.assets.open(Constants.DB_NAME).use { input -> copy.outputStream().use { input.copyTo(it) } }

        val db = SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READONLY)

        try {
            val readStart = System.nanoTime()
            val rows = ArrayList<Pair<String, String>>(80_000)
            db.rawQuery("SELECT arab_cari, arab_ori FROM kamus", null).use { cursor ->
                while (cursor.moveToNext()) rows.add((cursor.getString(0) ?: "") to (cursor.getString(1) ?: ""))
            }
            val readMs = (System.nanoTime() - readStart) / 1_000_000

            var keyChars = 0L
            val normalizeStart = System.nanoTime()
            for ((cari, ori) in rows) {
                keyChars += ArabicNormalizer.normalize(cari, ArabicNormalizer.Level.SEARCH).length
                keyChars += ArabicNormalizer.normalize(ori, ArabicNormalizer.Level.SEARCH).length
            }
            val normalizeMs = (System.nanoTime() - normalizeStart) / 1_000_000

            Log.i(timingTag, "sdk=${Build.VERSION.SDK_INT} normalize ${rows.size} rows x 2 columns (SEARCH): read=$readMs ms normalize=$normalizeMs ms keyChars=$keyChars")

            assertEquals(79016, rows.size)
            assertTrue(keyChars > 0)
        } finally {
            db.close()
            copy.delete()
        }
    }
}
