package com.mynasmah.mykamus.data

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the saved lists (bookmarks, history) are kept, as text. SharedPreferences in the app and a
 * plain map in tests, so the repositories run on the JVM.
 */
interface TextStorage {

    fun read(key: String): String?

    fun write(key: String, value: String)
}

/** The file the app has always used for these lists: "KAMUS_APP". Do not rename it, see [JsonList]. */
@Singleton
class PrefsTextStorage @Inject constructor(@ApplicationContext context: Context) : TextStorage {

    private val prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE)

    override fun read(key: String): String? = prefs.getString(key, null)

    override fun write(key: String, value: String) {
        prefs.edit { putString(key, value) }
    }
}

/**
 * One saved list: a JSON array that Gson writes from the model's field names. That text is what
 * every earlier version of the app left on users' phones, so both the key and the field names are
 * the saved-data format (KamusPersistenceTest pins the names).
 */
internal class JsonList<T : Any>(
        private val storage: TextStorage,
        private val key: String,
        private val arrayType: Class<Array<T>>
) {

    private val gson = Gson()

    /** The saved items, or an empty list when nothing is saved yet or the text is unreadable. */
    fun load(): List<T> {

        val json = storage.read(key) ?: return emptyList()

        return try {
            gson.fromJson(json, arrayType)?.filterNotNull().orEmpty()
        } catch (e: JsonParseException) {
            // Unreadable text is dropped; the next save replaces it.
            emptyList()
        }
    }

    fun save(items: List<T>) = storage.write(key, gson.toJson(items))
}
