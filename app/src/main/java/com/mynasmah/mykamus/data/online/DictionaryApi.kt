package com.mynasmah.mykamus.data.online

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.utils.Constants
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/** One correction published on the website after the version the app has. */
data class Change(
        val id: Int,
        val arabic: String,
        /** The related forms of the Arabic word. */
        val form: String,
        val malay: String,
        val english: String,
        /** The entry was removed (for example a duplicate merged into another one). */
        val hidden: Boolean
)

data class ChangesPage(val version: Long, val hasMore: Boolean, val changes: List<Change>)

/** One entry as the website sends it. */
data class ApiWord(val id: Int, val arabic: String, val form: String, val malay: String, val english: String) {

    /** The same shape as a row of the dictionary file, so the screens cannot tell the two apart. */
    fun toKamus(): Kamus = Kamus().also {
        it.id = id
        it.arab_0 = arabic
        it.arab_1 = arabic
        it.arab_2 = form.ifEmpty { " -- " }
        it.melayu = malay
        it.english = english.ifEmpty { " -- " }
    }
}

/** A word a person has verified as related to another, and what it is to that one ("synonym", "feminine"...). */
data class RelatedWord(val relation: String, val word: ApiWord)

/** What the website knows around one word: its verified related words, and where to suggest a correction if it takes any. */
data class Related(val words: List<RelatedWord> = emptyList(), val suggestUrl: String? = null)

/**
 * The website's public dictionary API. Every call blocks (run it off the main thread) and throws [IOException] when the
 * server cannot be reached or gives something else than expected.
 */
@Singleton
class DictionaryApi internal constructor(private val website: String) {

    @Inject
    constructor() : this(Constants.WEB)

    fun search(query: String, language: String, limit: Int): List<ApiWord> {
        val code = languageCode(language) ?: return emptyList()
        return parseWords(text("api/v1/search?query=${encode(query)}&language=$code&limit=$limit", SEARCH_TIMEOUT))
    }

    fun suggest(query: String, language: String, limit: Int): List<String> {
        val code = languageCode(language) ?: return emptyList()
        return parseSuggestions(text("api/v1/suggest?query=${encode(query)}&language=$code&limit=$limit", SUGGEST_TIMEOUT))
    }

    fun words(ids: List<Int>): List<ApiWord> =
            parseWords(text("api/v1/words?ids=${ids.joinToString(",")}", SEARCH_TIMEOUT))

    /** Only relations someone has verified; words that merely share a translation are not among them. */
    fun related(id: Int): Related {
        val found = parseRelated(text("api/v1/words/$id/related", SEARCH_TIMEOUT))
        // The app opens this address, so only the website's own are accepted.
        return found.copy(suggestUrl = found.suggestUrl?.takeIf { it.startsWith(website) })
    }

    fun changes(after: Long): ChangesPage = parseChanges(text("api/v1/changes?after=$after", SEARCH_TIMEOUT))

    /** Tells the reviewers that something looks wrong with the word [id]. Nothing about the sender goes with it. */
    fun report(id: Int, message: String) {
        val connection = open("api/v1/words/$id/report", SEARCH_TIMEOUT)
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")
        val body = JsonObject().apply { addProperty("message", message) }.toString()
        connection.outputStream.use { it.write(body.toByteArray()) }
        val status = connection.responseCode
        connection.disconnect()
        if (status != HttpURLConnection.HTTP_CREATED) throw IOException("The server answered $status")
    }

    /** Writes a file of the website to [sink], reporting the bytes so far and the total (-1 when the server does not say). */
    fun download(path: String, sink: java.io.OutputStream, progress: (Long, Long) -> Unit) {
        val connection = open(path, DOWNLOAD_TIMEOUT)
        try {
            val total = connection.contentLength.toLong()
            var done = 0L
            body(connection).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    sink.write(buffer, 0, read)
                    done += read
                    progress(done, total)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun text(path: String, timeoutMillis: Int): String {
        val connection = open(path, timeoutMillis)
        return body(connection).bufferedReader().use { it.readText() }
    }

    private fun open(path: String, timeoutMillis: Int): HttpURLConnection =
            (URL(website + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMillis
                readTimeout = timeoutMillis
                setRequestProperty("User-Agent", "MyKamus-Android")
            }

    private fun body(connection: HttpURLConnection): InputStream {
        val status = connection.responseCode
        if (status != HttpURLConnection.HTTP_OK) {
            connection.errorStream?.close()
            throw IOException("The server answered $status")
        }
        return connection.inputStream
    }

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

    internal companion object {

        private const val SEARCH_TIMEOUT = 10_000
        /** Short: the next suggestion waits for the one in flight. */
        private const val SUGGEST_TIMEOUT = 4_000
        private const val DOWNLOAD_TIMEOUT = 30_000

        fun languageCode(language: String): String? = when (language) {
            Constants.AR -> "ar"
            Constants.MY -> "ms"
            Constants.EN -> "en"
            else -> null
        }

        fun parseWords(json: String): List<ApiWord> = read(json) { root ->
            root.getAsJsonArray("results").map { apiWord(it.asJsonObject) }
        }

        fun parseRelated(json: String): Related = read(json) { root ->
            Related(
                    words = root.getAsJsonArray("results").map {
                        val related = it.asJsonObject
                        RelatedWord(related.string("relation"), apiWord(related.getAsJsonObject("word")))
                    },
                    suggestUrl = root.string("suggest_url").ifEmpty { null })
        }

        private fun apiWord(word: JsonObject) =
                ApiWord(word.get("id").asInt, word.string("arabic"), word.string("form"), word.string("malay"), word.string("english"))

        fun parseSuggestions(json: String): List<String> = read(json) { root ->
            root.getAsJsonArray("suggestions").map { it.asString }
        }

        fun parseChanges(json: String): ChangesPage = read(json) { root ->
            ChangesPage(
                    version = root.get("version").asLong,
                    hasMore = root.get("has_more").asBoolean,
                    changes = root.getAsJsonArray("results").map {
                        val change = it.asJsonObject
                        Change(change.get("id").asInt, change.string("arabic"), change.string("form"),
                                change.string("malay"), change.string("english"), change.get("hidden").asBoolean)
                    })
        }

        private fun JsonObject.string(name: String): String = get(name)?.takeUnless { it.isJsonNull }?.asString.orEmpty()

        private fun <T> read(json: String, block: (JsonObject) -> T): T = try {
            block(JsonParser.parseString(json).asJsonObject)
        } catch (e: RuntimeException) {
            throw IOException("Unexpected answer from the server", e)
        }
    }
}
