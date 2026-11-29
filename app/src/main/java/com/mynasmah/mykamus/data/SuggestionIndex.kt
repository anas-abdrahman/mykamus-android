package com.mynasmah.mykamus.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.preference.PreferenceManager
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.mynasmah.mykamus.BuildConfig
import com.mynasmah.mykamus.utils.Constants
import com.mynasmah.mykamus.utils.lucene.DictionaryFile
import com.mynasmah.mykamus.utils.lucene.Indexer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.lucene.index.IndexWriterConfig
import org.apache.lucene.search.spell.SpellChecker
import org.apache.lucene.store.FSDirectory
import org.lukhnos.portmobile.file.Paths
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Lucene spell-checker behind "Did you mean :" on the no-result screen, one index per language.
 *
 * Building an index from the word lists takes several seconds, so it is done once and kept on disk:
 *  - An index is only trusted when its `READY` marker matches this app version, so a half-written
 *    index (process killed mid-build) is never read. It is built in a temporary folder and renamed
 *    into place, which is atomic.
 *  - Every later launch just opens the existing index, which is nearly instant.
 *  - It lives here, not in a Fragment, so rotating the screen no longer restarts the work.
 *
 * Suggestions are a convenience: any failure is logged and the feature stays off for that language
 * instead of crashing the app.
 */
@Singleton
class SuggestionIndex @Inject constructor(@ApplicationContext private val context: Context) : SpellSuggestions {

    private companion object {
        const val TAG = "SuggestionIndex"

        /** Bump when the way an index is built changes, to force a rebuild. */
        const val FORMAT = 1

        const val READY_FILE = "READY"
        const val MAX_SUGGESTIONS = 15

        // Left behind by the old per-fragment indexing: its index folders and "indexing finished" flags.
        val LEGACY_DIRS = listOf("suggestion_ar", "suggestion_my", "suggestion_en")
        val LEGACY_PREFS = listOf("exception_suggestion_arab", "exception_suggestion_melayu", "exception_suggestion_english")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = HashMap<String, Job>()
    private val ready = ConcurrentHashMap<String, SpellChecker>()
    private val legacyCleaned = AtomicBoolean(false)

    /** noBackupFilesDir: rebuildable data must stay out of Auto Backup. */
    private val indexRoot: File by lazy { File(context.noBackupFilesDir, "suggestion-index") }

    /**
     * An index is current for one app version: shipping a new version (which is when the word
     * lists can change) rebuilds it once.
     */
    private val stamp: String get() = "$FORMAT:${BuildConfig.VERSION_CODE}"

    /** Starts opening (or, the first time, building) the index for [language]. Safe to call repeatedly. */
    @Synchronized
    override fun prepare(language: String) {

        if (jobs.containsKey(language)) return

        jobs[language] = scope.launch {

            cleanUpLegacy()

            openOrBuild(language)?.let { ready[language] = it }
        }
    }

    /**
     * Words close to [word] in [language]; empty while the index is not ready yet (the first
     * launch after install), so the screen never waits on it.
     */
    override suspend fun suggest(language: String, word: String): List<String> {

        val checker = ready[language] ?: return emptyList()

        return withContext(Dispatchers.IO) {
            try {
                checker.suggestSimilar(word, MAX_SUGGESTIONS).toList()
            } catch (e: IOException) {
                Log.w(TAG, "Suggestion lookup failed for $language", e)
                emptyList()
            }
        }
    }

    private fun openOrBuild(language: String): SpellChecker? {

        val dictionary = dictionaryAsset(language) ?: return null
        val dir = File(indexRoot, language)

        try {

            val start = SystemClock.elapsedRealtime()

            if (isCurrent(dir)) {
                try {
                    return open(dir).also { logTime(language, "opened", start) }
                } catch (e: IOException) {
                    Log.w(TAG, "Existing $language index is unreadable, rebuilding", e)
                }
            }

            return build(dictionary, dir).also { logTime(language, "built", start) }

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Could not prepare the $language suggestion index", e)
            FirebaseCrashlytics.getInstance().recordException(e)
            return null
        }
    }

    private fun isCurrent(dir: File): Boolean =
            try {
                File(dir, READY_FILE).readText() == stamp
            } catch (e: IOException) {
                false
            }

    private fun open(dir: File): SpellChecker = SpellChecker(FSDirectory.open(Paths.get(dir.path)))

    private fun build(dictionary: String, dir: File): SpellChecker {

        val temp = File(dir.parentFile, dir.name + ".tmp")

        temp.deleteRecursively()
        if (!temp.mkdirs()) throw IOException("Could not create $temp")

        FSDirectory.open(Paths.get(temp.path)).use { directory ->

            val checker = SpellChecker(directory)

            context.assets.open(dictionary).use { stream ->
                checker.indexDictionary(
                        DictionaryFile(InputStreamReader(stream, Charsets.UTF_8)),
                        IndexWriterConfig(Indexer.analyzer),
                        false
                )
            }

            checker.close()
        }

        // Written last: its presence is what marks the index as complete.
        File(temp, READY_FILE).writeText(stamp)

        dir.deleteRecursively()
        if (!temp.renameTo(dir)) throw IOException("Could not move the index into place: $dir")

        return open(dir)
    }

    private fun dictionaryAsset(language: String): String? = when (language) {
        Constants.AR -> Constants.FILE_TXT_ARAB
        Constants.MY -> Constants.FILE_TXT_MELAYU
        Constants.EN -> Constants.FILE_TXT_ENGLISH
        else -> null
    }

    /** Removes what the old, per-fragment indexing left behind. Runs once per process. */
    private fun cleanUpLegacy() {

        if (!legacyCleaned.compareAndSet(false, true)) return

        LEGACY_DIRS.forEach { context.getDatabasePath(it).deleteRecursively() }

        val prefs = PreferenceManager.getDefaultSharedPreferences(context)

        if (LEGACY_PREFS.any { prefs.contains(it) }) {
            prefs.edit().apply { LEGACY_PREFS.forEach { remove(it) } }.apply()
        }
    }

    private fun logTime(language: String, what: String, start: Long) {
        if (BuildConfig.DEBUG) {
            Log.i(TAG, "$language index $what in ${SystemClock.elapsedRealtime() - start} ms")
        }
    }
}
