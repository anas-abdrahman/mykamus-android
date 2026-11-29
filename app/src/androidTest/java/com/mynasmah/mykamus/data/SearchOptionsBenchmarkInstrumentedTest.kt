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
 * Sprint 2 benchmark of the options for a normalized Arabic search key, next to the current search, on
 * the device the test runs on (the numbers go into docs/architecture/SEARCH_BASELINE.md):
 *
 *  - current: the app's real search SQL on the bundled dictionary;
 *  - A, a key FILE: a small SQLite file with one normalized key per row, queried with `LIKE`;
 *  - B, keys IN MEMORY: an array of keys scanned in Kotlin.
 *
 * Results are logged under SPRINT2-BENCH. They come from emulators: indicative only, not real phones.
 */
@RunWith(AndroidJUnit4::class)
class SearchOptionsBenchmarkInstrumentedTest {

    private val tag = "SPRINT2-BENCH"

    private val queries = listOf("كتاب", "ماء", "ارسل", "علم", "مدرسه", "شرب", "تعلم", "بيت", "استقبال", "طالب")

    private class Row(val id: Int, val key: String)

    private fun median(values: List<Double>) = values.sorted()[values.size / 2]

    private fun timeMs(block: () -> Unit): Double {
        val start = System.nanoTime()
        block()
        return (System.nanoTime() - start) / 1_000_000.0
    }

    private fun usedMemoryBytes(): Long {
        repeat(3) { System.gc(); Thread.sleep(50) }
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }

    @Test
    fun compareTheCurrentSearchWithAKeyFileAndInMemoryKeys() {

        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val stamp = System.nanoTime()
        val dictionaryCopy = File(target.cacheDir, "bench_dictionary_$stamp.db")
        val keyFile = File(target.cacheDir, "bench_keys_$stamp.db")

        target.assets.open(Constants.DB_NAME).use { input -> dictionaryCopy.outputStream().use { input.copyTo(it) } }

        val dictionary = SQLiteDatabase.openDatabase(dictionaryCopy.path, null, SQLiteDatabase.OPEN_READONLY)
        var keys: SQLiteDatabase? = null

        try {
            Log.i(tag, "sdk=${Build.VERSION.SDK_INT} sqlite device run, ${queries.size} queries, median of 5 runs each")

            // ---------------------------------------------------------------- current search
            val currentMs = queries.map { word ->
                val sql = KamusSql.search(word, Constants.AR, sarafEnabled = true)!!
                median((1..5).map { timeMs { dictionary.rawQuery(sql, null).use { c -> while (c.moveToNext()) { } } } })
            }
            Log.i(tag, "current: avg of medians = ${"%.1f".format(currentMs.average())} ms (${currentMs.joinToString { "%.0f".format(it) }})")

            // ------------------------------------------------------- option A: build the key file
            val buildMs = timeMs {
                val rows = ArrayList<Row>(80_000)
                dictionary.rawQuery("SELECT id, arab_cari FROM kamus ORDER BY id", null).use { c ->
                    while (c.moveToNext()) rows.add(Row(c.getInt(0), ArabicNormalizer.normalize(c.getString(1) ?: "", ArabicNormalizer.Level.SEARCH)))
                }

                keys = SQLiteDatabase.openOrCreateDatabase(keyFile, null)
                keys!!.execSQL("CREATE TABLE k (id INTEGER PRIMARY KEY, key TEXT NOT NULL)")
                keys!!.beginTransaction()
                try {
                    val insert = keys!!.compileStatement("INSERT INTO k (id, key) VALUES (?, ?)")
                    for (row in rows) {
                        insert.clearBindings()
                        insert.bindLong(1, row.id.toLong())
                        insert.bindString(2, row.key)
                        insert.executeInsert()
                    }
                    keys!!.setTransactionSuccessful()
                } finally {
                    keys!!.endTransaction()
                }
            }
            val fileKb = keyFile.length() / 1024
            Log.i(tag, "A key file: build (read + normalize + insert 79016 rows) = ${"%.0f".format(buildMs)} ms, file = $fileKb KB")

            val rankedSql = "SELECT id FROM k WHERE key LIKE ? " +
                    "ORDER BY CASE WHEN key = ? THEN 1 WHEN key LIKE ? THEN 3 WHEN key LIKE ? THEN 4 ELSE 5 END, id LIMIT 30"

            val keyFileMs = queries.map { word ->
                val q = ArabicNormalizer.normalize(word, ArabicNormalizer.Level.SEARCH)
                val args = arrayOf("%$q%", q, "$q%", "% $q%")
                median((1..5).map { timeMs { keys!!.rawQuery(rankedSql, args).use { c -> while (c.moveToNext()) { } } } })
            }
            Log.i(tag, "A key file query: avg of medians = ${"%.1f".format(keyFileMs.average())} ms (${keyFileMs.joinToString { "%.0f".format(it) }})")

            // --------------------------------------------- option B: keys in memory (from the file)
            val before = usedMemoryBytes()
            var ids = IntArray(0)
            var memoryKeys = arrayOf<String>()

            val loadMs = timeMs {
                val count = keys!!.rawQuery("SELECT COUNT(*) FROM k", null).use { it.moveToFirst(); it.getInt(0) }
                ids = IntArray(count)
                memoryKeys = Array(count) { "" }
                keys!!.rawQuery("SELECT id, key FROM k ORDER BY id", null).use { c ->
                    var i = 0
                    while (c.moveToNext()) { ids[i] = c.getInt(0); memoryKeys[i] = c.getString(1); i++ }
                }
            }
            val after = usedMemoryBytes()
            Log.i(tag, "B in memory: load from the key file = ${"%.0f".format(loadMs)} ms, heap growth about ${(after - before) / 1024} KB (approximate)")

            val memoryMs = queries.map { word ->
                val q = ArabicNormalizer.normalize(word, ArabicNormalizer.Level.SEARCH)
                median((1..5).map { timeMs { scan(ids, memoryKeys, q) } })
            }
            Log.i(tag, "B in memory query: avg of medians = ${"%.1f".format(memoryMs.average())} ms (${memoryMs.joinToString { "%.0f".format(it) }})")

            // The two options must agree with each other (they implement the same tiers).
            val q = ArabicNormalizer.normalize("ارسل", ArabicNormalizer.Level.SEARCH)
            val fromFile = keys!!.rawQuery(rankedSql, arrayOf("%$q%", q, "$q%", "% $q%")).use { c ->
                val out = ArrayList<Int>(); while (c.moveToNext()) out.add(c.getInt(0)); out
            }
            assertEquals(fromFile.toSet().size, fromFile.size)
            assertTrue("expected results for a common word", fromFile.isNotEmpty() && scan(ids, memoryKeys, q).isNotEmpty())
        } finally {
            keys?.close()
            dictionary.close()
            dictionaryCopy.delete()
            keyFile.delete()
        }
    }

    /** Same tiers as the SQL of option A: equal, word start, word anywhere after a space, substring. */
    private fun scan(ids: IntArray, keys: Array<String>, q: String): List<Int> {
        val scored = ArrayList<Long>()
        for (i in keys.indices) {
            val key = keys[i]
            val tier = when {
                key == q -> 1
                key.startsWith(q) -> 3
                key.contains(" $q") -> 4
                key.contains(q) -> 5
                else -> 0
            }
            if (tier > 0) scored.add(tier.toLong() * 1_000_000L + ids[i])
        }
        scored.sort()
        return scored.take(30).map { (it % 1_000_000L).toInt() }
    }
}
