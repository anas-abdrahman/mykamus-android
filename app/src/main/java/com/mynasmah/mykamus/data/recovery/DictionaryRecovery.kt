package com.mynasmah.mykamus.data.recovery

import android.database.sqlite.SQLiteDatabase
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import java.io.File
import java.io.IOException
import java.io.InputStream

/** The dictionary bundled with the app failed its verification: wrong size, wrong SHA-256, unreadable, or not a dictionary. */
class SourceRejected(message: String, cause: Throwable? = null) : IOException(message, cause)

/** A descriptor of this process was still open on the dictionary or the temporary file when the rename was about to happen. */
class HandleStillOpen(val files: List<File>) : IOException("A descriptor is still open on " + files.joinToString { it.name })

/**
 * Installs the bundled dictionary as the file at [target]: first run, a missing file, or a damaged one
 * (docs/architecture/SPRINT_4_PLAN.md, 6.1.3). The caller holds the write lock and has closed its connection.
 *
 * The order is what makes it safe: a NEW temporary file (never an old one) is written next to the target and
 * verified against the size and SHA-256 of the original dictionary; it is checked to be a readable dictionary; no
 * descriptor may be open on it or on the target; only then does one atomic rename replace the target. Nothing that
 * belongs to the old file (the database, its `-journal`, `-wal` and `-shm`) is touched before the rename has
 * succeeded, so a failure leaves the old state exactly as it was. The recovery keeps no state between processes.
 */
class DictionaryRecovery internal constructor(
        private val target: File,
        private val openAsset: () -> InputStream,
        private val replacer: FileReplacer,
        private val probe: RecoveryProbe,
        private val sanityCheck: (File) -> Unit = { checkReadable(it) },
        private val expectedSha256: String = DictionaryIntegrity.EXPECTED_SHA256,
        private val expectedBytes: Long = DictionaryIntegrity.EXPECTED_BYTES,
        private val openDescriptors: (Collection<File>) -> List<File> = { OpenDescriptors.pointingAt(it) },
        private val remove: (File) -> Unit = { removeFile(it) }
) {

    /** Steps 5 to 9 of 6.1.3. Throws [ReplaceFailure], [SourceRejected] or [HandleStillOpen]; the old state is then untouched. */
    fun install() {

        val directory = target.absoluteFile.parentFile ?: throw IOException("The dictionary has no directory: ${target.path}")
        directory.mkdirs()

        val leftovers = sweepLeftoverTemps(directory)
        if (leftovers > 0) Log.w(TAG, "Deleted $leftovers leftover temporary file(s) of an earlier attempt; they are never reused")

        val source = try {
            openAsset()
        } catch (e: IOException) {
            throw SourceRejected("The bundled dictionary could not be opened", e)
        }

        val copy = source.use { stream -> replacer.writeTemp(stream, target) { bytes -> probe.reached(RecoveryPoint.DURING_COPY, bytes) } }

        var renamed = false

        try {
            if (copy.bytes != expectedBytes) throw SourceRejected("The bundled dictionary has ${copy.bytes} bytes, not $expectedBytes")
            if (copy.sha256 != expectedSha256) throw SourceRejected("The bundled dictionary does not have the SHA-256 of the original")

            try {
                sanityCheck(copy.temp)
            } catch (e: Exception) {
                throw SourceRejected("The verified copy is not a readable dictionary", e)
            }

            val open = openDescriptors(listOf(target, copy.temp))
            if (open.isNotEmpty()) throw HandleStillOpen(open)

            probe.reached(RecoveryPoint.AFTER_VERIFY, copy.bytes)

            replacer.replace(copy.temp, target)
            renamed = true

            probe.reached(RecoveryPoint.AFTER_RENAME, copy.bytes)

            deleteStaleSidecars()
            replacer.syncDirectory(directory)

        } finally {
            if (!renamed) replacer.deleteQuietly(copy.temp)
        }
    }

    /**
     * Deletes the `-journal`, `-wal` and `-shm` files next to the target. They are stale by the invariant of 6.1.8: the
     * app never writes the dictionary. Idempotent; a file that is already gone is fine. Call it only after a successful
     * rename, or for a healthy dictionary whose sidecars the diagnosis found stale.
     */
    fun deleteStaleSidecars() {
        for (suffix in SIDECAR_SUFFIXES) remove(File(target.path + suffix))
    }

    /** Deletes the temporary files an earlier attempt left in the directory. They are never reused and never installed. */
    internal fun sweepLeftoverTemps(directory: File): Int {
        val pattern = Regex(Regex.escape(target.name) + "\\.[0-9a-f]{8}\\.tmp$")
        var deleted = 0
        for (file in directory.listFiles() ?: emptyArray()) {
            if (pattern.containsMatchIn(file.name)) {
                replacer.deleteQuietly(file)
                deleted++
            }
        }
        return deleted
    }

    companion object {

        private const val TAG = "DictionaryRecovery"

        val SIDECAR_SUFFIXES = listOf("-journal", "-wal", "-shm")

        /** Removes [file]; a missing file is fine, any other failure is reported with its errno. */
        internal fun removeFile(file: File) {
            try {
                Os.remove(file.path)
            } catch (e: ErrnoException) {
                if (e.errno == OsConstants.ENOENT) return
                val reason = when (e.errno) {
                    OsConstants.EACCES, OsConstants.EPERM -> FailureCause.PERMISSION
                    OsConstants.EROFS -> FailureCause.READ_ONLY
                    OsConstants.EIO -> FailureCause.IO
                    else -> FailureCause.UNKNOWN
                }
                throw ReplaceFailure(reason, e.errno, "Could not delete ${file.name}: errno ${e.errno}", e)
            }
        }
    }
}

/** Opens [file] read-only and checks that it holds a dictionary: the table `kamus` with at least one row. */
internal fun checkReadable(file: File) {
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        db.rawQuery("SELECT COUNT(*) FROM kamus", null).use { cursor ->
            if (!cursor.moveToFirst() || cursor.getLong(0) <= 0L) throw IOException("The dictionary has no rows")
        }
    }
}
