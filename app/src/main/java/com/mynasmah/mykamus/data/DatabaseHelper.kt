package com.mynasmah.mykamus.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import androidx.preference.PreferenceManager
import com.mynasmah.mykamus.data.linguistic.AndroidSqlDatabase
import com.mynasmah.mykamus.data.linguistic.SqlDatabase
import com.mynasmah.mykamus.data.model.Kamus
import com.mynasmah.mykamus.data.model.Suggestion
import com.mynasmah.mykamus.data.recovery.DictionaryDiagnosis
import com.mynasmah.mykamus.data.recovery.DictionaryIntegrity
import com.mynasmah.mykamus.data.recovery.DictionaryRecovery
import com.mynasmah.mykamus.data.recovery.ExceptionKind
import com.mynasmah.mykamus.data.recovery.FailureKind
import com.mynasmah.mykamus.data.recovery.FileFacts
import com.mynasmah.mykamus.data.recovery.NoRecoveryProbe
import com.mynasmah.mykamus.data.recovery.OsFileReplacer
import com.mynasmah.mykamus.data.recovery.RecoveryProbe
import com.mynasmah.mykamus.data.recovery.Verdict
import com.mynasmah.mykamus.data.recovery.checkReadable
import com.mynasmah.mykamus.utils.Constants
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.Optional
import java.util.concurrent.locks.ReentrantReadWriteLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Created by ANAS on 29/01/19.
 */

@Singleton
class DatabaseHelper internal constructor(private val context: Context, private val recovery: DictionaryRecovery) {

    /** The probe is `Optional`: only the debug build provides one (see di/RecoveryModule). */
    @Inject
    constructor(@ApplicationContext context: Context, probe: Optional<RecoveryProbe>) :
            this(context, newRecovery(context, probe.orElse(NoRecoveryProbe)))

    /** Without a probe: what the tests use. */
    constructor(context: Context) : this(context, Optional.empty())

    private val databaseFile: String = context.getDatabasePath(Constants.DB_NAME).path

    private companion object {
        const val TAG = "DatabaseHelper"

        /** After a failing run: at most one run after a cleanup and one after a replacement. */
        const val MAX_RETRIES = 2

        /** Free space wanted on top of the size of the dictionary before a replacement is started. */
        const val SPACE_MARGIN_BYTES = 4L * 1024 * 1024

        fun newRecovery(context: Context, probe: RecoveryProbe) = DictionaryRecovery(
                target = File(context.getDatabasePath(Constants.DB_NAME).path),
                openAsset = { OfflinePack.open(context) },
                replacer = OsFileReplacer(),
                probe = probe
        )
    }

    /**
     * Every lookup holds the READ lock from the moment it takes the connection until its cursor is closed. A recovery
     * takes the WRITE lock, so it waits for the lookups in flight, holds back new ones, and can close the shared
     * connection knowing nobody uses it (docs/architecture/SPRINT_4_PLAN.md, 6.1.4).
     */
    private val rwLock = ReentrantReadWriteLock()

    /** Serializes every replacement (first run and recovery), so lookups that fail together share one recovery. */
    private val replaceLock = Any()

    /** Raised after each completed replacement or cleanup: a lookup that started before it does not recover again. */
    @Volatile
    private var generation = 0

    /**
     * One connection shared by every lookup. SQLiteDatabase is thread-safe, and opening a new connection per
     * keystroke (as this class used to) leaked file handles, since closing the SQLiteOpenHelper never closed
     * connections opened with SQLiteDatabase.openDatabase.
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

    /** Closes the shared connection (it is opened again by the next lookup). The tests use it so no descriptor outlives a test. */
    internal fun close() {
        writing { closeDictionary() }
    }

    private inline fun <T> reading(block: () -> T): T {
        val lock = rwLock.readLock()
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }

    private inline fun <T> writing(block: () -> T): T {
        val lock = rwLock.writeLock()
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }

    /** What one search may still do about a failing dictionary: at most one cleanup and at most one replacement. */
    private class Incident {
        var cleaned = false
        var replaced = false
    }

    private sealed interface Step {
        data object Retry : Step
        data class Stop(val kind: FailureKind) : Step
    }

    private sealed interface Attempt {
        class Rows(val items: List<Kamus>) : Attempt
        class Broken(val kind: FailureKind) : Attempt
    }

    /** The rows of the search, or an empty list when it fails (kept for the callers that cannot tell the two apart). */
    fun getKamusData(word: String, language: String): List<Kamus> =
            (lookup(word, language) as? LookupResult.Found)?.items.orEmpty()

    /**
     * Searches the dictionary. A dictionary that cannot be read is [LookupResult.Failed], never [LookupResult.NotFound].
     * The typed text first; only when it finds nothing, the fallbacks (plain Arabic spelling, apostrophes ignored for
     * Malay and English). See KamusSql.searchAttempts.
     */
    fun lookup(word: String, language: String): LookupResult {

        val isSarafEnable = language == Constants.AR &&
                PreferenceManager.getDefaultSharedPreferences(context).getBoolean(Constants.SARAF_ENABLE, true)

        val incident = Incident()

        for (sql in KamusSql.searchAttempts(word, language, isSarafEnable)) {
            when (val attempt = attempt(sql, incident)) {
                is Attempt.Rows -> if (attempt.items.isNotEmpty()) return LookupResult.Found(attempt.items)
                is Attempt.Broken -> return LookupResult.Failed(attempt.kind)
            }
        }

        return LookupResult.NotFound
    }

    /**
     * One real entry for the "Discover a word" card, picked by [seed] (see [KamusSql.discover]); null when the dictionary
     * cannot be read. A read like any other: it goes through the same failure handling as a search and changes nothing.
     */
    fun discover(seed: Long): Kamus? =
            (attempt(KamusSql.discover(seed), Incident()) as? Attempt.Rows)?.items?.firstOrNull()

    /** Runs [sql]; when it fails, diagnoses the file and, if that is the right action, cleans up or replaces and runs it again. */
    private fun attempt(sql: String, incident: Incident): Attempt {

        var passes = 0

        while (true) {

            val started = generation

            try {
                return Attempt.Rows(reading { readRows(sql) })
            } catch (failure: Exception) {

                Log.w(TAG, "Dictionary lookup failed", failure)

                val step = decide(failure, started, incident)

                // Two more runs at most: a cleanup and a replacement can each be followed by one. The incident
                // allows one of each, so this ends.
                if (step is Step.Retry && ++passes <= MAX_RETRIES) continue

                return Attempt.Broken(if (step is Step.Stop) step.kind else FailureKind.DAMAGED_UNRECOVERED)
            }
        }
    }

    /**
     * 6.1.2 and 6.1.3: diagnose before doing anything. Only a missing or damaged file is replaced, at most once per
     * incident; stale sidecars are deleted (not an error, not a replacement) and the lookup is run again; every
     * other verdict is a failure with its cause, and nothing is touched.
     */
    private fun decide(failure: Exception, started: Int, incident: Incident): Step = synchronized(replaceLock) {

        // Someone repaired the dictionary since this lookup began: run it again, do not repair again.
        if (generation != started) return Step.Retry

        val file = File(databaseFile)
        val facts = FileFacts.read(file)
        val verdict = DictionaryDiagnosis.diagnose(facts, ExceptionKind.of(failure)) { structureFails(file) }

        Log.w(TAG, "Dictionary diagnosis: $verdict (${failure.javaClass.simpleName})")

        when {

            verdict == Verdict.STALE_SIDECARS -> {
                if (incident.cleaned) return Step.Stop(FailureKind.DAMAGED_UNRECOVERED)
                incident.cleaned = true
                try {
                    writing {
                        closeDictionary()
                        recovery.deleteStaleSidecars()
                        generation++
                    }
                    Step.Retry
                } catch (e: Exception) {
                    Log.w(TAG, "The stale sidecar files could not be deleted", e)
                    Step.Stop(FailureKind.of(e))
                }
            }

            verdict.replacesFile -> {
                if (incident.replaced) return Step.Stop(FailureKind.DAMAGED_UNRECOVERED)
                storageProblem(facts)?.let { return Step.Stop(it) }
                incident.replaced = true
                try {
                    writing {
                        closeDictionary()
                        recovery.install()
                        generation++
                    }
                    Step.Retry
                } catch (e: Exception) {
                    Log.w(TAG, "The recovery of the dictionary failed", e)
                    Step.Stop(FailureKind.of(e))
                }
            }

            else -> Step.Stop(DictionaryDiagnosis.failureOf(verdict))
        }
    }

    /** Whether a replacement could not even start: nothing is written when it could not. */
    private fun storageProblem(facts: FileFacts): FailureKind? = when {
        facts.mountReadOnly || !facts.directoryWritable -> FailureKind.READ_ONLY
        facts.freeBytes < DictionaryIntegrity.EXPECTED_BYTES + SPACE_MARGIN_BYTES -> FailureKind.STORAGE_FULL
        else -> null
    }

    /** A separate connection and the sanity query: does the file hold a dictionary? */
    private fun structureFails(file: File): Boolean = try {
        checkReadable(file)
        false
    } catch (e: Exception) {
        true
    }

    fun getKamusSuggestion(text: String, language: String): List<Suggestion> {

        return querySuggestion(text, language)
    }

    /** Whether the offline dictionary is on the device (downloaded, or bundled with an earlier version of the app). */
    fun databaseExists(): Boolean = File(databaseFile).exists()

    /** Whether an earlier version of the dictionary file is on the device (see [Constants.EARLIER_DB_NAMES]): an app update. */
    fun hasEarlierVersion(): Boolean = Constants.EARLIER_DB_NAMES.any { context.getDatabasePath(it).isFile }

    /** Deletes the earlier versions of the dictionary file, with their sidecar files, once the current one is in place. */
    fun deleteEarlierVersions() {

        if (!databaseExists()) return

        for (name in Constants.EARLIER_DB_NAMES) {
            val path = context.getDatabasePath(name).path
            for (suffix in listOf("", "-journal", "-wal", "-shm")) {
                try {
                    File(path + suffix).delete()
                } catch (e: SecurityException) {
                    Log.w(TAG, "Could not delete the earlier dictionary $name$suffix", e)
                }
            }
        }
    }

    /**
     * Installs the downloaded dictionary ([OfflinePack.file]) when there is none yet. The copy is the same verified,
     * atomic routine as a recovery ([DictionaryRecovery.install]). Safe to call repeatedly and from several threads.
     * Throws when the copy fails, so the caller can show why; nothing then pretends the dictionary is there.
     */
    fun ensureDatabase() {
        synchronized(replaceLock) {
            if (databaseExists()) return
            writing {
                closeDictionary()
                recovery.install()
                generation++
            }
        }
    }

    /** How far the website's corrections of the offline dictionary go (see [OfflineChanges.version]). */
    fun version(): Long = reading { database().version.toLong() }

    /**
     * Changes the offline dictionary without ever writing the file the app is reading: [change] works on a copy, which
     * then replaces the file with one atomic rename. A failure leaves the dictionary exactly as it was.
     */
    fun update(change: (SqlDatabase) -> Unit) {
        synchronized(replaceLock) {

            val current = File(databaseFile)
            val copy = File("$databaseFile.update")

            try {
                reading { current.copyTo(copy, overwrite = true) }

                SQLiteDatabase.openDatabase(copy.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use { db ->
                    // Everything must be in the one file that is renamed.
                    db.disableWriteAheadLogging()
                    change(AndroidSqlDatabase { db })
                }
                checkReadable(copy)

                writing {
                    closeDictionary()
                    if (!copy.renameTo(current)) throw IOException("The updated dictionary could not be put in place")
                    recovery.deleteStaleSidecars()
                    generation++
                }
            } finally {
                for (suffix in listOf("", "-journal", "-wal", "-shm")) File(copy.path + suffix).delete()
            }
        }
    }

    /** Removes the offline dictionary, the download it was installed from and any earlier version. */
    fun remove() {
        synchronized(replaceLock) {
            writing {
                closeDictionary()
                // The download first: without it nothing can bring the dictionary back.
                OfflinePack.file(context).delete()
                deleteEarlierVersions()
                File(databaseFile).delete()
                recovery.deleteStaleSidecars()
                generation++
            }
        }
    }

    private fun querySuggestion(text: String, language: String): List<Suggestion> =
            KamusSql.firstNonEmpty(text, language) { variant -> reading { suggestionsFor(variant, language) } }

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

            // Clean words, the typed one first and the shorter first, none twice (see SuggestionText).
            return SuggestionText.tidy(text, prefixMatches.map { it.suggestion }, containsMatches.map { it.suggestion }).map { Suggestion(it) }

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

    /** The rows of [sql]. Throws when the dictionary cannot be read: the caller decides what that means. */
    private fun readRows(sql: String): List<Kamus> {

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
    }

}
