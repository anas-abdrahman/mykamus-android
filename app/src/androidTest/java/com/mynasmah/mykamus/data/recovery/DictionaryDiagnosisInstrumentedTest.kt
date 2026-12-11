package com.mynasmah.mykamus.data.recovery

import android.database.sqlite.SQLiteAccessPermException
import android.database.sqlite.SQLiteCantOpenDatabaseException
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteReadOnlyDatabaseException
import android.system.Os
import android.system.OsConstants
import android.util.Log
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The decision table of docs/architecture/SPRINT_4_PLAN.md (6.1.2): the first matching row wins. The facts are built by
 * hand, the exceptions are real ones. C1-T15 is here: `SQLiteCantOpenDatabaseException` is never corruption by itself.
 */
@RunWith(AndroidJUnit4::class)
class DictionaryDiagnosisInstrumentedTest {

    private val env = RecoveryEnv()

    @Before
    fun prepare() = env.reset()

    @After
    fun finish() = env.reset()

    private val magic = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    private fun facts(
            exists: Boolean = true,
            regular: Boolean = true,
            statErrno: Int? = null,
            size: Long = 9_916_416L,
            readErrno: Int? = null,
            header: ByteArray? = magic,
            sidecars: List<String> = emptyList(),
            writable: Boolean = true,
            readOnlyMount: Boolean = false
    ) = FileFacts(exists, regular, statErrno, size, readErrno, header, sidecars, writable, readOnlyMount, Long.MAX_VALUE)

    private fun verdict(f: FileFacts, kind: ExceptionKind, structureFails: Boolean = false) =
            DictionaryDiagnosis.diagnose(f, kind) { structureFails }

    private fun say(text: String) = Log.i("C1DIAG", "sdk=${Build.VERSION.SDK_INT} $text")

    @Test
    fun aMissingFileIsMissingWhateverTheExceptionSays() {
        for (kind in ExceptionKind.values()) assertEquals("kind $kind", Verdict.MISSING, verdict(facts(exists = false), kind))
        say("PASS missing file -> MISSING for every exception kind")
    }

    @Test
    fun c1T15CantOpenOnAHealthyReadableFileIsNotCorruption() {
        val v = verdict(facts(), ExceptionKind.CANT_OPEN)
        assertEquals(Verdict.OPEN_FAILED, v)
        assertFalse("no replacement for an open failure of unknown cause", v.replacesFile)
        say("PASS SQLiteCantOpenDatabaseException on a good file -> OPEN_FAILED, no replacement")
    }

    @Test
    fun permissionAndIoErrorsOfTheFileGiveNoReplacement() {
        assertEquals(Verdict.PERMISSION, verdict(facts(readErrno = OsConstants.EACCES), ExceptionKind.CANT_OPEN))
        assertEquals(Verdict.PERMISSION, verdict(facts(statErrno = OsConstants.EACCES), ExceptionKind.CANT_OPEN))
        assertEquals(Verdict.IO_ERROR, verdict(facts(readErrno = OsConstants.EIO), ExceptionKind.CORRUPT))
        assertFalse(Verdict.PERMISSION.replacesFile)
        assertFalse(Verdict.IO_ERROR.replacesFile)
        say("PASS EACCES -> PERMISSION and EIO -> IO_ERROR even when the exception says corrupt; no replacement")
    }

    @Test
    fun aReadOnlyMountOrADirectoryThatCannotBeWrittenIsReadOnlyEvenWithStaleSidecars() {
        assertEquals(Verdict.READ_ONLY, verdict(facts(readOnlyMount = true, sidecars = listOf("x-journal")), ExceptionKind.READ_ONLY))
        assertEquals(Verdict.READ_ONLY, verdict(facts(writable = false, sidecars = listOf("x-journal")), ExceptionKind.CORRUPT))
        say("PASS read-only mount or unwritable directory -> READ_ONLY before STALE_SIDECARS")
    }

    @Test
    fun staleSidecarsComeBeforeTheRowsThatDependOnTheExceptionClassAlone() {
        val stale = facts(sidecars = listOf("x-journal"))
        // SQLite reports a hot journal on a read-only connection as a read-only error: the exception class alone would say READ-ONLY.
        assertEquals(Verdict.STALE_SIDECARS, verdict(stale, ExceptionKind.READ_ONLY))
        assertEquals(Verdict.STALE_SIDECARS, verdict(stale, ExceptionKind.CORRUPT))
        assertEquals(Verdict.STALE_SIDECARS, verdict(stale, ExceptionKind.CANT_OPEN))
        assertFalse("stale sidecars are cleaned, not replaced", Verdict.STALE_SIDECARS.replacesFile)
        // and with no sidecar the read-only exception IS a read-only verdict
        assertEquals(Verdict.READ_ONLY, verdict(facts(), ExceptionKind.READ_ONLY))
        say("PASS STALE_SIDECARS beats READ_ONLY(exception), CORRUPT and CANT_OPEN; READ_ONLY(exception) alone stays READ_ONLY")
    }

    @Test
    fun damageIsRecognizedFromTheFileAndFromTheException() {
        assertEquals(Verdict.DAMAGED_CORRUPT, verdict(facts(), ExceptionKind.CORRUPT))
        assertEquals(Verdict.DAMAGED_CORRUPT, verdict(facts(size = 0, header = ByteArray(0)), ExceptionKind.OTHER_SQLITE))
        assertEquals(Verdict.DAMAGED_CORRUPT, verdict(facts(header = ByteArray(16) { 7 }), ExceptionKind.CANT_OPEN))
        assertEquals(Verdict.DAMAGED_STRUCTURE, verdict(facts(), ExceptionKind.OTHER_SQLITE, structureFails = true))
        assertEquals(Verdict.UNKNOWN, verdict(facts(), ExceptionKind.OTHER_SQLITE, structureFails = false))
        for (v in listOf(Verdict.DAMAGED_CORRUPT, Verdict.DAMAGED_STRUCTURE, Verdict.MISSING)) assertTrue(v.replacesFile)
        say("PASS corrupt class, empty file, bad header -> DAMAGED_CORRUPT; failing structure probe -> DAMAGED_STRUCTURE")
    }

    @Test
    fun theRowsThatDependOnTheExceptionAloneGiveNoReplacement() {
        assertEquals(Verdict.PERMISSION, verdict(facts(), ExceptionKind.ACCESS_PERM))
        assertEquals(Verdict.IO_ERROR, verdict(facts(), ExceptionKind.DISK_IO))
        assertEquals(Verdict.STORAGE_FULL, verdict(facts(), ExceptionKind.FULL))
        assertEquals(Verdict.UNKNOWN, verdict(facts(), ExceptionKind.OTHER))
        assertEquals(Verdict.NOT_A_FILE, verdict(facts(regular = false), ExceptionKind.CANT_OPEN))
        for (v in listOf(Verdict.PERMISSION, Verdict.IO_ERROR, Verdict.STORAGE_FULL, Verdict.UNKNOWN, Verdict.NOT_A_FILE, Verdict.OPEN_FAILED, Verdict.READ_ONLY)) assertFalse("$v", v.replacesFile)
        say("PASS permission, I/O, storage full, unknown, not-a-file: no replacement")
    }

    @Test
    fun exceptionClassesAreMappedByClassNeverByMessage() {
        assertEquals(ExceptionKind.CORRUPT, ExceptionKind.of(SQLiteDatabaseCorruptException("file is not a database")))
        assertEquals(ExceptionKind.CANT_OPEN, ExceptionKind.of(SQLiteCantOpenDatabaseException("unable to open database file")))
        assertEquals(ExceptionKind.DISK_IO, ExceptionKind.of(SQLiteDiskIOException("x")))
        assertEquals(ExceptionKind.FULL, ExceptionKind.of(SQLiteFullException("x")))
        assertEquals(ExceptionKind.READ_ONLY, ExceptionKind.of(SQLiteReadOnlyDatabaseException("x")))
        assertEquals(ExceptionKind.ACCESS_PERM, ExceptionKind.of(SQLiteAccessPermException("x")))
        assertEquals(ExceptionKind.OTHER_SQLITE, ExceptionKind.of(SQLiteException("no such table: kamus")))
        assertEquals(ExceptionKind.OTHER, ExceptionKind.of(IllegalStateException("x")))
        // a message that merely SAYS corrupt, on another class, is not corruption
        assertEquals(ExceptionKind.CANT_OPEN, ExceptionKind.of(SQLiteCantOpenDatabaseException("database disk image is malformed")))
        say("PASS exceptions are mapped by class; a misleading message does not change the kind")
    }

    @Test
    fun theFactsAreReadFromARealFileAndChangeNothing() {
        env.installHealthy()
        env.plantStaleSidecars()
        val before = Snap(listOf(env.db) + env.sidecars)

        val healthy = FileFacts.read(env.db)
        assertTrue(healthy.exists && healthy.isRegularFile && healthy.headerIsSqlite)
        assertEquals(DictionaryIntegrity.EXPECTED_BYTES, healthy.size)
        assertEquals(3, healthy.nonEmptySidecars.size)
        assertTrue(healthy.directoryWritable)
        assertFalse(healthy.mountReadOnly)
        assertTrue(healthy.freeBytes > 0)

        Os.chmod(env.db.path, 0)
        val unreadable = FileFacts.read(env.db)
        Os.chmod(env.db.path, "600".toInt(8))
        assertEquals(OsConstants.EACCES, unreadable.readErrno)

        val missing = FileFacts.read(File(env.dir, "does_not_exist.db"))
        assertFalse(missing.exists)
        assertEquals(null, missing.statErrno)

        val directory = FileFacts.read(env.dir)
        assertTrue(directory.exists)
        assertFalse(directory.isRegularFile)

        before.assertUnchanged()
        say("PASS FileFacts.read: healthy file with 3 non-empty sidecars, unreadable file (EACCES), missing file, a directory; nothing was changed")
    }
}
