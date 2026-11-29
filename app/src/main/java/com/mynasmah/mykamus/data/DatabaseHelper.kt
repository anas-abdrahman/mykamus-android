package com.mynasmah.mykamus.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Created by ANAS on 29/01/19.
 */

@Singleton
class DatabaseHelper @Inject constructor(@ApplicationContext private val context: Context) {

    private val databaseFile: String = context.getDatabasePath(Constants.DB_NAME).path

    private companion object {
        const val TAG = "DatabaseHelper"
    }

    /**
     * One read-only connection shared by every lookup. SQLiteDatabase is thread-safe, and opening
     * a new connection per keystroke (as this class used to) leaked file handles, since closing the
     * SQLiteOpenHelper never closed connections opened with SQLiteDatabase.openDatabase.
     */
    @Volatile
    private var dictionary: SQLiteDatabase? = null

    private fun database(): SQLiteDatabase {

        dictionary?.let { if (it.isOpen) return it }

        synchronized(this) {

            dictionary?.let { if (it.isOpen) return it }

            return SQLiteDatabase
                    .openDatabase(databaseFile, null, SQLiteDatabase.OPEN_READONLY)
                    .also { dictionary = it }
        }
    }

    private fun closeDictionary() {
        synchronized(this) {
            dictionary?.close()
            dictionary = null
        }
    }

    fun getKamusData(word: String, language: String): List<Kamus> {

        val isSarafEnable = language == Constants.AR &&
                PreferenceManager.getDefaultSharedPreferences(context).getBoolean(Constants.SARAF_ENABLE, true)

        // The typed text first; only when it finds nothing, the fallbacks (plain Arabic spelling, apostrophes
        // ignored for Malay and English). See KamusSql.searchAttempts.
        for (sql in KamusSql.searchAttempts(word, language, isSarafEnable)) {
            val rows = queryKamus(sql)
            if (rows.isNotEmpty()) return rows
        }

        return emptyList()
    }


    fun getKamusSuggestion(text: String, language: String): List<Suggestion> {

        return querySuggestion(text, language)
    }

    /**
     * Copies the bundled dictionary DB out of the APK. Written to a temp file and renamed at the
     * end, so an interrupted copy can never leave a truncated DB that looks like a valid one.
     */
    fun databaseExists(): Boolean = File(databaseFile).exists()

    /**
     * Makes sure the bundled dictionary is on disk, copying it on the very first run. Safe to call
     * repeatedly and from several threads (a rotation during the first-run copy used to start a
     * second copy into the same temp file).
     */
    @Synchronized
    fun ensureDatabase() {
        if (databaseExists()) return

        try {
            copyDatabase()
        } catch (e: IOException) {
            Log.e(TAG, "Could not copy the dictionary out of the APK", e)
            throw e
        }
    }

    private fun copyDatabase() {

        val target = File(databaseFile)
        val temp = File("$databaseFile.tmp")

        // Never leave a connection open on the file that is about to be replaced.
        closeDictionary()

        context.assets.open(Constants.DB_NAME).use { input ->
            FileOutputStream(temp).use { output ->
                input.copyTo(output, 64 * 1024)
                output.flush()
            }
        }

        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("Could not move database into place: $target")
        }
    }

    private fun querySuggestion(text: String, language: String): List<Suggestion> =
            KamusSql.firstNonEmpty(text, language) { variant -> suggestionsFor(variant, language) }

    private fun suggestionsFor(text: String, language: String): List<Suggestion> {

        val sql = KamusSql.suggestions(text, language) ?: return emptyList()

        try {

            val db = database()

            val prefixMatches = db.firstColumn(sql.prefixMatch).map { Suggestion(it) }
            val containsMatches = db.firstColumn(sql.containsMatch).map { Suggestion(it) }

            val queryWords = text.split("\\s+".toRegex())

            prefixMatches.forEach {

                val words = it.body.split("\\s+".toRegex())

                // A multi-word query ('TEXT TEXT...') is completed to as many words as were typed.
                it.body = if (words.size > 2) words.take(queryWords.size).joinToString(" ") else words[0]

                it.suggestion = ubahReg(it.suggestion)
            }

            containsMatches.forEach {
                it.suggestion = ubahReg(it.suggestion.getFirst(text))
            }

            return removeDuplicates((prefixMatches + containsMatches).toMutableList())

        } catch (e: Exception) {
            Log.w(TAG, "Suggestion lookup failed", e)
            return emptyList()
        }
    }

    /** First column of every row, as strings. The cursor is always closed. */
    private fun SQLiteDatabase.firstColumn(sql: String): List<String> {

        rawQuery(sql, null).use { cursor ->

            val values = ArrayList<String>(cursor.count)

            while (cursor.moveToNext()) {
                values.add(cursor.getString(0).orEmpty())
            }

            return values
        }
    }

    private fun String.getFirst(text: String): String {

        var contentsString = ""
        val split = split(" ")

        split.forEach { if (it.contains(text))  contentsString = it }

        return if (contentsString.contains(text)) { contentsString } else { "" }

    }

    fun ubahUncode(paramString: String): String {

        var strChar = ""

        for (i in 0 until paramString.length) {

            val code = paramString[i]

            strChar += if (code == ':' || code == '-' || code == ',') {
                ""
            } else {
                code
            }
        }

        return strChar
    }

    fun ubahReg(paramString: String): String {

        return when {

            paramString.contains(".") -> paramString.substringBefore(".")
            paramString.contains(",") -> paramString.substringBefore(",")
            paramString.contains("،") -> paramString.substringBefore("،")
            paramString.contains("-") -> paramString.substringBefore("-")
            paramString.contains("=") -> paramString.substringBefore("=")
            paramString.contains("|") -> paramString.substringBefore("|")
            paramString.contains("+") -> paramString.substringBefore("+")
            paramString.contains(":") -> paramString.substringBefore(":")
            paramString.contains(";") -> paramString.substringBefore(";")
            paramString.contains("/") -> paramString.substringBefore("/")
            paramString.contains("(") -> paramString.substringBefore("(")
            paramString.contains(")") -> paramString.substringBefore(")")
            paramString.contains("[") -> paramString.substringBefore("[")
            paramString.contains("]") -> paramString.substringBefore("]")
            paramString.contains("{") -> paramString.substringBefore("{")
            paramString.contains("}") -> paramString.substringBefore("}")
            paramString.contains("<") -> paramString.substringBefore("<")
            paramString.contains(">") -> paramString.substringBefore(">")

            else -> paramString
        }

    }

    private fun queryKamus(sql: String): List<Kamus> {

        try {

            database().rawQuery(sql, null).use { cursor ->

                val kamusList = ArrayList<Kamus>(cursor.count)

                while (cursor.moveToNext()) {

                    val kamus = Kamus()

                    kamus.id = cursor.getInt(0)
                    kamus.arab_0 = cursor.getString(1)
                    kamus.arab_1 = cursor.getString(2)
                    kamus.arab_2 = cursor.getString(3).orEmpty().ifEmpty { " -- " }
                    kamus.melayu = cursor.getString(4)
                    kamus.english = cursor.getString(5).orEmpty().ifEmpty { " -- " }

                    kamusList.add(kamus)
                }

                return kamusList
            }

        } catch (e: Exception) {
            Log.w(TAG, "Dictionary lookup failed", e)
            return emptyList()
        }
    }

    private fun removeDuplicates(duplicates: MutableList<Suggestion>): MutableList<Suggestion> {

        val listDuplicate = mutableListOf<String>()
        val listClear = mutableListOf<Suggestion>()

        duplicates.forEach {

            if (!listDuplicate.contains(it.body)) {
                listDuplicate.add(it.body)
            }

        }

        listDuplicate.forEach {
            if (it != "") listClear.add(Suggestion(it))
        }

        listClear.sortBy {
            it.suggestion.length
        }

        return listClear
    }

}
