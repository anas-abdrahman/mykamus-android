package com.mynasmah.mykamus.data.recovery

import android.annotation.SuppressLint
import android.database.sqlite.SQLiteAccessPermException
import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteReadOnlyDatabaseException
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.InterruptedIOException

/**
 * What is wrong with the dictionary file, decided from the state of the file and not from the exception alone
 * (docs/architecture/SPRINT_4_PLAN.md, 6.1.2). Only [MISSING] and the two DAMAGED verdicts allow an automatic
 * replacement; [STALE_SIDECARS] is a cleanup followed by a new lookup; every other verdict is an error state.
 */
enum class Verdict(val replacesFile: Boolean = false) {
    NOT_A_FILE,
    MISSING(true),
    PERMISSION,
    IO_ERROR,
    READ_ONLY,
    STALE_SIDECARS,
    DAMAGED_CORRUPT(true),
    DAMAGED_STRUCTURE(true),
    STORAGE_FULL,
    OPEN_FAILED,
    UNKNOWN
}

/** The class of the exception of the failed lookup. The text of the message is never parsed. */
enum class ExceptionKind {
    CORRUPT, CANT_OPEN, DISK_IO, FULL, READ_ONLY, ACCESS_PERM, OTHER_SQLITE, OTHER;

    companion object {
        fun of(e: Throwable?): ExceptionKind = when (e) {
            is SQLiteDatabaseCorruptException -> CORRUPT
            is SQLiteCantOpenDatabaseException -> CANT_OPEN
            is SQLiteDiskIOException -> DISK_IO
            is SQLiteFullException -> FULL
            is SQLiteReadOnlyDatabaseException -> READ_ONLY
            is SQLiteAccessPermException -> ACCESS_PERM
            is SQLiteException -> OTHER_SQLITE
            else -> OTHER
        }
    }
}

/** What was read about the file, its sidecars and its directory. Reading changes nothing. */
class FileFacts(
        val exists: Boolean,
        val isRegularFile: Boolean,
        /** The errno of a failed `stat` other than "no such file" (null when `stat` worked or the file is missing). */
        val statErrno: Int?,
        val size: Long,
        /** The errno of a failed open or read of the file (null when it could be read). */
        val readErrno: Int?,
        /** The first bytes of the file (null when it was not read). */
        val header: ByteArray?,
        /** The names of the sidecar files that exist and are not empty. */
        val nonEmptySidecars: List<String>,
        val directoryWritable: Boolean,
        val mountReadOnly: Boolean,
        val freeBytes: Long
) {
    val headerIsSqlite: Boolean
        get() = header != null && header.size >= SQLITE_MAGIC.size && header.copyOf(SQLITE_MAGIC.size).contentEquals(SQLITE_MAGIC)

    companion object {

        private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        // OsConstants.O_CLOEXEC exists in the platform from API 27, but it is a compile-time constant: the compiler writes its
        // value (the Linux one, which every Android kernel accepts) into this code, so it also works on API 24 and later (checked by
        // the on-device tests of the file replacement on API 24 and API 36). Only lint, which looks at the field, objects.
        @SuppressLint("NewApi")
        fun read(target: File): FileFacts {

            val path = target.path

            var exists = false
            var regular = false
            var size = 0L
            var statErrno: Int? = null

            try {
                val stat = Os.stat(path)
                exists = true
                regular = OsConstants.S_ISREG(stat.st_mode)
                size = stat.st_size
            } catch (e: ErrnoException) {
                if (e.errno != OsConstants.ENOENT) statErrno = e.errno
            }

            var readErrno: Int? = null
            var header: ByteArray? = null

            if (exists && regular) {
                try {
                    val fd = Os.open(path, OsConstants.O_RDONLY or OsConstants.O_CLOEXEC, 0)
                    try {
                        val buffer = ByteArray(SQLITE_MAGIC.size)
                        val n = Os.read(fd, buffer, 0, buffer.size)
                        header = buffer.copyOf(maxOf(n, 0))
                    } finally {
                        try {
                            Os.close(fd)
                        } catch (ignored: ErrnoException) {
                        }
                    }
                } catch (e: ErrnoException) {
                    readErrno = e.errno
                } catch (e: InterruptedIOException) {
                    readErrno = OsConstants.EIO
                }
            }

            val sidecars = DictionaryRecovery.SIDECAR_SUFFIXES.filter { suffix ->
                try {
                    Os.stat(path + suffix).st_size > 0
                } catch (e: ErrnoException) {
                    false
                }
            }.map { target.name + it }

            val directory = target.absoluteFile.parentFile?.path ?: "."
            val writable = try {
                Os.access(directory, OsConstants.W_OK)
            } catch (e: ErrnoException) {
                false
            }

            var readOnlyMount = false
            var free = Long.MAX_VALUE
            try {
                val vfs = Os.statvfs(directory)
                readOnlyMount = (vfs.f_flag and OsConstants.ST_RDONLY.toLong()) != 0L
                free = vfs.f_bavail * vfs.f_bsize
            } catch (e: ErrnoException) {
                // unknown: neither read-only nor short of space is assumed
            }

            return FileFacts(exists, regular, statErrno, size, readErrno, header, sidecars, writable, readOnlyMount, free)
        }
    }
}

object DictionaryDiagnosis {

    /**
     * The first matching row of the decision table of 6.1.2 wins: the facts about the file and the file system first,
     * then the damage, and only then the rows that depend on the exception class alone. [structureFails] is asked only
     * for another SQLite exception on a file with a good header: it runs the sanity query on a separate connection.
     */
    fun diagnose(facts: FileFacts, kind: ExceptionKind, structureFails: () -> Boolean): Verdict {

        facts.statErrno?.let { return byErrno(it) }

        if (!facts.exists) return Verdict.MISSING
        if (!facts.isRegularFile) return Verdict.NOT_A_FILE

        facts.readErrno?.let { return byErrno(it) }

        if (facts.mountReadOnly || !facts.directoryWritable) return Verdict.READ_ONLY

        val goodHeader = facts.headerIsSqlite

        if (goodHeader && facts.nonEmptySidecars.isNotEmpty()) return Verdict.STALE_SIDECARS

        if (facts.size == 0L || !goodHeader || kind == ExceptionKind.CORRUPT) return Verdict.DAMAGED_CORRUPT

        if (kind == ExceptionKind.OTHER_SQLITE && structureFails()) return Verdict.DAMAGED_STRUCTURE

        return when (kind) {
            ExceptionKind.ACCESS_PERM -> Verdict.PERMISSION
            ExceptionKind.DISK_IO -> Verdict.IO_ERROR
            ExceptionKind.FULL -> Verdict.STORAGE_FULL
            ExceptionKind.READ_ONLY -> Verdict.READ_ONLY
            ExceptionKind.CANT_OPEN -> Verdict.OPEN_FAILED
            else -> Verdict.UNKNOWN
        }
    }

    fun failureOf(verdict: Verdict): FailureKind = when (verdict) {
        Verdict.NOT_A_FILE -> FailureKind.NOT_A_FILE
        Verdict.PERMISSION -> FailureKind.PERMISSION
        Verdict.IO_ERROR -> FailureKind.IO
        Verdict.READ_ONLY -> FailureKind.READ_ONLY
        Verdict.STORAGE_FULL -> FailureKind.STORAGE_FULL
        Verdict.OPEN_FAILED -> FailureKind.OPEN_FAILED
        Verdict.MISSING, Verdict.DAMAGED_CORRUPT, Verdict.DAMAGED_STRUCTURE, Verdict.STALE_SIDECARS -> FailureKind.DAMAGED_UNRECOVERED
        Verdict.UNKNOWN -> FailureKind.UNKNOWN
    }

    private fun byErrno(errno: Int): Verdict = when (errno) {
        OsConstants.EACCES, OsConstants.EPERM -> Verdict.PERMISSION
        OsConstants.EIO -> Verdict.IO_ERROR
        OsConstants.ENOSPC, OsConstants.EDQUOT -> Verdict.STORAGE_FULL
        OsConstants.EROFS -> Verdict.READ_ONLY
        OsConstants.EMFILE, OsConstants.ENFILE -> Verdict.OPEN_FAILED
        else -> Verdict.UNKNOWN
    }
}
